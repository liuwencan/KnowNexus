package cn.lwccxy.knownexus.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import jakarta.validation.ConstraintViolationException;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 统一以 JSON 返回建流前的异常，避免 SSE 请求的媒体类型约束掩盖原始错误。 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    /**
     * 将业务错误映射为统一 JSON 响应，保留认证、权限边界和资源冲突的状态码。
     *
     * @param ex 仅包含对外安全错误信息的业务异常
     * @return 与业务语义匹配的 HTTP 错误响应
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Response<Void>> business(BizException ex) {
        // 根据业务语义区分认证、权限、资源缺失和重复操作，供前端选择恢复方式。
        int status = switch (ex.getErrorCode()) {
            case "AUTH_NOT_LOGIN", "AUTH_INVALID_CREDENTIALS" -> 401;
            case "AUTH_FORBIDDEN", "PASSWORD_CHANGE_REQUIRED" -> 403;
            case "USER_ALREADY_EXISTS", "PROFILE_ALREADY_EXISTS", "CONVERSATION_BUSY", "CONVERSATION_STATE_INVALID", "RESOURCE_CONFLICT" -> 409;
            case "USER_NOT_FOUND", "ROLE_NOT_FOUND", "DEPARTMENT_NOT_FOUND", "RESOURCE_NOT_FOUND",
                 "CHAT_CONVERSATION_NOT_FOUND", "CHAT_MESSAGE_NOT_FOUND", "DOCUMENT_NOT_FOUND",
                 "DOCUMENT_ACL_NOT_FOUND", "ACL_PRINCIPAL_NOT_FOUND" -> 404;
            case "ACL_RULE_EXISTS" -> 409;
            case "CHAT_CONVERSATION_ID_EXISTS", "CHAT_MESSAGE_ID_EXISTS", "CHAT_VERSION_CONFLICT",
                 "CHAT_CONVERSATION_ARCHIVED" -> 409;
            case "CHAT_STREAM_FAILED" -> 502;
            case "AUTH_REDIS_UNAVAILABLE" -> 503;
            case "AGENT_FAILED" -> 502;
            default -> 400;
        };
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(Response.fail(ex));
    }

    /**
     * 将未登录异常转换为 JSON 响应，禁止继续建立受保护的 SSE 流。
     *
     * @return 不包含令牌信息的 401 响应
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<Response<Void>> unauthenticated() {
        return ResponseEntity.status(401).contentType(MediaType.APPLICATION_JSON)
                .body(Response.fail(AuthErrorCode.AUTH_NOT_LOGIN));
    }

    /**
     * 将角色或权限不足统一转换为 JSON 响应，不暴露内部角色与部门作用域。
     *
     * @return 不包含权限配置细节的 403 响应
     */
    @ExceptionHandler({NotRoleException.class, NotPermissionException.class})
    public ResponseEntity<Response<Void>> forbidden() {
        return ResponseEntity.status(403).contentType(MediaType.APPLICATION_JSON)
                .body(Response.fail(AuthErrorCode.AUTH_FORBIDDEN));
    }

    /**
     * 将参数或请求格式错误转换为 JSON 响应，避免仅接受 SSE 的请求发生二次协商异常。
     *
     * @param ex 参数校验或请求解析异常，不回显请求内容
     * @return 统一的 400 参数错误响应
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class, HttpMessageNotReadableException.class,
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<Response<Void>> invalid(Exception ex) {
        return ResponseEntity.status(400).contentType(MediaType.APPLICATION_JSON)
                .body(Response.fail(AuthErrorCode.INVALID_PARAMETER));
    }

    /**
     * 将令牌存储不可用统一映射为安全服务错误。
     *
     * @param ex 会话存储异常，Redis 不可用时受保护请求必须失败关闭
     * @return 不含底层连接信息的 JSON 服务错误响应
     */
    @ExceptionHandler({SaTokenException.class, RedisConnectionFailureException.class})
    public ResponseEntity<Response<Void>> sessionStoreUnavailable(Exception ex) {
        return ResponseEntity.status(503).contentType(MediaType.APPLICATION_JSON)
                .body(Response.fail(AuthErrorCode.AUTH_REDIS_UNAVAILABLE));
    }

    /**
     * 记录未处理异常及其原因链，客户端仅接收统一错误信息。
     *
     * @param ex 未处理异常，不额外记录请求参数或文件内容
     * @return 不包含内部异常细节的服务器错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Void>> unexpected(Exception ex) {
        log.error("未处理的服务异常", ex);
        return ResponseEntity.status(500).contentType(MediaType.APPLICATION_JSON)
                .body(Response.fail("INTERNAL_ERROR", "Internal server error"));
    }
}
