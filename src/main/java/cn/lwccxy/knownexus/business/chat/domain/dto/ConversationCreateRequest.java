package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 创建会话请求；用户身份由当前 Sa-Token 会话确定。 */
@Data
public class ConversationCreateRequest {
    @Size(max = 64)
    private String kbId;

    @Size(max = 512)
    private String title;
}
