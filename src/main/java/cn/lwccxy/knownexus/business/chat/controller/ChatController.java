package cn.lwccxy.knownexus.business.chat.controller;

import cn.lwccxy.knownexus.business.chat.domain.dto.ChatStreamRequest;
import cn.lwccxy.knownexus.business.chat.service.ChatStreamService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 提供真正的 RAG 对话流式接口；历史 CRUD 仍由 ConversationController 和 MessageController 提供。 */
@RestController
@RequestMapping("/api/chat/conversations")
public class ChatController {
    private final ChatStreamService chatStreamService;

    /**
     * 构造流式对话控制器。
     *
     * @param chatStreamService 流式问答服务
     */
    public ChatController(ChatStreamService chatStreamService) {
        this.chatStreamService = chatStreamService;
    }

    /**
     * 启动指定会话的 SSE 流式问答。
     *
     * @param conversationId 当前用户会话唯一标识
     * @param request 用户问题及 RAG 选项
     * @return text/event-stream 响应
     */
    @PostMapping(value = "/{conversationId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String conversationId,
                             @Valid @RequestBody ChatStreamRequest request) {
        return chatStreamService.stream(conversationId, request);
    }
}
