package cn.lwccxy.knownexus.system.role.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 映射角色可作用部门关联表。 */
@Data
@TableName("role_departments")
public class RoleDepartmentEntity {
    private Long roleId;
    private Long departmentId;
    private LocalDateTime createdAt;
}
