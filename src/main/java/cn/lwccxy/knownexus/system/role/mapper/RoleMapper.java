package cn.lwccxy.knownexus.system.role.mapper;

import cn.lwccxy.knownexus.system.role.domain.entity.RoleEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供 roles 表的基础持久化操作。 */
@Mapper
public interface RoleMapper extends BaseMapper<RoleEntity> {

    /**
     * 按唯一角色编码查询角色。
     *
     * @param code 角色编码
     * @return 角色记录，不存在时返回 {@code null}
     */
    @Select("SELECT id, code, name, description, created_at, updated_at FROM roles WHERE code = #{code} LIMIT 1")
    RoleEntity selectByCode(@Param("code") String code);

    /**
     * 查询指定页角色。
     *
     * @param limit 每页条数
     * @param offset 起始偏移
     * @return 角色记录
     */
    @Select("SELECT id, code, name, description, created_at, updated_at FROM roles ORDER BY id LIMIT #{limit} OFFSET #{offset}")
    List<RoleEntity> selectPageRows(@Param("limit") long limit, @Param("offset") long offset);

    /**
     * 统计角色总数。
     *
     * @return 角色总数
     */
    @Select("SELECT COUNT(1) FROM roles")
    long countRoles();
}
