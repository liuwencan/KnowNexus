package cn.lwccxy.knownexus.business.chat.service.impl;

import cn.lwccxy.knownexus.business.chat.domain.dto.ChatStreamRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatConversation;
import cn.lwccxy.knownexus.business.chat.domain.vo.ChatStreamEvent;
import cn.lwccxy.knownexus.business.chat.domain.vo.MessageVO;
import cn.lwccxy.knownexus.business.chat.enums.ChatIntent;
import cn.lwccxy.knownexus.business.chat.enums.ChatMessageRole;
import cn.lwccxy.knownexus.business.chat.enums.SseEventType;
import cn.lwccxy.knownexus.business.chat.exception.ChatErrorCode;
import cn.lwccxy.knownexus.business.chat.mapper.ChatConversationMapper;
import cn.lwccxy.knownexus.business.chat.service.ChatStreamService;
import cn.lwccxy.knownexus.business.chat.service.MessageService;
import cn.lwccxy.knownexus.business.document.service.DocumentSegmentService;
import cn.lwccxy.knownexus.business.document.service.DocumentAuthorizationService;
import cn.lwccxy.knownexus.business.document.service.VectorStoreService;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.config.BgeScoringModel;
import cn.lwccxy.knownexus.rag.*;
import cn.lwccxy.knownexus.rag.model.RagReference;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.model.scoring.onnx.OnnxScoringModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.aggregator.DefaultContentAggregator;
import dev.langchain4j.rag.content.injector.ContentInjector;
import dev.langchain4j.rag.content.injector.DefaultContentInjector;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.elasticsearch.ElasticsearchConfigurationFullText;
import dev.langchain4j.store.embedding.elasticsearch.ElasticsearchConfigurationKnn;
import dev.langchain4j.store.embedding.filter.Filter;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.client.RestClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CompletableFuture;

import static cn.lwccxy.knownexus.config.ElasticSearchConfiguration.INDEX_NAME;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.DOC_ID;
import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;

/** 流式问答实现；专用线程池执行意图识别，闲聊固定回复，知识检索交给 LangChain4j RAG 流程。 */
@Slf4j
@Service
public class ChatStreamServiceImpl implements ChatStreamService {
    private static final long SSE_TIMEOUT_MILLIS = 10 * 60 * 1000L;
    private static final String CHAT_FIXED_REPLY = "你好，我是 KnowNexus 企业内部知识库助手，"
            + "可以帮你查找内部文档、解答知识问题、总结资料或对比文档。请告诉我你想查询的具体内容。";
    private static final String RAG_SYSTEM_PROMPT = "你是 KnowNexus 知识库问答助手。请优先依据提供的知识库上下文回答问题；"
            + "如果上下文不足，请明确说明无法从知识库确认，不要编造事实。回答要简洁、准确，并保留必要的 Markdown 格式。";

    private final StreamingChatModel streamingChatModel;
    private final MessageService messageService;
    private final VectorStoreService vectorStoreService;
    private final ChatConversationMapper conversationMapper;
    private final ChatModel titleChatModel;

    @Autowired
    private DatabaseChatMemoryStore databaseChatMemoryStore;
    @Autowired
    private RestClient restClient;
    @Autowired
    private OpenAiEmbeddingModel openAiEmbeddingModel;
    @Autowired
    private DocumentSegmentService documentSegmentService;

    @Autowired
    private DocumentAuthorizationService documentAuthorizationService;

    @Autowired
    @Qualifier("chatStreamExecutor")
    private ThreadPoolTaskExecutor chatStreamExecutor;

    @Value("${langchain4j.open-ai.chat-model.api-key}")
    private String chatModelApiKey;

    @Value("${langchain4j.open-ai.chat-model.base-url}")
    private String chatModelBaseUrl;

    /**
     * RAG 对话生成专用 ChatModel，使用更强的模型和较低温度以提升回答质量
     */
    private final StreamingChatModel ragChatModel;

    @PostConstruct
    public void init() {
//        ragChatModel = OpenAiStreamingChatModel.builder()
//                .apiKey("sk-studio-ba05182380004560ae879303003e599e")
//                .baseUrl("https://api.ant-ling.com/v1")
//                .modelName("Ling-3.1-flash")
//                .logRequests(true)
//                .temperature(0.2)
//                .topP(0.9)
//                .customParameters(Map.of("enable_thinking", false))
//                .build();

//        intentRecognitionService = AiServices.builder(IntentRecognitionService.class).chatModel(chatModel)
//                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder().id(memoryId).maxMessages(10).chatMemoryStore(databaseChatMemoryStore).build()).build();
    }

    /**
     * 构造带会话初始化和标题改写能力的流式问答服务。
     *
     * @param streamingChatModel LangChain4j 流式模型
     * @param messageService 消息持久化服务
     * @param vectorStoreService 知识库检索服务
     * @param conversationMapper 会话持久化接口
     */
    @Autowired
    public ChatStreamServiceImpl(@Qualifier("ragModel") StreamingChatModel streamingChatModel, MessageService messageService,
                                 VectorStoreService vectorStoreService, ChatConversationMapper conversationMapper,
                                 @Qualifier("lightWeightModel") ChatModel chatModel) {
        this.streamingChatModel = streamingChatModel;
        this.messageService = messageService;
        this.vectorStoreService = vectorStoreService;
        this.conversationMapper = conversationMapper;
        this.titleChatModel = chatModel;
        this.ragChatModel = streamingChatModel;
    }

    /**
     * 启动一次带前置意图识别的流式问答，先持久化 USER 消息，完成后新增 ASSISTANT 消息。
     * 请求线程仅完成身份校验和任务提交，耗时流程交给聊天专用线程池。
     *
     * @param request 用户问题、会话标识和 RAG 选项
     * @return SSE 输出通道
     */
    @Override
    public SseEmitter stream(ChatStreamRequest request) {
        // 在请求线程校验身份并固定用户作用域，后台任务不得依赖请求线程的 Sa-Token 上下文。
        StpUtil.checkLogin();
        String userId = StpUtil.getLoginIdAsString();
        String conversationId = request.getConversationId().trim();

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        AtomicBoolean closed = new AtomicBoolean(false);
        AtomicBoolean finished = new AtomicBoolean(false);
        emitter.onCompletion(() -> closed.set(true));
        emitter.onTimeout(() -> {
            closed.set(true);
            emitter.complete();
        });
        emitter.onError(error -> closed.set(true));

        try {
            // 意图识别及 RAG 前置流程均交给专用线程，避免模型和检索调用延迟 emitter 返回。
            chatStreamExecutor.execute(() -> executeStream(request, userId, conversationId, emitter, closed, finished));
        } catch (RejectedExecutionException ex) {
            log.warn("聊天线程池已满或正在关闭, conversationId={}", conversationId);
            sendFailure(emitter, closed, finished, conversationId, null, ChatErrorCode.STREAM_FAILED);
        }
        return emitter;
    }

    /**
     * 在专用线程先识别意图；闲聊保存固定回答后结束，知识检索继续原有 RAG 流程。
     *
     * @param request 用户问题、会话标识和 RAG 选项
     * @param userId 请求线程校验后的用户标识，所有持久化沿用该用户作用域
     * @param conversationId 归一化后的会话标识
     * @param emitter 已交由请求线程返回的 SSE 输出通道
     * @param closed 客户端连接状态
     * @param finished 流终态标识，防止重复落库和结束通知
     */
    private void executeStream(ChatStreamRequest request, String userId, String conversationId,
                               SseEmitter emitter, AtomicBoolean closed, AtomicBoolean finished) {
        try {
            // 排队期间已断开的连接不再启动数据库及模型任务。
            if (closed.get()) {
                return;
            }

            // 1. 会话创建: 校验会话 ID 是否存在；新会话先使用问题前 8 个字符作为标题，再异步改写标题并持久化。
            initializeConversation(userId, conversationId, request.getContent());

            // 先在原请求主体的权限范围内读取历史，再写入当前问题，避免将当前问题重复传给识别器。
            List<MessageVO> history = messageService.recentForUser(userId, conversationId, 10);
            String assistantMessageId = UUID.randomUUID().toString().replace("-", "");
            MessageCreateRequest userMessageRequest = toUserMessageRequest(request);
            messageService.createForUser(userId, conversationId, userMessageRequest);
            ChatStreamEvent start = ChatStreamEvent.of("start", conversationId);
            start.setUserMessageId(userMessageRequest.getMessageId());
            start.setMessageId(assistantMessageId);
            start.setDone(false);
            send(emitter, start, closed);
            if (closed.get()) {
                return;
            }

            // 意图识别先于任何 RAG 组装；仅合法的 CHAT 结果允许短路后续模型和检索调用。
            long intentStartedAt = System.nanoTime();
            var intentResult = new KnowNexusIntentRecognizer(titleChatModel, emitter).recognize(request.getContent(), history);
            if (closed.get()) {
                return;
            }
            if (intentResult.intent() == ChatIntent.CHAT) {
                completeChatReply(userId, conversationId, assistantMessageId,
                        emitter, closed, finished, intentStartedAt);
                return;
            }

            // 2. ============= 使用Langchain4j提供的模块化RAG来组装RAG的各个流程 ===============
            // ACL 在检索前实时计算；空集合使用不可能的正数 ID，确保默认拒绝而不是退化为无过滤查询。
            List<Long> accessibleDocIds = documentAuthorizationService.findAccessibleDocumentIds(Long.parseLong(userId));
            Filter documentAccessFilter = accessibleDocIds.isEmpty()
                    ? metadataKey(DOC_ID).isEqualTo(-1L)
                    : metadataKey(DOC_ID).isIn(accessibleDocIds);
            // 全文检索
            KnowNexusElasticsearchContentRetriever fullTextRetriever = KnowNexusElasticsearchContentRetriever.builder()
                    .configuration(ElasticsearchConfigurationFullText.builder().build())
                    .restClient(restClient)
                    .embeddingModel(openAiEmbeddingModel)
                    .knowledgeSegmentService(documentSegmentService)
                    .indexName(INDEX_NAME)
                    .filter(documentAccessFilter)
                    .maxResults(5)
                    .emitter(emitter)
                    .build();
            // 向量检索
            KnowNexusElasticsearchContentRetriever embeddingRetriever = KnowNexusElasticsearchContentRetriever.builder()
                    .configuration(ElasticsearchConfigurationKnn.builder().build())
                    .maxResults(5)
                    .minScore(0.5)
                    .embeddingModel(openAiEmbeddingModel)
                    .restClient(restClient)
                    .indexName(INDEX_NAME)
                    .knowledgeSegmentService(documentSegmentService)
                    .filter(documentAccessFilter)
                    .emitter(emitter)
                    .build();

            // 内容注入器
            ContentInjector contentInjector = new DefaultContentInjector();

            OnnxScoringModel scoringModel = BgeScoringModel.getInstance();
            // 内容聚合器
            KnowNexusHybridContentAggregator contentAggregator = new KnowNexusHybridContentAggregator(
                    KnowNexusReRankingContentAggregator.builder()
                            .scoringModel(scoringModel)
                            .minScore(0.6)
                            .maxResults(5)
                            .querySelector(queryToContents -> queryToContents.keySet().iterator().next())
                            .build(), emitter
            );


            // 查询改写
            KnowNexusQueryTransformer knowNexusQueryTransformer = new KnowNexusQueryTransformer(emitter, titleChatModel);

            RetrievalAugmentor retrievalAugmentor = DefaultRetrievalAugmentor.builder()
                    .queryRouter(new KnowNexusQueryRouter(List.of(embeddingRetriever, fullTextRetriever), titleChatModel, emitter))
                    .queryTransformer(knowNexusQueryTransformer) // 查询改写
                    .contentAggregator(contentAggregator) // 内容聚合
                    .contentInjector(contentInjector) // 内容注入
                    .build();

            KnowNexusChatAiService knowNexusChatAiService = AiServices.builder(KnowNexusChatAiService.class)
                    .streamingChatModel(ragChatModel == null ? streamingChatModel : ragChatModel)
                    .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                            .id(memoryId)
                            .maxMessages(10)
                            .chatMemoryStore(databaseChatMemoryStore)
                            .build())
                    .systemMessage("你是RAG助手")
                    .retrievalAugmentor(retrievalAugmentor)
                    .build();

            // ========== 核心对话逻辑 =============
            StringBuilder answer = new StringBuilder();
            long startedAt = System.nanoTime();
            knowNexusChatAiService.streamChat(conversationId, request.getContent())
                    .doOnNext(token -> {
                        if (finished.get() || !StringUtils.hasText(token)) {
                            return;
                        }
                        answer.append(token);
                        ChatStreamEvent delta = ChatStreamEvent.of("delta", conversationId);
                        delta.setMessageId(assistantMessageId);
                        delta.setDelta(token);
                        delta.setDone(false);
                        send(emitter, delta, closed);
                    })
                    .doOnComplete(() -> {
                        if (!finished.compareAndSet(false, true)) {
                            return;
                        }
                        try {
                            int latencyMs = elapsedMillis(startedAt);
                            String referencesJson = JSON.toJSONString(contentAggregator.getReferences());
                            saveAssistantMessage(userId, conversationId, assistantMessageId,
                                    answer.toString(), null, null, latencyMs, referencesJson, "COMPLETED");
                            sendReferences(emitter, closed, conversationId, assistantMessageId,
                                    contentAggregator.getReferences());
                            ChatStreamEvent complete = ChatStreamEvent.of("complete", conversationId);
                            complete.setMessageId(assistantMessageId);
                            complete.setDone(true);
                            complete.setLatencyMs(latencyMs);
                            if (!closed.get()) {
                                send(emitter, complete, closed);
                                emitter.complete();
                            }
                        } catch (Exception ex) {
                            log.error("RAG 流完成后助手消息落库失败, conversationId={}", conversationId, ex);
                            sendFailureEvent(emitter, closed, conversationId, assistantMessageId,
                                    ChatErrorCode.STREAM_FAILED.getErrorCode(), ChatErrorCode.STREAM_FAILED.getErrorMessage());
                        }
                    })
                    .doOnError(error -> {
                        log.error("RAG 流式回答生成失败, conversationId={}", conversationId, error);
                        if (!finished.compareAndSet(false, true)) {
                            return;
                        }
                        if (answer.length() > 0) {
                            try {
                                String referencesJson = JSON.toJSONString(contentAggregator.getReferences());
                                saveAssistantMessage(userId, conversationId, assistantMessageId,
                                        answer.toString(), null, null, elapsedMillis(startedAt), referencesJson, "FAILED");
                            } catch (Exception persistenceError) {
                                log.error("RAG 流失败内容落库失败, conversationId={}", conversationId, persistenceError);
                            }
                        }
                        sendFailureEvent(emitter, closed, conversationId, assistantMessageId,
                                ChatErrorCode.STREAM_FAILED.getErrorCode(), ChatErrorCode.STREAM_FAILED.getErrorMessage());
                    })
                    .subscribe(ignored -> { }, ignored -> { });

        } catch (BizException ex) {
            sendFailure(emitter, closed, finished, request.getConversationId(), null, ex.getErrorCode(), ex.getErrorMessage());
        } catch (Exception ex) {
            log.error("启动流式问答失败, conversationId={}", request.getConversationId(), ex);
            sendFailure(emitter, closed, finished, request.getConversationId(), null, ChatErrorCode.STREAM_FAILED);
        }
    }

    /**
     * 保存并推送闲聊固定回答，通过同一终态标识保证只结束一次，不执行后续 RAG。
     *
     * @param userId 请求线程捕获的已认证主体，后台落库不得重新读取登录上下文
     * @param conversationId 已完成归属校验的会话标识
     * @param assistantMessageId 与开始事件关联的助手消息标识
     * @param emitter SSE 输出通道
     * @param closed 连接关闭状态
     * @param finished 流终态标识
     * @param startedAt 意图识别开始时的纳秒值
     */
    private void completeChatReply(String userId, String conversationId, String assistantMessageId,
                                   SseEmitter emitter, AtomicBoolean closed, AtomicBoolean finished, long startedAt) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }
        try {
            int latencyMs = elapsedMillis(startedAt);
            saveAssistantMessage(userId, conversationId, assistantMessageId,
                    CHAT_FIXED_REPLY, null, null, latencyMs, null, "COMPLETED");
            // 闲聊未经过 AiServices，写库后失效旧记忆缓存，下一轮从数据库恢复完整对话。
            databaseChatMemoryStore.evictCache(conversationId);
            ChatStreamEvent delta = ChatStreamEvent.of("delta", conversationId);
            delta.setMessageId(assistantMessageId);
            delta.setDelta(CHAT_FIXED_REPLY);
            delta.setDone(false);
            send(emitter, delta, closed);
            ChatStreamEvent complete = ChatStreamEvent.of("complete", conversationId);
            complete.setMessageId(assistantMessageId);
            complete.setDone(true);
            complete.setLatencyMs(latencyMs);
            if (!closed.get()) {
                send(emitter, complete, closed);
                emitter.complete();
            }
        } catch (Exception ex) {
            log.error("闲聊固定回答处理失败, conversationId={}, exceptionType={}",
                    conversationId, ex.getClass().getSimpleName());
            sendFailureEvent(emitter, closed, conversationId, assistantMessageId,
                    ChatErrorCode.STREAM_FAILED.getErrorCode(), ChatErrorCode.STREAM_FAILED.getErrorMessage());
        }
    }

    /**
     * 确保会话属于当前用户；首次请求创建默认标题，并异步提交标题改写任务。
     *
     * @param userId 当前登录用户
     * @param conversationId 请求中的会话标识
     * @param question 首条用户问题
     * @throws BizException 会话标识不属于当前用户且无法创建时抛出
     */
    private void initializeConversation(String userId, String conversationId, String question) {
        if (conversationMapper == null) {
            throw new BizException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        ChatConversation existing = conversationMapper.selectOne(new LambdaQueryWrapper<ChatConversation>()
                .eq(ChatConversation::getConversationId, conversationId)
                .eq(ChatConversation::getUserId, userId));
        if (existing != null) {
            return;
        }

        String defaultTitle = defaultTitle(question);
        ChatConversation conversation = new ChatConversation();
        conversation.setConversationId(conversationId);
        conversation.setUserId(userId);
        conversation.setTitle(defaultTitle);
        conversation.setMessageCount(0);
        conversation.setStatus("active");
        try {
            conversationMapper.insert(conversation);
        } catch (DataIntegrityViolationException ex) {
            ChatConversation ownerConversation = conversationMapper.selectOne(new LambdaQueryWrapper<ChatConversation>()
                    .eq(ChatConversation::getConversationId, conversationId)
                    .eq(ChatConversation::getUserId, userId));
            if (ownerConversation == null) {
                throw new BizException(ChatErrorCode.CONVERSATION_NOT_FOUND);
            }
            return;
        }
        // TODO
//        rewriteTitleAsync(userId, conversationId, defaultTitle, question);
    }

    /**
     * 生成不超过八个字符的初始会话标题。
     *
     * @param question 用户问题
     * @return 默认标题
     */
    private String defaultTitle(String question) {
        String normalized = question == null ? "" : question.trim();
        int end = normalized.offsetByCodePoints(0, Math.min(8, normalized.codePointCount(0, normalized.length())));
        return normalized.substring(0, end);
    }

    /**
     * 异步调用标题模型并条件更新会话，避免覆盖用户在此期间手动修改的标题。
     *
     * @param userId 当前用户
     * @param conversationId 会话标识
     * @param defaultTitle 创建时的默认标题
     * @param question 首条用户问题
     */
    private void rewriteTitleAsync(String userId, String conversationId, String defaultTitle, String question) {
        if (titleChatModel == null) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                String prompt = "请将下面的用户问题概括为简洁的中文会话标题，最多12个汉字，只输出标题文本，不要引号、标点或解释：\n"
                        + question.trim();
                String rewrittenTitle = titleChatModel.chat(prompt);
                if (!StringUtils.hasText(rewrittenTitle)) {
                    return;
                }
                String normalizedTitle = rewrittenTitle.trim().replaceAll("[\\r\\n]+", " ");
                if (normalizedTitle.length() > 512) {
                    normalizedTitle = normalizedTitle.substring(0, 512);
                }
                conversationMapper.update(null, new LambdaUpdateWrapper<ChatConversation>()
                        .eq(ChatConversation::getConversationId, conversationId)
                        .eq(ChatConversation::getUserId, userId)
                        .eq(ChatConversation::getTitle, defaultTitle)
                        .set(ChatConversation::getTitle, normalizedTitle)
                        .setSql("lock_version = lock_version + 1"));
            } catch (Exception ex) {
                log.warn("会话标题改写失败, conversationId={}", conversationId, ex);
            }
        });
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
        message.setRole(ChatMessageRole.USER);
        message.setContent(request.getContent().trim());
        message.setMetadata(JSON.toJSONString(Map.of("source", "chat_stream")));
        return message;
    }

    /**
     * 执行可选的知识库检索；空结果时保持普通问答提示。
     *
     * @param request 流式请求
     * @param question 经过改写后用于检索的问题
     * @return 检索到的上下文文本，无结果时返回 null
     */
    private String loadRagContext(ChatStreamRequest request, String question) {
        if (!Boolean.TRUE.equals(request.getEnableRag())) {
            return null;
        }
        return vectorStoreService.search(question,
                request.getRagMinScore() == null ? 0.7 : request.getRagMinScore());
    }

    /**
     * 结合最近历史改写当前问题，并记录模型耗时、token 用量及前后问题。
     *
     * @param userId 当前用户标识
     * @param conversationId 当前会话标识
     * @param originalQuestion 用户原始问题
     * @param history 最近的历史消息
     * @return 改写后的问题；模型不可用或调用失败时返回原问题
     */
    private String rewriteQuestion(String userId, String conversationId, String originalQuestion,
                                   List<MessageVO> history) {
        long startedAt = System.nanoTime();
        String rewrittenQuestion = originalQuestion;
        String modelName = null;
        Integer promptTokens = null;
        Integer completionTokens = null;
        String status = "FAILED";
        String failureReason = null;
        try {
            if (titleChatModel == null) {
                failureReason = "model_unavailable";
                return originalQuestion;
            }
            ChatResponse response = titleChatModel.chat(UserMessage.from(buildRewritePrompt(originalQuestion, history)));
            if (response != null) {
                modelName = response.modelName();
                TokenUsage usage = response.tokenUsage();
                if (usage != null) {
                    promptTokens = usage.inputTokenCount();
                    completionTokens = usage.outputTokenCount();
                }
                String candidate = response.aiMessage() == null ? null : response.aiMessage().text();
                if (StringUtils.hasText(candidate)) {
                    rewrittenQuestion = candidate.trim();
                    status = "COMPLETED";
                } else {
                    failureReason = "empty_rewrite";
                }
            } else {
                failureReason = "empty_response";
            }
            return rewrittenQuestion;
        } catch (Exception ex) {
            failureReason = ex.getClass().getSimpleName();
            log.warn("问题改写模型调用失败, conversationId={}, exceptionType={}",
                    conversationId, ex.getClass().getSimpleName());
            return originalQuestion;
        } finally {
            int latencyMs = elapsedMillis(startedAt);
            int totalTokens = (promptTokens == null ? 0 : promptTokens)
                    + (completionTokens == null ? 0 : completionTokens);
            log.info("问题改写审计 userId={}, conversationId={}, historyCount={}, status={}, model={}, latencyMs={}, "
                            + "promptTokens={}, completionTokens={}, totalTokens={}, failureReason={}, "
                            + "originalQuestion=[{}], rewrittenQuestion=[{}]",
                    userId, conversationId, history.size(), status, modelName, latencyMs, promptTokens, completionTokens,
                    totalTokens, failureReason, JSON.toJSONString(originalQuestion),
                    JSON.toJSONString(rewrittenQuestion));
        }
    }

    /**
     * 组装包含历史上下文的问题改写提示，并限制历史文本长度。
     *
     * @param question 当前原始问题
     * @param history 当前会话最近消息
     * @return 用于问题改写模型的提示文本
     */
    private String buildRewritePrompt(String question, List<MessageVO> history) {
        StringBuilder prompt = new StringBuilder("请结合对话历史，将用户的最新问题改写成脱离上下文也能理解的完整问题。"
                + "保留原问题意图、专有名词和约束，不要回答问题；只输出改写后的问题，不要解释。\n\n对话历史：\n");
        for (MessageVO message : history) {
            String content = StringUtils.hasText(message.getTransformContent())
                    ? message.getTransformContent() : message.getContent();
            if (!StringUtils.hasText(content)) {
                continue;
            }
            String normalized = content.length() > 2000 ? content.substring(0, 2000) : content;
            prompt.append(message.getRole()).append("：").append(normalized).append('\n');
        }
        return prompt.append("\n最新问题：\n").append(question).toString();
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
                String content = StringUtils.hasText(message.getTransformContent())
                        ? message.getTransformContent() : message.getContent();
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

    /** 推送最终检索引用，事件在助手消息持久化后、complete 事件前发送。
     *
     * @param emitter SSE 输出通道
     * @param closed 客户端连接状态
     * @param conversationId 会话唯一标识
     * @param messageId 助手消息唯一标识
     * @param references 本轮检索引用
     */
    private void sendReferences(SseEmitter emitter, AtomicBoolean closed, String conversationId,
                                String messageId, List<RagReference> references) {
        ChatStreamEvent event = ChatStreamEvent.of(SseEventType.REFERENCES.getEventName(), conversationId);
        event.setMessageId(messageId);
        event.setReferences(references);
        send(emitter, event, closed);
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
        request.setRole(ChatMessageRole.ASSISTANT);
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
