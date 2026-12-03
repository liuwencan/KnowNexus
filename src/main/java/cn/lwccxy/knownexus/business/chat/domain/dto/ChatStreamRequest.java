package cn.lwccxy.knownexus.business.chat.domain.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 对话流式请求；用户身份从当前 Sa-Token 会话取得。 */
@Data
public class ChatStreamRequest {

    /** 可选的客户端消息幂等标识，不传则由服务端生成。 */
    @Size(max = 64)
    private String messageId;

    /** 用户问题正文。 */
    @NotBlank
    @Size(max = 10000)
    private String content;

    /** 必填的会话标识；同一会话持续复用，与单条消息的 messageId 相互独立。 */
    @NotBlank
    @Size(max = 64)
    private String conversationId;

    /** 是否执行知识库检索，默认开启。 */
    private Boolean enableRag = true;

    /** RAG 最低相似度阈值。 */
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private Double ragMinScore = 0.7;
}
