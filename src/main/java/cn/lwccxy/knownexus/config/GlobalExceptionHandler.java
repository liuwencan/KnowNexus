package cn.lwccxy.knownexus.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import jakarta.validation.ConstraintViolationException;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import org.springframework.http.ResponseEntity;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    /** 将业务错误映射为统一响应及对应状态码，资料重复创建按资源冲突返回。 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Response<Void>> business(BizException ex) {
        // 根据业务语义区分认证、权限、资源缺失和重复操作，供前端选择恢复方式。
        int status = switch (ex.getErrorCode()) {
            case "AUTH_NOT_LOGIN", "AUTH_INVALID_CREDENTIALS" -> 401;
            case "AUTH_FORBIDDEN", "PASSWORD_CHANGE_REQUIRED" -> 403;
            case "USER_ALREADY_EXISTS", "PROFILE_ALREADY_EXISTS", "CONVERSATION_BUSY", "CONVERSATION_STATE_INVALID", "RESOURCE_CONFLICT" -> 409;
            case "USER_NOT_FOUND", "ROLE_NOT_FOUND", "DEPARTMENT_NOT_FOUND", "RESOURCE_NOT_FOUND",
                 "CHAT_CONVERSATION_NOT_FOUND", "CHAT_MESSAGE_NOT_FOUND" -> 404;
            case "CHAT_CONVERSATION_ID_EXISTS", "CHAT_MESSAGE_ID_EXISTS", "CHAT_VERSION_CONFLICT",
                 "CHAT_CONVERSATION_ARCHIVED" -> 409;
            case "CHAT_STREAM_FAILED" -> 502;
            case "AUTH_REDIS_UNAVAILABLE" -> 503;
            case "AGENT_FAILED" -> 502;
            default -> 400;
        };
        return ResponseEntity.status(status).body(Response.fail(ex));
    }
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<Response<Void>> unauthenticated() {
        return ResponseEntity.status(401).body(Response.fail(AuthErrorCode.AUTH_NOT_LOGIN));
    }

    @ExceptionHandler({NotRoleException.class, NotPermissionException.class})
    public ResponseEntity<Response<Void>> forbidden() {
        return ResponseEntity.status(403).body(Response.fail(AuthErrorCode.AUTH_FORBIDDEN));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class, HttpMessageNotReadableException.class,
        HandlerMethodValidationException.class, MethodArgumentTypeMismatchException.class,
        HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<Response<Void>> invalid(Exception ex) {
        return ResponseEntity.status(400).body(Response.fail(AuthErrorCode.INVALID_PARAMETER));
    }

    /**
     * 将令牌存储不可用统一映射为安全服务错误。
     *
     * @return 不含底层连接信息的服务错误响应
     */
    @ExceptionHandler({SaTokenException.class, RedisConnectionFailureException.class})
    public ResponseEntity<Response<Void>> sessionStoreUnavailable(Exception ex) {
        return ResponseEntity.status(503).body(Response.fail(AuthErrorCode.AUTH_REDIS_UNAVAILABLE));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response<Void>> unexpected(Exception ex) {
        return ResponseEntity.status(500).body(Response.fail("INTERNAL_ERROR", "Internal server error"));
    }
}
