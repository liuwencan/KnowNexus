package cn.lwccxy.knownexus.business.chat.service;

import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationQueryRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.vo.ConversationVO;
import cn.lwccxy.knownexus.common.response.PageResponse;

/** 提供当前用户可见的会话生命周期和列表查询。 */
public interface ConversationService {
    /** @param query 筛选和分页参数 @return 当前用户的会话分页 */
    PageResponse<ConversationVO> page(ConversationQueryRequest query);

    /** @param conversationId 会话唯一标识 @return 会话详情 */
    ConversationVO get(String conversationId);

    /** @param request 创建参数 @return 新建会话 */
    ConversationVO create(ConversationCreateRequest request);

    /** @param conversationId 会话唯一标识 @param request 更新参数 @return 更新后的会话 */
    ConversationVO update(String conversationId, ConversationUpdateRequest request);

    /** @param conversationId 会话唯一标识 逻辑删除会话及其消息 */
    void delete(String conversationId);
}
