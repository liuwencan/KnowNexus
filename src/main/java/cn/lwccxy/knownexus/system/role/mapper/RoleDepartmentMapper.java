package cn.lwccxy.knownexus.system.role.mapper;

import cn.lwccxy.knownexus.system.role.domain.entity.RoleDepartmentEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供角色可作用部门关联持久化操作。 */
@Mapper
public interface RoleDepartmentMapper extends BaseMapper<RoleDepartmentEntity> {

    /**
     * 检查部门是否仍被角色范围引用。
     *
     * @param departmentId 部门主键
     * @return 存在引用时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM role_departments WHERE department_id = #{departmentId}")
    boolean existsByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 检查角色是否仍配置有部门范围。
     *
     * @param roleId 角色主键
     * @return 存在引用时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM role_departments WHERE role_id = #{roleId}")
    boolean existsByRoleId(@Param("roleId") Long roleId);

    /**
     * 查询角色配置的全部部门范围。
     *
     * @param roleId 角色主键
     * @return 部门范围主键列表
     */
    @Select("SELECT department_id FROM role_departments WHERE role_id = #{roleId}")
    List<Long> selectDepartmentIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 删除指定角色和部门关联。
     *
     * @param roleId 角色主键
     * @param departmentId 部门主键
     * @return 删除记录数
     */
    @Delete("DELETE FROM role_departments WHERE role_id = #{roleId} AND department_id = #{departmentId}")
    int deleteBinding(@Param("roleId") Long roleId, @Param("departmentId") Long departmentId);
}
