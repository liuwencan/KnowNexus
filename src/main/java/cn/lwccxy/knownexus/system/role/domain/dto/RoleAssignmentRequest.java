package cn.lwccxy.knownexus.system.role.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 用户角色绑定及可选部门作用域请求。 */
@Data
public class RoleAssignmentRequest {
    @NotNull
    private Long roleId;
    private Long departmentId;
}
