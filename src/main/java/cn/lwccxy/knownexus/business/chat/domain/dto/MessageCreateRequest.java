package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 创建会话消息请求；JSON 字段必须是合法 JSON 文本。 */
@Data
public class MessageCreateRequest {
    @Size(max = 64)
    private String messageId;

    @NotBlank
    @Pattern(regexp = "(?i)USER|ASSISTANT")
    private String role;

    @NotBlank
    private String content;

    private String transformContent;

    @Min(0)
    private Integer promptTokens;

    @Min(0)
    private Integer completionTokens;

    @Size(max = 128)
    private String modelName;

    @Min(0)
    private Integer latencyMs;

    private String ragReferences;
    private String metadata;

    @Min(0)
    @jakarta.validation.constraints.Max(1)
    private Integer cacheHit = 0;
}
