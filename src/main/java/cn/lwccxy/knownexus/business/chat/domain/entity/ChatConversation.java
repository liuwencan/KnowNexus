package cn.lwccxy.knownexus.business.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 映射 AI 对话会话表。 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("chat_conversation")
public class ChatConversation extends ChatBaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String conversationId;
    private String userId;
    private String kbId;
    private String title;
    private Integer messageCount;
    private LocalDateTime lastMessageAt;
    private String lastMessagePreview;
    private String status;
}
