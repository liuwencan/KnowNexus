package cn.lwccxy.knownexus.business.document.service.impl;

import cn.lwccxy.knownexus.business.document.mapper.DocumentAclMapper;
import cn.lwccxy.knownexus.business.document.service.DocumentAuthorizationService;
import org.springframework.stereotype.Service;

import java.util.List;

/** 实现文档检索权限的实时数据库计算，不缓存授权结果。 */
@Service
public class DocumentAuthorizationServiceImpl implements DocumentAuthorizationService {
    private final DocumentAclMapper documentAclMapper;

    /**
     * 构造文档授权计算服务。
     *
     * @param documentAclMapper 文档 ACL Mapper
     */
    public DocumentAuthorizationServiceImpl(DocumentAclMapper documentAclMapper) {
        this.documentAclMapper = documentAclMapper;
    }

    /**
     * 查询当前用户可检索文档；数据库查询保证用户、部门和角色主体均为实时状态。
     *
     * @param userId 当前登录用户主键
     * @return 去重后的文档 ID 列表
     */
    @Override
    public List<Long> findAccessibleDocumentIds(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return documentAclMapper.selectAccessibleDocumentIds(userId);
    }
}
