package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 消息有帮助/无帮助评价请求。 */
@Data
public class MessageFeedbackRequest {
    @NotNull
    @Min(0)
    @Max(1)
    private Integer helpful;

    @Size(max = 1000)
    private String feedbackComment;

    @NotNull
    @Min(0)
    private Integer lockVersion;
}
