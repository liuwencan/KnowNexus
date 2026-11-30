package cn.lwccxy.knownexus.business.chat.service.impl;

import cn.lwccxy.knownexus.business.chat.domain.dto.ChatStreamRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.vo.ChatStreamEvent;
import cn.lwccxy.knownexus.business.chat.domain.vo.MessageVO;
import cn.lwccxy.knownexus.business.chat.exception.ChatErrorCode;
import cn.lwccxy.knownexus.business.chat.service.ChatStreamService;
import cn.lwccxy.knownexus.business.chat.service.MessageService;
import cn.lwccxy.knownexus.business.document.service.VectorStoreService;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.fastjson2.JSON;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CompletableFuture;

/** LangChain4j 流式问答实现；模型回调线程只负责增量推送和最终消息落库。 */
@Slf4j
@Service
public class ChatStreamServiceImpl implements ChatStreamService {
    private static final long SSE_TIMEOUT_MILLIS = 10 * 60 * 1000L;
    private static final String RAG_SYSTEM_PROMPT = "你是 KnowNexus 知识库问答助手。请优先依据提供的知识库上下文回答问题；"
            + "如果上下文不足，请明确说明无法从知识库确认，不要编造事实。回答要简洁、准确，并保留必要的 Markdown 格式。";

    private final StreamingChatModel streamingChatModel;
    private final MessageService messageService;
    private final VectorStoreService vectorStoreService;

    /**
     * 构造流式问答服务。
     *
     * @param streamingChatModel LangChain4j 流式模型
     * @param messageService 消息持久化服务
     * @param vectorStoreService 知识库检索服务
     */
    public ChatStreamServiceImpl(StreamingChatModel streamingChatModel, MessageService messageService,
                                 VectorStoreService vectorStoreService) {
        this.streamingChatModel = streamingChatModel;
        this.messageService = messageService;
        this.vectorStoreService = vectorStoreService;
    }

    /** {@inheritDoc} */
    @Override
    public SseEmitter stream(String conversationId, ChatStreamRequest request) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        AtomicBoolean closed = new AtomicBoolean(false);
        AtomicBoolean finished = new AtomicBoolean(false);
        emitter.onCompletion(() -> closed.set(true));
        emitter.onTimeout(() -> closed.set(true));

        try {
            StpUtil.checkLogin();
            String userId = StpUtil.getLoginIdAsString();
            MessageCreateRequest userMessageRequest = toUserMessageRequest(request);
            String assistantMessageId = UUID.randomUUID().toString().replace("-", "");
            CompletableFuture.runAsync(() -> executeStream(userId, conversationId, request, userMessageRequest,
                    assistantMessageId, emitter, closed, finished));
        } catch (BizException ex) {
            sendFailure(emitter, closed, finished, conversationId, null, ex.getErrorCode(), ex.getErrorMessage());
        } catch (Exception ex) {
            log.error("启动流式问答失败, conversationId={}", conversationId, ex);
            sendFailure(emitter, closed, finished, conversationId, null, ChatErrorCode.STREAM_FAILED);
        }
        return emitter;
    }

    /**
     * 在独立任务中完成历史读取、RAG 检索、模型调用和回答落库。
     *
     * @param userId 已认证主体标识
     * @param conversationId 会话唯一标识
     * @param request 流式请求
     * @param userMessageRequest 待落库的用户消息
     * @param assistantMessageId 助手消息唯一标识
     * @param emitter SSE 输出通道
     * @param closed 客户端连接状态
     * @param finished 流结束状态
     */
    private void executeStream(String userId, String conversationId, ChatStreamRequest request,
                               MessageCreateRequest userMessageRequest, String assistantMessageId,
                               SseEmitter emitter, AtomicBoolean closed, AtomicBoolean finished) {
        try {
            ChatStreamEvent start = ChatStreamEvent.of("start", conversationId);
            start.setUserMessageId(userMessageRequest.getMessageId());
            start.setMessageId(assistantMessageId);
            start.setDone(false);
            send(emitter, start, closed);
            if (closed.get()) {
                return;
            }

            List<MessageVO> history = messageService.recentForUser(userId, conversationId, 20);
            messageService.createForUser(userId, conversationId, userMessageRequest);
            String ragContext = loadRagContext(request);
            String ragReferences = toRagReferences(ragContext);
            String prompt = buildPrompt(request.getContent(), ragContext, history);
            long startedAt = System.nanoTime();
            StringBuilder answer = new StringBuilder();

            streamingChatModel.chat(prompt, new StreamingChatResponseHandler() {
                /**
                 * 推送模型生成的文本增量，断开连接后停止写入。
                 *
                 * @param partialResponse 模型新增文本
                 */
                @Override
                public void onPartialResponse(String partialResponse) {
                    if (finished.get() || !StringUtils.hasText(partialResponse)) {
                        return;
                    }
                    answer.append(partialResponse);
                    if (closed.get()) {
                        return;
                    }
                    ChatStreamEvent delta = ChatStreamEvent.of("delta", conversationId);
                    delta.setMessageId(assistantMessageId);
                    delta.setDelta(partialResponse);
                    delta.setDone(false);
                    send(emitter, delta, closed);
                }

                /**
                 * 模型完成后持久化助手消息，再发送完成事件。
                 *
                 * @param response 模型最终响应和 token 统计
                 */
                @Override
                public void onCompleteResponse(ChatResponse response) {
                    if (!finished.compareAndSet(false, true)) {
                        return;
                    }
                    try {
                        TokenUsage usage = response == null ? null : response.tokenUsage();
                        String modelName = response == null ? null : response.modelName();
                        int latencyMs = elapsedMillis(startedAt);
                        saveAssistantMessage(userId, conversationId, assistantMessageId, answer.toString(),
                                usage, modelName, latencyMs, ragReferences, "COMPLETED");
                        ChatStreamEvent complete = ChatStreamEvent.of("complete", conversationId);
                        complete.setMessageId(assistantMessageId);
                        complete.setDone(true);
                        complete.setPromptTokens(usage == null ? null : usage.inputTokenCount());
                        complete.setCompletionTokens(usage == null ? null : usage.outputTokenCount());
                        complete.setModelName(modelName);
                        complete.setLatencyMs(latencyMs);
                        complete.setRagReferences(ragReferences);
                        if (!closed.get()) {
                            emitter.send(SseEmitter.event().name("complete").data(complete));
                            emitter.complete();
                        }
                    } catch (Exception ex) {
                        log.error("流式回答完成后处理失败, conversationId={}", conversationId, ex);
                        sendFailureEvent(emitter, closed, conversationId, assistantMessageId,
                                ChatErrorCode.STREAM_FAILED.getErrorCode(), ChatErrorCode.STREAM_FAILED.getErrorMessage());
                    }
                }

                /**
                 * 将模型错误转换为安全的 SSE 错误事件，不向前端暴露底层异常。
                 *
                 * @param error 模型异常，仅记录服务端日志
                 */
                @Override
                public void onError(Throwable error) {
                    log.error("流式回答生成失败, conversationId={}", conversationId, error);
                    if (!finished.compareAndSet(false, true)) {
                        return;
                    }
                    try {
                        if (answer.length() > 0) {
                            saveAssistantMessage(userId, conversationId, assistantMessageId, answer.toString(),
                                    null, null, elapsedMillis(startedAt), ragReferences, "FAILED");
                        }
                    } catch (Exception persistenceError) {
                        log.error("流式回答失败内容落库失败, conversationId={}", conversationId, persistenceError);
                    }
                    sendFailureEvent(emitter, closed, conversationId, assistantMessageId,
                            ChatErrorCode.STREAM_FAILED.getErrorCode(), ChatErrorCode.STREAM_FAILED.getErrorMessage());
                }
            });
        } catch (BizException ex) {
            sendFailure(emitter, closed, finished, conversationId, assistantMessageId,
                    ex.getErrorCode(), ex.getErrorMessage());
        } catch (Exception ex) {
            log.error("执行流式问答失败, conversationId={}", conversationId, ex);
            sendFailure(emitter, closed, finished, conversationId, assistantMessageId, ChatErrorCode.STREAM_FAILED);
        }
    }

    /**
     * 将用户输入转换为既有消息服务使用的 USER 消息请求。
     *
     * @param request 流式请求
     * @return 用户消息写入请求
     */
    private MessageCreateRequest toUserMessageRequest(ChatStreamRequest request) {
        MessageCreateRequest message = new MessageCreateRequest();
        message.setMessageId(StringUtils.hasText(request.getMessageId())
                ? request.getMessageId().trim() : UUID.randomUUID().toString().replace("-", ""));
        message.setRole("USER");
        message.setContent(request.getContent().trim());
        message.setMetadata(JSON.toJSONString(Map.of("source", "chat_stream")));
        return message;
    }

    /**
     * 执行可选的知识库检索；空结果时保持普通问答提示。
     *
     * @param request 流式请求
     * @return 检索到的上下文文本，无结果时返回 null
     */
    private String loadRagContext(ChatStreamRequest request) {
        if (!Boolean.TRUE.equals(request.getEnableRag())) {
            return null;
        }
        return vectorStoreService.search(request.getContent().trim(),
                request.getRagMinScore() == null ? 0.7 : request.getRagMinScore());
    }

    /**
     * 构造包含固定行为约束、历史消息和检索上下文的模型输入。
     *
     * @param question 当前用户问题
     * @param ragContext 知识库上下文
     * @param history 当前会话历史消息
     * @return 模型输入文本
     */
    private String buildPrompt(String question, String ragContext, List<MessageVO> history) {
        StringBuilder prompt = new StringBuilder(RAG_SYSTEM_PROMPT);
        if (!history.isEmpty()) {
            prompt.append("\n\n对话历史：\n");
            for (MessageVO message : history) {
                String content = message.getContent();
                if (!StringUtils.hasText(content)) {
                    continue;
                }
                String normalized = content.length() > 4000 ? content.substring(0, 4000) : content;
                prompt.append(message.getRole()).append("：").append(normalized).append("\n");
            }
        }
        if (!StringUtils.hasText(ragContext)) {
            return prompt.append("\n用户问题：\n").append(question.trim()).toString();
        }
        return prompt.append("\n知识库上下文：\n---\n").append(ragContext)
                .append("\n---\n\n用户问题：\n").append(question.trim()).toString();
    }

    /**
     * 将当前检索文本保存为前端可展示的引用快照。
     *
     * @param ragContext 检索上下文
     * @return 引用快照 JSON，无上下文时返回 null
     */
    private String toRagReferences(String ragContext) {
        if (!StringUtils.hasText(ragContext)) {
            return null;
        }
        return JSON.toJSONString(java.util.List.of(Map.of("content", ragContext)));
    }

    /**
     * 保存助手回答及模型统计，确保 UI 刷新历史记录时可直接展示。
     *
     * @param userId 已认证主体标识
     * @param conversationId 会话唯一标识
     * @param messageId 助手消息唯一标识
     * @param content 助手回答正文
     * @param usage token 使用统计
     * @param modelName 模型名称
     * @param latencyMs 模型耗时
     * @param ragReferences RAG 引用快照 JSON
     * @param status 流状态
     */
    private void saveAssistantMessage(String userId, String conversationId, String messageId, String content,
                                      TokenUsage usage,
                                      String modelName, int latencyMs, String ragReferences, String status) {
        MessageCreateRequest request = new MessageCreateRequest();
        request.setMessageId(messageId);
        request.setRole("ASSISTANT");
        request.setContent(StringUtils.hasText(content) ? content : "");
        request.setPromptTokens(usage == null ? null : usage.inputTokenCount());
        request.setCompletionTokens(usage == null ? null : usage.outputTokenCount());
        request.setModelName(modelName);
        request.setLatencyMs(latencyMs);
        request.setRagReferences(ragReferences);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "chat_stream");
        metadata.put("streamStatus", status);
        request.setMetadata(JSON.toJSONString(metadata));
        messageService.createForUser(userId, conversationId, request);
    }

    /**
     * 计算本次模型调用耗时，限制为 int 以匹配数据库字段。
     *
     * @param startedAt 开始时间的纳秒值
     * @return 非负毫秒耗时
     */
    private int elapsedMillis(long startedAt) {
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, elapsed));
    }

    /**
     * 发送普通 SSE 事件；客户端断开后不再继续写入。
     *
     * @param emitter SSE 输出通道
     * @param event 待发送事件
     * @param closed 客户端连接状态
     */
    private void send(SseEmitter emitter, ChatStreamEvent event, AtomicBoolean closed) {
        if (closed.get()) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name(event.getType()).data(event));
        } catch (IOException | IllegalStateException ex) {
            closed.set(true);
            log.debug("SSE 客户端已断开, conversationId={}", event.getConversationId());
        }
    }

    /**
     * 发送模型失败事件，错误信息只使用预定义的安全消息。
     *
     * @param emitter SSE 输出通道
     * @param closed 客户端连接状态
     * @param finished 流结束状态
     * @param conversationId 会话唯一标识
     * @param messageId 助手消息唯一标识
     * @param errorCode 预定义错误码
     */
    private void sendFailure(SseEmitter emitter, AtomicBoolean closed, AtomicBoolean finished,
                             String conversationId, String messageId,
                             ChatErrorCode errorCode) {
        sendFailure(emitter, closed, finished, conversationId, messageId,
                errorCode.getErrorCode(), errorCode.getErrorMessage());
    }

    /**
     * 发送带指定错误码的安全 SSE 错误事件。
     *
     * @param emitter SSE 输出通道
     * @param closed 客户端连接状态
     * @param finished 流结束状态
     * @param conversationId 会话唯一标识
     * @param messageId 助手消息唯一标识
     * @param errorCode 错误码
     * @param message 安全错误消息
     */
    private void sendFailure(SseEmitter emitter, AtomicBoolean closed, AtomicBoolean finished,
                             String conversationId, String messageId,
                             String errorCode, String message) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        sendFailureEvent(emitter, closed, conversationId, messageId, errorCode, message);
    }

    /**
     * 向仍然连接的客户端写入错误事件并关闭 SSE。
     *
     * @param emitter SSE 输出通道
     * @param closed 客户端连接状态
     * @param conversationId 会话唯一标识
     * @param messageId 助手消息唯一标识
     * @param errorCode 错误码
     * @param message 安全错误消息
     */
    private void sendFailureEvent(SseEmitter emitter, AtomicBoolean closed, String conversationId, String messageId,
                                  String errorCode, String message) {
        if (closed.get()) {
            return;
        }
        ChatStreamEvent failure = ChatStreamEvent.of("error", conversationId);
        failure.setMessageId(messageId);
        failure.setDone(true);
        failure.setErrorCode(errorCode);
        failure.setMessage(message);
        try {
            emitter.send(SseEmitter.event().name("error").data(failure));
        } catch (IOException | IllegalStateException ignored) {
            // 客户端已断开时无需再次写入错误。
        } finally {
            emitter.complete();
        }
    }
}
