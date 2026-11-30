package cn.lwccxy.knownexus.business.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 映射 AI 对话消息表；JSON 字段以原始 JSON 文本保存，避免丢失 RAG 引用结构。 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("chat_message")
public class ChatMessage extends ChatBaseEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String messageId;
    private String conversationId;
    private String role;
    private String content;
    private String transformContent;
    private Integer promptTokens;
    private Integer completionTokens;
    private String modelName;
    private Integer latencyMs;
    private String ragReferences;
    private String metadata;
    private Integer cacheHit;
    private Integer helpful;
    private String feedbackComment;
    private LocalDateTime feedbackAt;
}
