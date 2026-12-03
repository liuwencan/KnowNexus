package cn.lwccxy.knownexus.business.document.exception;

import cn.lwccxy.knownexus.common.exception.BaseExceptionInterface;

/** 描述文档访问规则接口的业务错误。 */
public enum DocumentAclErrorCode implements BaseExceptionInterface {
    DOCUMENT_NOT_FOUND("DOCUMENT_NOT_FOUND", "Document not found"),
    DOCUMENT_ACL_NOT_FOUND("DOCUMENT_ACL_NOT_FOUND", "Document access rule not found"),
    ACL_PRINCIPAL_NOT_FOUND("ACL_PRINCIPAL_NOT_FOUND", "Access principal not found"),
    ACL_RULE_EXISTS("ACL_RULE_EXISTS", "Access rule already exists");

    private final String errorCode;
    private final String errorMessage;

    /**
     * 初始化错误码和对外安全消息。
     *
     * @param errorCode 稳定的接口错误码
     * @param errorMessage 不包含内部数据的对外消息
     */
    DocumentAclErrorCode(String errorCode, String errorMessage) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    /**
     * 获取错误码。
     *
     * @return 稳定的接口错误码
     */
    @Override
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * 获取对外错误消息。
     *
     * @return 安全的错误消息
     */
    @Override
    public String getErrorMessage() {
        return errorMessage;
    }
}
