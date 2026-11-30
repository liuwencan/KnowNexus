package cn.lwccxy.knownexus.business.chat.exception;

import cn.lwccxy.knownexus.common.exception.BaseExceptionInterface;

/** 会话和消息模块对外稳定的业务错误码。 */
public enum ChatErrorCode implements BaseExceptionInterface {
    CONVERSATION_NOT_FOUND("CHAT_CONVERSATION_NOT_FOUND", "Conversation not found"),
    MESSAGE_NOT_FOUND("CHAT_MESSAGE_NOT_FOUND", "Message not found"),
    CONVERSATION_ID_EXISTS("CHAT_CONVERSATION_ID_EXISTS", "Conversation id already exists"),
    MESSAGE_ID_EXISTS("CHAT_MESSAGE_ID_EXISTS", "Message id already exists"),
    CONVERSATION_ARCHIVED("CHAT_CONVERSATION_ARCHIVED", "Conversation is archived"),
    VERSION_CONFLICT("CHAT_VERSION_CONFLICT", "Resource was modified by another request"),
    INVALID_JSON("CHAT_INVALID_JSON", "Invalid JSON field"),
    INVALID_FEEDBACK("CHAT_INVALID_FEEDBACK", "Feedback is only supported for assistant messages"),
    STREAM_FAILED("CHAT_STREAM_FAILED", "Chat generation failed");

    private final String errorCode;
    private final String errorMessage;

    /** 初始化错误码和安全提示。 */
    ChatErrorCode(String errorCode, String errorMessage) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    /** @return 稳定错误码 */
    @Override
    public String getErrorCode() {
        return errorCode;
    }

    /** @return 面向客户端的安全消息 */
    @Override
    public String getErrorMessage() {
        return errorMessage;
    }
}
