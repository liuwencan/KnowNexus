package cn.lwccxy.knownexus.system.department.mapper;

import cn.lwccxy.knownexus.system.department.domain.entity.DepartmentEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供 departments 表的基础持久化操作。 */
@Mapper
public interface DepartmentMapper extends BaseMapper<DepartmentEntity> {

    /**
     * 查询给定路径下的全部后代部门。
     *
     * @param path 部门路径，形如 {@code /1/3/}
     * @return 后代部门记录
     */
    @Select("SELECT id, parent_id, name, path, sort_order, status, created_at, updated_at, deleted_at " +
            "FROM departments WHERE path LIKE CONCAT(#{path}, '%') AND deleted_at IS NULL ORDER BY path")
    List<DepartmentEntity> selectDescendants(@Param("path") String path);

    /**
     * 检查部门是否仍有子部门。
     *
     * @param departmentId 部门主键
     * @return 存在子部门时返回真
     */
    @Select("SELECT COUNT(1) > 0 FROM departments WHERE parent_id = #{departmentId} AND deleted_at IS NULL")
    boolean hasChildren(@Param("departmentId") Long departmentId);

    /**
     * 查询指定页的未删除部门。
     *
     * @param limit 每页条数
     * @param offset 起始偏移
     * @return 部门记录
     */
    @Select("SELECT id, parent_id, name, path, sort_order, status, created_at, updated_at, deleted_at " +
            "FROM departments WHERE deleted_at IS NULL ORDER BY path, sort_order LIMIT #{limit} OFFSET #{offset}")
    List<DepartmentEntity> selectPageRows(@Param("limit") long limit, @Param("offset") long offset);

    /**
     * 统计未删除部门数。
     *
     * @return 部门总数
     */
    @Select("SELECT COUNT(1) FROM departments WHERE deleted_at IS NULL")
    long countActiveDepartments();
}
