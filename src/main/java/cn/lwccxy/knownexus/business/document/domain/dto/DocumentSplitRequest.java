package cn.lwccxy.knownexus.business.document.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 接收指定文档版本的分块配置；省略版本 ID 时兼容处理当前激活版本。 */
@Data
public class DocumentSplitRequest {
    @Positive
    private Long versionId;

    @NotBlank
    @Pattern(regexp = "LENGTH|TITLE|REGEX|SMART|SEPARATOR")
    private String splitType;

    @NotNull
    @Min(1)
    @Max(20000)
    private Integer chunkSize;

    @Min(0)
    private Integer overlap;

    @Min(1)
    @Max(6)
    private Integer titleLevel;

    @Size(max = 128)
    private String separator;

    @Size(max = 1024)
    private String regex;
}
