package cn.lwccxy.knownexus.business.chat.service.impl;

import com.alibaba.fastjson2.JSON;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageFeedbackRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.MessageUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatConversation;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatMessage;
import cn.lwccxy.knownexus.business.chat.domain.vo.MessageVO;
import cn.lwccxy.knownexus.business.chat.exception.ChatErrorCode;
import cn.lwccxy.knownexus.business.chat.enums.ChatMessageRole;
import cn.lwccxy.knownexus.business.chat.mapper.ChatConversationMapper;
import cn.lwccxy.knownexus.business.chat.mapper.ChatMessageMapper;
import cn.lwccxy.knownexus.business.chat.service.MessageService;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** 消息服务实现；消息的每个操作都先校验所属会话归属。 */
@Service
public class MessageServiceImpl implements MessageService {
    private final ChatMessageMapper messageMapper;
    private final ChatConversationMapper conversationMapper;

    /** 构造消息服务。 */
    public MessageServiceImpl(ChatMessageMapper messageMapper, ChatConversationMapper conversationMapper) {
        this.messageMapper = messageMapper;
        this.conversationMapper = conversationMapper;
    }

    /** {@inheritDoc} */
    @Override
    public PageResponse<MessageVO> page(String conversationId, PageQuery query) {
        requiredConversation(conversationId);
        Page<ChatMessage> result = messageMapper.selectPage(new Page<>(query.getPageNo(), query.getPageSize()),
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .orderByAsc(ChatMessage::getId));
        return PageResponse.success(result.getRecords().stream().map(this::toVO).toList(),
                result.getCurrent(), result.getTotal(), result.getSize());
    }

    /** {@inheritDoc} */
    @Override
    public MessageVO get(String conversationId, String messageId) {
        requiredConversation(conversationId);
        return toVO(requiredMessage(conversationId, messageId));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO create(String conversationId, MessageCreateRequest request) {
        return createForUser(currentUserId(), conversationId, request);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO createForUser(String userId, String conversationId, MessageCreateRequest request) {
        ChatConversation conversation = requiredConversation(conversationId, userId);
        ensureActive(conversation);
        ChatMessage message = new ChatMessage();
        message.setMessageId(StringUtils.hasText(request.getMessageId())
                ? request.getMessageId().trim() : UUID.randomUUID().toString().replace("-", ""));
        message.setConversationId(conversationId);
        message.setRole(request.getRole().name());
        message.setContent(request.getContent());
        message.setTransformContent(request.getTransformContent());
        message.setPromptTokens(request.getPromptTokens());
        message.setCompletionTokens(request.getCompletionTokens());
        message.setModelName(request.getModelName());
        message.setLatencyMs(request.getLatencyMs());
        message.setRagReferences(normalizeJson(request.getRagReferences()));
        message.setMetadata(normalizeJson(request.getMetadata()));
        message.setCacheHit(request.getCacheHit() == null ? 0 : request.getCacheHit());
        try {
            messageMapper.insert(message);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ChatErrorCode.MESSAGE_ID_EXISTS);
        }
        refreshConversationSummary(conversationId, userId);
        return toVO(messageMapper.selectById(message.getId()));
    }

    /** {@inheritDoc} */
    @Override
    public List<MessageVO> recentForUser(String userId, String conversationId, int limit) {
        requiredConversation(conversationId, userId);
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<ChatMessage> rows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + safeLimit));
        Collections.reverse(rows);
        return rows.stream().map(this::toVO).toList();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO update(String conversationId, String messageId, MessageUpdateRequest request) {
        requiredConversation(conversationId);
        ChatMessage message = requiredMessage(conversationId, messageId);
        if (request.getRole() != null) {
            message.setRole(request.getRole().name());
        }
        if (request.getContent() != null) message.setContent(request.getContent());
        if (request.getTransformContent() != null) message.setTransformContent(request.getTransformContent());
        if (request.getPromptTokens() != null) message.setPromptTokens(request.getPromptTokens());
        if (request.getCompletionTokens() != null) message.setCompletionTokens(request.getCompletionTokens());
        if (request.getModelName() != null) message.setModelName(request.getModelName());
        if (request.getLatencyMs() != null) message.setLatencyMs(request.getLatencyMs());
        if (request.getRagReferences() != null) message.setRagReferences(normalizeJson(request.getRagReferences()));
        if (request.getMetadata() != null) message.setMetadata(normalizeJson(request.getMetadata()));
        if (request.getCacheHit() != null) message.setCacheHit(request.getCacheHit());
        if (request.getLockVersion() == null) {
            throw new BizException(AuthErrorCode.INVALID_PARAMETER);
        }
        message.setLockVersion(request.getLockVersion());
        if (messageMapper.updateById(message) == 0) {
            throw new BizException(ChatErrorCode.VERSION_CONFLICT);
        }
        refreshConversationSummary(conversationId);
        return toVO(messageMapper.selectById(message.getId()));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageVO feedback(String conversationId, String messageId, MessageFeedbackRequest request) {
        requiredConversation(conversationId);
        ChatMessage message = requiredMessage(conversationId, messageId);
        if (!ChatMessageRole.ASSISTANT.name().equals(message.getRole())) {
            throw new BizException(ChatErrorCode.INVALID_FEEDBACK);
        }
        message.setHelpful(request.getHelpful());
        message.setFeedbackComment(request.getFeedbackComment());
        message.setFeedbackAt(LocalDateTime.now());
        message.setLockVersion(request.getLockVersion());
        if (messageMapper.updateById(message) == 0) {
            throw new BizException(ChatErrorCode.VERSION_CONFLICT);
        }
        return toVO(messageMapper.selectById(message.getId()));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String conversationId, String messageId) {
        requiredConversation(conversationId);
        ChatMessage message = requiredMessage(conversationId, messageId);
        if (messageMapper.deleteById(message.getId()) == 0) {
            throw new BizException(ChatErrorCode.VERSION_CONFLICT);
        }
        refreshConversationSummary(conversationId);
    }

    /** 校验会话属于当前用户并返回实体。 */
    private ChatConversation requiredConversation(String conversationId) {
        return requiredConversation(conversationId, currentUserId());
    }

    /** 校验会话属于指定的已认证主体，供异步模型回调使用。 */
    private ChatConversation requiredConversation(String conversationId, String userId) {
        ChatConversation conversation = conversationMapper.selectOne(new LambdaQueryWrapper<ChatConversation>()
                .eq(ChatConversation::getConversationId, conversationId)
                .eq(ChatConversation::getUserId, userId));
        if (conversation == null) {
            throw new BizException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        return conversation;
    }

    /** 校验消息同时属于指定会话和当前用户。 */
    private ChatMessage requiredMessage(String conversationId, String messageId) {
        ChatMessage message = messageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getMessageId, messageId));
        if (message == null) {
            throw new BizException(ChatErrorCode.MESSAGE_NOT_FOUND);
        }
        return message;
    }

    /** 归档会话只允许读取和评价，禁止继续写入消息。 */
    private void ensureActive(ChatConversation conversation) {
        if (!"active".equalsIgnoreCase(conversation.getStatus())) {
            throw new BizException(ChatErrorCode.CONVERSATION_ARCHIVED);
        }
    }

    /** 使用最新消息重算会话摘要和数量，保证删除、编辑后列表仍可直接渲染。 */
    private void refreshConversationSummary(String conversationId) {
        refreshConversationSummary(conversationId, currentUserId());
    }

    /** 使用指定用户作用域重算会话摘要，避免异步线程依赖请求线程令牌。 */
    private void refreshConversationSummary(String conversationId, String userId) {
        Long count = messageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId));
        ChatMessage latest = messageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT 1"));
        LambdaUpdateWrapper<ChatConversation> update = new LambdaUpdateWrapper<ChatConversation>()
                .eq(ChatConversation::getConversationId, conversationId)
                .eq(ChatConversation::getUserId, userId)
                .set(ChatConversation::getMessageCount, count.intValue())
                .set(ChatConversation::getLastMessageAt, latest == null ? null : latest.getCreatedAt())
                .set(ChatConversation::getLastMessagePreview, latest == null ? null : preview(latest.getContent()))
                .setSql("lock_version = lock_version + 1");
        conversationMapper.update(null, update);
    }

    /** 将消息内容截取为会话列表摘要，避免把完整回答带入列表。 */
    private String preview(String content) {
        if (content == null || content.length() <= 256) {
            return content;
        }
        return content.substring(0, 256);
    }

    /** 校验并规范化 JSON 字段，避免数据库 JSON 列收到非法文本。 */
    private String normalizeJson(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return JSON.toJSONString(JSON.parse(value));
        } catch (RuntimeException ex) {
            throw new BizException(ChatErrorCode.INVALID_JSON);
        }
    }

    /** 获取当前登录主体，令牌存储故障由统一异常处理器转换。 */
    private String currentUserId() {
        StpUtil.checkLogin();
        return StpUtil.getLoginIdAsString();
    }

    /** 将消息实体转换为前端 RAG 对话视图。 */
    private MessageVO toVO(ChatMessage message) {
        MessageVO vo = new MessageVO();
        vo.setId(message.getId());
        vo.setMessageId(message.getMessageId());
        vo.setConversationId(message.getConversationId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setTransformContent(message.getTransformContent());
        vo.setPromptTokens(message.getPromptTokens());
        vo.setCompletionTokens(message.getCompletionTokens());
        vo.setModelName(message.getModelName());
        vo.setLatencyMs(message.getLatencyMs());
        vo.setRagReferences(message.getRagReferences());
        vo.setMetadata(message.getMetadata());
        vo.setCacheHit(message.getCacheHit());
        vo.setHelpful(message.getHelpful());
        vo.setFeedbackComment(message.getFeedbackComment());
        vo.setFeedbackAt(message.getFeedbackAt());
        vo.setLockVersion(message.getLockVersion());
        vo.setCreatedAt(message.getCreatedAt());
        vo.setUpdatedAt(message.getUpdatedAt());
        return vo;
    }

    /**
     * 跳过当前轮次刚写入的 USER 消息，查询最近的历史消息并按时间正序返回。
     *
     * @param conversationId 会话唯一标识
     * @param limit 最大历史消息条数，非正数时返回空列表
     * @return 按创建时间和主键正序排列的历史消息
     */
    @Override
    public List<ChatMessage> getRecentMessages(String conversationId, int limit) {
        if (limit <= 0) {
            return Collections.emptyList();
        }
        int safeLimit = Math.min(limit, 50);
        // 当前轮次的 USER 消息在模型调用前已落库，查询记忆时只排除这一条，assistant 在模型完成后才新增。
        Page<ChatMessage> page = messageMapper.selectPage(
                new Page<>(1, (long) safeLimit + 1, false),
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .orderByDesc(ChatMessage::getCreatedAt)
                        .orderByDesc(ChatMessage::getId)
        );

        List<ChatMessage> records = page.getRecords();
        if (records.size() <= 1) {
            return Collections.emptyList();
        }

        // 复制历史记录后反转，避免修改分页结果或依赖其列表可变性。
        List<ChatMessage> history = new ArrayList<>(records.subList(1, Math.min(records.size(), safeLimit + 1)));
        Collections.reverse(history);
        return history;
    }

    /**
     * 删除指定会话的消息。
     *
     * @param conversationId 会话唯一标识
     * @return 是否删除了至少一条消息
     */
    @Override
    public boolean deleteMessagesByConversationId(String conversationId) {
        return messageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId)) > 0;
    }
}
