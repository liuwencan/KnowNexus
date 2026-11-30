package cn.lwccxy.knownexus.business.chat.controller;

import cn.lwccxy.knownexus.business.chat.domain.dto.MessageCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageFeedbackRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.vo.MessageVO;
import cn.lwccxy.knownexus.business.chat.service.MessageService;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供会话消息 CRUD 和回答评价接口；不包含对话流式生成。 */
@RestController
@RequestMapping("/api/chat/conversations/{conversationId}/messages")
public class MessageController {
    private final MessageService messageService;

    /** 构造消息控制器。 */
    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** 按创建顺序分页查询会话消息。 */
    @GetMapping
    public PageResponse<MessageVO> page(@PathVariable String conversationId, @Valid PageQuery query) {
        return messageService.page(conversationId, query);
    }

    /** 查询指定消息详情。 */
    @GetMapping("/{messageId}")
    public Response<MessageVO> get(@PathVariable String conversationId, @PathVariable String messageId) {
        return Response.success(messageService.get(conversationId, messageId));
    }

    /** 创建用户消息或已生成的助手消息记录。 */
    @PostMapping
    public Response<MessageVO> create(@PathVariable String conversationId,
                                      @Valid @RequestBody MessageCreateRequest request) {
        return Response.success(messageService.create(conversationId, request));
    }

    /** 更新消息内容、模型统计和 RAG 展示字段。 */
    @PutMapping("/{messageId}")
    public Response<MessageVO> update(@PathVariable String conversationId, @PathVariable String messageId,
                                      @Valid @RequestBody MessageUpdateRequest request) {
        return Response.success(messageService.update(conversationId, messageId, request));
    }

    /** 提交或修改助手消息评价。 */
    @PatchMapping("/{messageId}/feedback")
    public Response<MessageVO> feedback(@PathVariable String conversationId, @PathVariable String messageId,
                                        @Valid @RequestBody MessageFeedbackRequest request) {
        return Response.success(messageService.feedback(conversationId, messageId, request));
    }

    /** 逻辑删除指定消息并重算会话摘要。 */
    @DeleteMapping("/{messageId}")
    public Response<Void> delete(@PathVariable String conversationId, @PathVariable String messageId) {
        messageService.delete(conversationId, messageId);
        return Response.success();
    }
}
