package cn.lwccxy.knownexus.business.document.service;

import cn.lwccxy.knownexus.business.document.domain.dto.DocumentAclRequest;
import cn.lwccxy.knownexus.business.document.domain.vo.DocumentAclVO;

import java.util.List;

/** 管理文档面向用户、部门和角色的检索授权规则。 */
public interface DocumentAclService {

    /**
     * 查询文档的全部授权规则。
     *
     * @param docId 文档主键
     * @return 授权规则视图列表
     */
    List<DocumentAclVO> list(Long docId);

    /**
     * 新增一条文档授权规则。
     *
     * @param docId 文档主键
     * @param request 授权主体和部门范围
     * @return 新建的授权规则
     */
    DocumentAclVO create(Long docId, DocumentAclRequest request);

    /**
     * 更新指定文档授权规则。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     * @param request 新的授权主体和部门范围
     * @return 更新后的授权规则
     */
    DocumentAclVO update(Long docId, Long aclId, DocumentAclRequest request);

    /**
     * 删除指定文档授权规则。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     */
    void delete(Long docId, Long aclId);
}
