package cn.lwccxy.knownexus.system.user.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 映射用户角色及部门作用域关联表。 */
@Data
@TableName("user_roles")
public class UserRoleEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long roleId;
    private Long departmentId;
    @TableField(exist = false)
    private Long departmentScopeKey;
    private LocalDateTime createdAt;
}
