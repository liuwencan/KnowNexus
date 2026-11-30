package cn.lwccxy.knownexus.system.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 登录账号和密码请求；密码不会进入响应或日志。 */
@Data
public class LoginRequest {
    @NotBlank @Size(max = 64)
    private String username;
    @NotBlank @Size(max = 72)
    private String password;
}
