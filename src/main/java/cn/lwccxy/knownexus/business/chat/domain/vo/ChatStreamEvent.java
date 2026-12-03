package cn.lwccxy.knownexus.business.chat.domain.vo;

import cn.lwccxy.knownexus.rag.model.RagReference;
import lombok.Data;

import java.util.List;

/** SSE 流事件；前端根据 type 区分开始、增量、完成和错误状态。 */
@Data
public class ChatStreamEvent {
    private String type;
    private String conversationId;
    private String userMessageId;
    private String messageId;
    private String delta;
    private Boolean done;
    private Integer promptTokens;
    private Integer completionTokens;
    private String modelName;
    private Integer latencyMs;
    private String ragReferences;
    private List<RagReference> references;
    private String errorCode;
    private String message;

    /**
     * 创建带事件类型和会话标识的事件。
     *
     * @param type 事件类型
     * @param conversationId 会话唯一标识
     * @return 初始化后的 SSE 事件
     */
    public static ChatStreamEvent of(String type, String conversationId) {
        ChatStreamEvent event = new ChatStreamEvent();
        event.setType(type);
        event.setConversationId(conversationId);
        return event;
    }
}
