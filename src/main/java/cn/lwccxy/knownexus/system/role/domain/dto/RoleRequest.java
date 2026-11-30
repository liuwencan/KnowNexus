package cn.lwccxy.knownexus.system.role.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员创建或更新角色请求。 */
@Data
public class RoleRequest {
    @NotBlank @Pattern(regexp = "[a-z][a-z0-9_-]{1,63}")
    private String code;
    @NotBlank @Size(max = 64)
    private String name;
    @Size(max = 255)
    private String description;
}
