package cn.lwccxy.knownexus.business.chat.service;

import cn.lwccxy.knownexus.business.chat.domain.dto.MessageCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageFeedbackRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatMessage;
import cn.lwccxy.knownexus.business.chat.domain.vo.MessageVO;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;

import java.util.List;

/** 提供当前用户会话消息的查询、维护和评价。 */
public interface MessageService {
    /** @param conversationId 会话唯一标识 @param query 分页参数 @return 按消息顺序的分页 */
    PageResponse<MessageVO> page(String conversationId, PageQuery query);

    /** @param conversationId 会话唯一标识 @param messageId 消息唯一标识 @return 消息详情 */
    MessageVO get(String conversationId, String messageId);

    /** @param conversationId 会话唯一标识 @param request 创建参数 @return 新消息 */
    MessageVO create(String conversationId, MessageCreateRequest request);

    /**
     * 使用已完成认证的主体写入消息，供异步流式回调复用原请求的权限边界。
     *
     * @param userId 已从 Sa-Token 会话捕获的用户标识
     * @param conversationId 会话唯一标识
     * @param request 创建参数
     * @return 新消息
     */
    MessageVO createForUser(String userId, String conversationId, MessageCreateRequest request);

    /**
     * 查询已认证用户会话中供模型使用的最近消息。
     *
     * @param userId 已认证主体标识
     * @param conversationId 会话唯一标识
     * @param limit 最大消息条数，服务实现限制上限
     * @return 按时间正序排列的消息
     */
    List<MessageVO> recentForUser(String userId, String conversationId, int limit);

    /** @param conversationId 会话唯一标识 @param messageId 消息唯一标识 @param request 更新参数 @return 更新后的消息 */
    MessageVO update(String conversationId, String messageId, MessageUpdateRequest request);

    /** @param conversationId 会话唯一标识 @param messageId 消息唯一标识 @param request 评价参数 @return 更新后的消息 */
    MessageVO feedback(String conversationId, String messageId, MessageFeedbackRequest request);

    /** @param conversationId 会话唯一标识 @param messageId 消息唯一标识 逻辑删除消息 */
    void delete(String conversationId, String messageId);

    /**
     * 跳过当前轮次刚写入的 USER 消息，获取会话最近的历史消息。
     *
     * @param conversationId 会话ID
     * @param limit 最大历史消息条数，非正数时返回空列表
     * @return 按创建时间和主键正序排列的历史消息
     */
    List<ChatMessage> getRecentMessages(String conversationId, int limit);

    /**
     * 删除会话的所有消息
     *
     * @param conversationId 会话ID
     * @return 是否成功
     */
    boolean deleteMessagesByConversationId(String conversationId);
}
