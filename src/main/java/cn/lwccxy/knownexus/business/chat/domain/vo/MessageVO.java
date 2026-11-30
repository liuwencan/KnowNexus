package cn.lwccxy.knownexus.business.chat.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 面向 RAG 对话 UI 的消息视图，保留引用快照和扩展元数据 JSON。 */
@Data
public class MessageVO {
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
    private Integer lockVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
