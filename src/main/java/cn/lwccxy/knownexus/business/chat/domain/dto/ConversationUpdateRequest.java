package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 更新会话标题或状态的请求，必须携带读取时的版本号。 */
@Data
public class ConversationUpdateRequest {
    @Size(max = 512)
    private String title;

    @Pattern(regexp = "(?i)active|archived")
    private String status;

    @NotNull
    @Min(0)
    private Integer lockVersion;
}
