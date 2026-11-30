package cn.lwccxy.knownexus.system.auth.exception;

import cn.lwccxy.knownexus.common.exception.BaseExceptionInterface;

/**
 * 统一描述认证与 RBAC 接口对外返回的业务错误。
 */
public enum AuthErrorCode implements BaseExceptionInterface {
    AUTH_NOT_LOGIN("AUTH_NOT_LOGIN", "Authentication required"),
    AUTH_INVALID_CREDENTIALS("AUTH_INVALID_CREDENTIALS", "Invalid username or password"),
    AUTH_FORBIDDEN("AUTH_FORBIDDEN", "Permission denied"),
    AUTH_REDIS_UNAVAILABLE("AUTH_REDIS_UNAVAILABLE", "Authentication service unavailable"),
    INVALID_PARAMETER("INVALID_PARAMETER", "Invalid request parameter"),
    USER_ALREADY_EXISTS("USER_ALREADY_EXISTS", "User already exists"),
    USER_NOT_FOUND("USER_NOT_FOUND", "User not found"),
    ROLE_NOT_FOUND("ROLE_NOT_FOUND", "Role not found"),
    DEPARTMENT_NOT_FOUND("DEPARTMENT_NOT_FOUND", "Department not found"),
    RESOURCE_CONFLICT("RESOURCE_CONFLICT", "Resource is still referenced");

    private final String errorCode;
    private final String errorMessage;

    /**
     * 初始化错误码和对外安全消息。
     *
     * @param errorCode 稳定的接口错误码
     * @param errorMessage 不包含敏感信息的错误消息
     */
    AuthErrorCode(String errorCode, String errorMessage) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    /**
     * 获取稳定的错误码。
     *
     * @return 错误码
     */
    @Override
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * 获取面向客户端的安全错误消息。
     *
     * @return 错误消息
     */
    @Override
    public String getErrorMessage() {
        return errorMessage;
    }
}
