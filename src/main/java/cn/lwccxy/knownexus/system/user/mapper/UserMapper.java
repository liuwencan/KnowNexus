package cn.lwccxy.knownexus.system.user.mapper;

import cn.lwccxy.knownexus.system.user.domain.entity.UserEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供 users 表的基础持久化操作。 */
@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {

    /**
     * 按登录名查询仍可认证的账号。
     *
     * @param username 登录名
     * @return 未软删除的用户，不存在时返回 {@code null}
     */
    @Select("SELECT id, employee_no, username, real_name, password, department_id, avatar_url, status, created_at, updated_at, deleted_at " +
            "FROM users WHERE username = #{username} AND deleted_at IS NULL LIMIT 1")
    UserEntity selectActiveByUsername(@Param("username") String username);

    /**
     * 检查员工号是否已经被任何用户记录占用。
     *
     * @param employeeNo 员工号
     * @return 存在时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM users WHERE employee_no = #{employeeNo}")
    boolean existsByEmployeeNo(@Param("employeeNo") String employeeNo);

    /**
     * 检查登录名是否已经被任何用户记录占用。
     *
     * @param username 登录名
     * @return 存在时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM users WHERE username = #{username}")
    boolean existsByUsername(@Param("username") String username);

    /**
     * 检查部门是否仍被用户主部门引用。
     *
     * @param departmentId 部门主键
     * @return 存在引用时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM users WHERE department_id = #{departmentId} AND deleted_at IS NULL")
    boolean existsActiveByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 查询指定页的未删除用户。
     *
     * @param limit 每页条数
     * @param offset 起始偏移
     * @return 用户记录
     */
    @Select("SELECT id, employee_no, username, real_name, password, department_id, avatar_url, status, created_at, updated_at, deleted_at " +
            "FROM users WHERE deleted_at IS NULL ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<UserEntity> selectPageRows(@Param("limit") long limit, @Param("offset") long offset);

    /**
     * 统计未删除用户数。
     *
     * @return 用户总数
     */
    @Select("SELECT COUNT(1) FROM users WHERE deleted_at IS NULL")
    long countActiveUsers();

    /**
     * 删除指定用户的角色绑定。
     *
     * @param userId 用户主键
     */
    @Delete("DELETE FROM user_roles WHERE user_id = #{userId}")
    void deleteRoleBindings(@Param("userId") Long userId);
}
