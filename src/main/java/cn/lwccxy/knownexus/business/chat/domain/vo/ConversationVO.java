package cn.lwccxy.knownexus.business.chat.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 面向前端会话列表和会话详情的视图。 */
@Data
public class ConversationVO {
    private Long id;
    private String conversationId;
    private String userId;
    private String kbId;
    private String title;
    private Integer messageCount;
    private LocalDateTime lastMessageAt;
    private String lastMessagePreview;
    private String status;
    private Integer lockVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
