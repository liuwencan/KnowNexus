package cn.lwccxy.knownexus.system.auth.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 自助注册账号的边界请求。 */
@Data
public class RegisterRequest {
    @NotBlank @Size(max = 64)
    private String employeeNo;
    @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,64}")
    private String username;
    @NotBlank @Size(max = 128)
    private String realName;
    @NotBlank @Size(min = 10, max = 72)
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$")
    private String password;
}
