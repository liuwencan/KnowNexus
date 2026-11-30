package cn.lwccxy.knownexus.system.user.mapper;

import cn.lwccxy.knownexus.system.user.domain.entity.UserRoleEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供用户角色和部门作用域关联持久化操作。 */
@Mapper
public interface UserRoleMapper extends BaseMapper<UserRoleEntity> {

    /**
     * 加载用户角色编码和部门范围。
     *
     * @param userId 用户主键
     * @return 角色作用域记录
     */
    @Select("SELECT ur.user_id, ur.role_id, ur.department_id, r.code AS role_code " +
            "FROM user_roles ur JOIN roles r ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId}")
    List<RoleScopeRecord> selectRoleScopes(@Param("userId") Long userId);

    /**
     * 检查部门是否仍被用户角色作用域引用。
     *
     * @param departmentId 部门主键
     * @return 存在引用时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM user_roles WHERE department_id = #{departmentId}")
    boolean existsByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 检查角色是否仍被用户关联。
     *
     * @param roleId 角色主键
     * @return 存在引用时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM user_roles WHERE role_id = #{roleId}")
    boolean existsByRoleId(@Param("roleId") Long roleId);

    /**
     * 删除精确的用户角色作用域绑定，NULL 使用 MySQL 空值安全比较。
     *
     * @param userId 用户主键
     * @param roleId 角色主键
     * @param departmentId 作用域部门，空值表示全局
     * @return 删除记录数
     */
    @Delete("DELETE FROM user_roles WHERE user_id = #{userId} AND role_id = #{roleId} AND department_id <=> #{departmentId}")
    int deleteBinding(@Param("userId") Long userId, @Param("roleId") Long roleId,
                      @Param("departmentId") Long departmentId);

    /** 提供角色范围查询结果的轻量映射结构。 */
    class RoleScopeRecord {
        private Long userId;
        private Long roleId;
        private Long departmentId;
        private String roleCode;

        /**
         * 获取用户主键。
         *
         * @return 用户主键
         */
        public Long getUserId() { return userId; }

        /**
         * 获取角色主键。
         *
         * @return 角色主键
         */
        public Long getRoleId() { return roleId; }

        /**
         * 获取可空的部门作用域。
         *
         * @return 部门主键或 {@code null}（全局）
         */
        public Long getDepartmentId() { return departmentId; }

        /**
         * 获取角色编码。
         *
         * @return 角色编码
         */
        public String getRoleCode() { return roleCode; }

        /**
         * 设置用户主键。
         *
         * @param userId 用户主键
         */
        public void setUserId(Long userId) { this.userId = userId; }

        /**
         * 设置角色主键。
         *
         * @param roleId 角色主键
         */
        public void setRoleId(Long roleId) { this.roleId = roleId; }

        /**
         * 设置部门作用域。
         *
         * @param departmentId 部门主键
         */
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

        /**
         * 设置角色编码。
         *
         * @param roleCode 角色编码
         */
        public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    }
}
