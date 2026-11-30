package cn.lwccxy.knownexus.business.chat.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationCreateRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationQueryRequest;
import cn.lwccxy.knownexus.business.chat.domain.dto.ConversationUpdateRequest;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatConversation;
import cn.lwccxy.knownexus.business.chat.domain.entity.ChatMessage;
import cn.lwccxy.knownexus.business.chat.domain.vo.ConversationVO;
import cn.lwccxy.knownexus.business.chat.exception.ChatErrorCode;
import cn.lwccxy.knownexus.business.chat.mapper.ChatConversationMapper;
import cn.lwccxy.knownexus.business.chat.mapper.ChatMessageMapper;
import cn.lwccxy.knownexus.business.chat.service.ConversationService;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/** 会话服务实现；所有查询都绑定当前登录用户，避免跨用户访问会话。 */
@Service
public class ConversationServiceImpl implements ConversationService {
    private final ChatConversationMapper conversationMapper;
    private final ChatMessageMapper messageMapper;

    /** 构造会话服务。 */
    public ConversationServiceImpl(ChatConversationMapper conversationMapper, ChatMessageMapper messageMapper) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
    }

    /** {@inheritDoc} */
    @Override
    public PageResponse<ConversationVO> page(ConversationQueryRequest query) {
        String userId = currentUserId();
        LambdaQueryWrapper<ChatConversation> wrapper = new LambdaQueryWrapper<ChatConversation>()
                .eq(ChatConversation::getUserId, userId)
                .orderByDesc(ChatConversation::getUpdatedAt)
                .orderByDesc(ChatConversation::getId);
        if (StringUtils.hasText(query.getKbId())) {
            wrapper.eq(ChatConversation::getKbId, query.getKbId().trim());
        }
        if (StringUtils.hasText(query.getTitle())) {
            wrapper.like(ChatConversation::getTitle, query.getTitle().trim());
        }
        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(ChatConversation::getStatus, query.getStatus().trim().toLowerCase());
        }
        Page<ChatConversation> result = conversationMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        return PageResponse.success(result.getRecords().stream().map(this::toVO).toList(),
                result.getCurrent(), result.getTotal(), result.getSize());
    }

    /** {@inheritDoc} */
    @Override
    public ConversationVO get(String conversationId) {
        return toVO(requiredOwned(conversationId));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO create(ConversationCreateRequest request) {
        ChatConversation conversation = new ChatConversation();
        conversation.setConversationId(UUID.randomUUID().toString().replace("-", ""));
        conversation.setUserId(currentUserId());
        conversation.setKbId(trimToNull(request.getKbId()));
        conversation.setTitle(trimToNull(request.getTitle()));
        conversation.setMessageCount(0);
        conversation.setStatus("active");
        try {
            conversationMapper.insert(conversation);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ChatErrorCode.CONVERSATION_ID_EXISTS);
        }
        return toVO(conversationMapper.selectById(conversation.getId()));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConversationVO update(String conversationId, ConversationUpdateRequest request) {
        ChatConversation conversation = requiredOwned(conversationId);
        if (request.getTitle() == null && request.getStatus() == null) {
            throw new BizException(AuthErrorCode.INVALID_PARAMETER);
        }
        if (request.getTitle() != null) {
            conversation.setTitle(trimToNull(request.getTitle()));
        }
        if (request.getStatus() != null) {
            conversation.setStatus(request.getStatus().trim().toLowerCase());
        }
        conversation.setLockVersion(request.getLockVersion());
        if (conversationMapper.updateById(conversation) == 0) {
            throw new BizException(ChatErrorCode.VERSION_CONFLICT);
        }
        return toVO(conversationMapper.selectById(conversation.getId()));
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String conversationId) {
        ChatConversation conversation = requiredOwned(conversationId);
        messageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getConversationId, conversationId));
        if (conversationMapper.deleteById(conversation.getId()) == 0) {
            throw new BizException(ChatErrorCode.VERSION_CONFLICT);
        }
    }

    /** 获取当前登录主体，受保护接口在 Redis 会话不可用时由统一处理器失败关闭。 */
    private String currentUserId() {
        StpUtil.checkLogin();
        return StpUtil.getLoginIdAsString();
    }

    /** 查询并校验当前用户拥有的会话。 */
    public ChatConversation requiredOwned(String conversationId) {
        ChatConversation conversation = conversationMapper.selectOne(new LambdaQueryWrapper<ChatConversation>()
                .eq(ChatConversation::getConversationId, conversationId)
                .eq(ChatConversation::getUserId, currentUserId()));
        if (conversation == null) {
            throw new BizException(ChatErrorCode.CONVERSATION_NOT_FOUND);
        }
        return conversation;
    }

    /** 将实体转换为不暴露逻辑删除字段的会话视图。 */
    private ConversationVO toVO(ChatConversation conversation) {
        ConversationVO vo = new ConversationVO();
        vo.setId(conversation.getId());
        vo.setConversationId(conversation.getConversationId());
        vo.setUserId(conversation.getUserId());
        vo.setKbId(conversation.getKbId());
        vo.setTitle(conversation.getTitle());
        vo.setMessageCount(conversation.getMessageCount());
        vo.setLastMessageAt(conversation.getLastMessageAt());
        vo.setLastMessagePreview(conversation.getLastMessagePreview());
        vo.setStatus(conversation.getStatus());
        vo.setLockVersion(conversation.getLockVersion());
        vo.setCreatedAt(conversation.getCreatedAt());
        vo.setUpdatedAt(conversation.getUpdatedAt());
        return vo;
    }

    /** 将可选文本归一化为空值，避免标题和知识库编号保存空白串。 */
    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
