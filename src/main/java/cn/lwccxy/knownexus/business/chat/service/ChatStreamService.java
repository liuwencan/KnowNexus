package cn.lwccxy.knownexus.business.chat.service;

import cn.lwccxy.knownexus.business.chat.domain.dto.ChatStreamRequest;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 负责 RAG 对话的异步模型调用、SSE 增量推送和消息持久化。 */
public interface ChatStreamService {
    /**
     * 启动指定会话的流式问答。
     *
     * @param conversationId 当前用户拥有的会话唯一标识
     * @param request 用户问题和 RAG 选项
     * @return SSE 输出通道
     */
    SseEmitter stream(String conversationId, ChatStreamRequest request);
}
