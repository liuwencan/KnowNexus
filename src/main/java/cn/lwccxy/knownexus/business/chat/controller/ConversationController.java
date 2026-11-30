package cn.lwccxy.knownexus.business.chat.controller;

import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationQueryRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.vo.ConversationVO;
import cn.lwccxy.knownexus.business.chat.service.ConversationService;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供当前登录用户的会话 CRUD 接口。 */
@RestController
@RequestMapping("/api/chat/conversations")
public class ConversationController {
    private final ConversationService conversationService;

    /** 构造会话控制器。 */
    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /** 分页查询当前用户的会话列表。 */
    @GetMapping
    public PageResponse<ConversationVO> page(@Valid ConversationQueryRequest query) {
        return conversationService.page(query);
    }

    /** 查询当前用户的会话详情。 */
    @GetMapping("/{conversationId}")
    public Response<ConversationVO> get(@PathVariable String conversationId) {
        return Response.success(conversationService.get(conversationId));
    }

    /** 创建一个新的 active 会话。 */
    @PostMapping
    public Response<ConversationVO> create(@Valid @RequestBody ConversationCreateRequest request) {
        return Response.success(conversationService.create(request));
    }

    /** 更新会话标题或归档状态。 */
    @PutMapping("/{conversationId}")
    public Response<ConversationVO> update(@PathVariable String conversationId,
                                           @Valid @RequestBody ConversationUpdateRequest request) {
        return Response.success(conversationService.update(conversationId, request));
    }

    /** 逻辑删除会话及其消息。 */
    @DeleteMapping("/{conversationId}")
    public Response<Void> delete(@PathVariable String conversationId) {
        conversationService.delete(conversationId);
        return Response.success();
    }
}
