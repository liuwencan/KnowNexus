package cn.lwccxy.knownexus.business.document.mapper;

import cn.lwccxy.knownexus.business.document.entity.DocumentAcl;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 提供文档访问授权规则的持久化操作。 */
@Mapper
public interface DocumentAclMapper extends BaseMapper<DocumentAcl> {

    /**
     * 根据用户当前有效的用户、部门和角色主体计算可检索文档。
     * 部门的 SELF_AND_CHILDREN 使用部门 path 前缀匹配；系统管理员可访问全部未删除文档。
     *
     * @param userId 当前登录用户主键
     * @return 去重后的可检索文档主键
     */
    @Select("SELECT DISTINCT d.doc_id " +
            "FROM document d " +
            "JOIN users u ON u.id = #{userId} AND u.status = 1 AND u.deleted_at IS NULL " +
            "LEFT JOIN document_acl acl ON acl.doc_id = d.doc_id " +
            "WHERE d.deleted = 0 AND (" +
            "EXISTS (SELECT 1 FROM user_roles admin_ur JOIN roles admin_r ON admin_r.id = admin_ur.role_id " +
            "              WHERE admin_ur.user_id = u.id AND admin_r.code = 'admin') " +
            "   OR (acl.principal_type = 'USER' AND acl.principal_id = CAST(u.id AS CHAR)) " +
            "   OR (acl.principal_type = 'DEPT' AND u.department_id IS NOT NULL AND EXISTS (" +
            "       SELECT 1 FROM departments granted_dept JOIN departments user_dept " +
            "         ON user_dept.id = u.department_id AND user_dept.deleted_at IS NULL " +
            "       WHERE granted_dept.id = CAST(acl.principal_id AS UNSIGNED) " +
            "         AND granted_dept.deleted_at IS NULL " +
            "         AND (acl.department_scope = 'SELF_ONLY' AND granted_dept.id = user_dept.id " +
            "              OR acl.department_scope = 'SELF_AND_CHILDREN' " +
            "                 AND user_dept.path LIKE CONCAT(granted_dept.path, '%')))) " +
            "   OR (acl.principal_type = 'ROLE' AND EXISTS (" +
            "       SELECT 1 FROM user_roles ur " +
            "       WHERE ur.user_id = u.id AND ur.role_id = CAST(acl.principal_id AS UNSIGNED) " +
            "         AND (ur.department_id IS NULL OR ur.department_id = u.department_id " +
            "              OR EXISTS (SELECT 1 FROM departments role_scope JOIN departments user_dept2 " +
            "                ON user_dept2.id = u.department_id AND user_dept2.deleted_at IS NULL " +
            "                WHERE role_scope.id = ur.department_id AND role_scope.deleted_at IS NULL " +
            "                  AND user_dept2.path LIKE CONCAT(role_scope.path, '%'))))))")
    List<Long> selectAccessibleDocumentIds(@Param("userId") Long userId);

    /**
     * 删除文档关联的所有授权规则，供文档物理删除事务调用。
     *
     * @param docId 文档主键
     * @return 删除的规则数量
     */
    @Delete("DELETE FROM document_acl WHERE doc_id = #{docId}")
    int deleteByDocId(@Param("docId") Long docId);

    /**
     * 批量删除文档关联的授权规则。
     *
     * @param docIds 文档主键列表
     * @return 删除的规则数量
     */
    @Delete("<script>DELETE FROM document_acl WHERE doc_id IN " +
            "<foreach item='docId' collection='docIds' open='(' separator=',' close=')'>#{docId}</foreach></script>")
    int deleteByDocIds(@Param("docIds") java.util.Collection<Long> docIds);
}
