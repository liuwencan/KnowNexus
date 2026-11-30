package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 更新消息内容、模型统计或 RAG 展示数据的请求。 */
@Data
public class MessageUpdateRequest {
    @Pattern(regexp = "(?i)USER|ASSISTANT")
    private String role;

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
    private Integer cacheHit;

    @NotNull
    @Min(0)
    private Integer lockVersion;
}
