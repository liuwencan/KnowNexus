package cn.lwccxy.knownexus.business.document.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.business.document.constant.DepartmentScope;
import cn.lwccxy.knownexus.business.document.constant.DocumentPrincipalType;
import cn.lwccxy.knownexus.business.document.domain.dto.DocumentAclRequest;
import cn.lwccxy.knownexus.business.document.domain.vo.DocumentAclVO;
import cn.lwccxy.knownexus.business.document.entity.Document;
import cn.lwccxy.knownexus.business.document.entity.DocumentAcl;
import cn.lwccxy.knownexus.business.document.exception.DocumentAclErrorCode;
import cn.lwccxy.knownexus.business.document.mapper.DocumentAclMapper;
import cn.lwccxy.knownexus.business.document.mapper.DocumentMapper;
import cn.lwccxy.knownexus.business.document.service.DocumentAclService;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.auth.service.AuthAuthorizationService;
import cn.lwccxy.knownexus.system.department.mapper.DepartmentMapper;
import cn.lwccxy.knownexus.system.role.mapper.RoleMapper;
import cn.lwccxy.knownexus.system.user.domain.entity.UserEntity;
import cn.lwccxy.knownexus.system.user.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

/** 实现文档授权规则的校验、读写和接口视图转换。 */
@Service
public class DocumentAclServiceImpl implements DocumentAclService {
    private final DocumentAclMapper aclMapper;
    private final DocumentMapper documentMapper;
    private final UserMapper userMapper;
    private final DepartmentMapper departmentMapper;
    private final RoleMapper roleMapper;
    private final AuthAuthorizationService authorizationService;

    /**
     * 构造文档授权服务。
     *
     * @param aclMapper 文档授权规则 Mapper
     * @param documentMapper 文档 Mapper
     * @param userMapper 用户 Mapper
     * @param departmentMapper 部门 Mapper
     * @param roleMapper 角色 Mapper
     * @param authorizationService 管理员权限校验服务
     */
    public DocumentAclServiceImpl(DocumentAclMapper aclMapper, DocumentMapper documentMapper,
                                  UserMapper userMapper, DepartmentMapper departmentMapper,
                                  RoleMapper roleMapper, AuthAuthorizationService authorizationService) {
        this.aclMapper = aclMapper;
        this.documentMapper = documentMapper;
        this.userMapper = userMapper;
        this.departmentMapper = departmentMapper;
        this.roleMapper = roleMapper;
        this.authorizationService = authorizationService;
    }

    /**
     * 查询文档授权规则；仅系统管理员可以管理规则清单。
     *
     * @param docId 文档主键
     * @return 按规则主键升序排列的授权规则
     */
    @Override
    public List<DocumentAclVO> list(Long docId) {
        requireAdminAndDocument(docId);
        return aclMapper.selectList(new LambdaQueryWrapper<DocumentAcl>()
                        .eq(DocumentAcl::getDocId, docId)
                        .orderByAsc(DocumentAcl::getId))
                .stream().map(this::toVO).toList();
    }

    /**
     * 新增授权规则；数据库唯一键负责并发下阻止主体重复授权。
     *
     * @param docId 文档主键
     * @param request 授权主体和部门范围
     * @return 新建的授权规则
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentAclVO create(Long docId, DocumentAclRequest request) {
        requireAdminAndDocument(docId);
        validateRequest(request);
        DocumentAcl acl = new DocumentAcl();
        applyRequest(acl, docId, request);
        acl.setCreatedBy(StpUtil.getLoginIdAsString());
        acl.setCreatedAt(LocalDateTime.now());
        try {
            aclMapper.insert(acl);
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(DocumentAclErrorCode.ACL_RULE_EXISTS);
        }
        return toVO(acl);
    }

    /**
     * 更新授权规则并保持文档归属不变。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     * @param request 新的授权主体和部门范围
     * @return 更新后的授权规则
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentAclVO update(Long docId, Long aclId, DocumentAclRequest request) {
        requireAdminAndDocument(docId);
        validateRequest(request);
        DocumentAcl acl = requiredRule(docId, aclId);
        applyRequest(acl, docId, request);
        try {
            aclMapper.updateById(acl);
        } catch (DataIntegrityViolationException exception) {
            throw new BizException(DocumentAclErrorCode.ACL_RULE_EXISTS);
        }
        return toVO(acl);
    }

    /**
     * 删除授权规则，使该规则不再授予检索访问。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long docId, Long aclId) {
        requireAdminAndDocument(docId);
        DocumentAcl acl = requiredRule(docId, aclId);
        aclMapper.deleteById(acl.getId());
    }

    /**
     * 检查当前管理员身份并读取未删除文档。
     *
     * @param docId 文档主键
     * @throws BizException 文档不存在或当前账号不是系统管理员时抛出
     */
    private void requireAdminAndDocument(Long docId) {
        authorizationService.requireAdmin();
        Document document = documentMapper.selectById(docId);
        if (document == null || Integer.valueOf(1).equals(document.getDeleted())) {
            throw new BizException(DocumentAclErrorCode.DOCUMENT_NOT_FOUND);
        }
    }

    /**
     * 按文档归属读取授权规则，避免跨文档修改或删除规则。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     * @return 属于该文档的授权规则
     */
    private DocumentAcl requiredRule(Long docId, Long aclId) {
        DocumentAcl acl = aclMapper.selectById(aclId);
        if (acl == null || !docId.equals(acl.getDocId())) {
            throw new BizException(DocumentAclErrorCode.DOCUMENT_ACL_NOT_FOUND);
        }
        return acl;
    }

    /**
     * 校验主体存在且部门继承范围只用于部门授权。
     *
     * @param request 待校验的授权规则
     * @throws BizException 主体不存在或字段组合无效时抛出
     */
    private void validateRequest(DocumentAclRequest request) {
        if (request == null || request.getPrincipalType() == null || request.getDepartmentScope() == null
                || request.getPrincipalId() == null || request.getPrincipalId().isBlank()
                || (request.getPrincipalType() != DocumentPrincipalType.DEPT
                && request.getDepartmentScope() != DepartmentScope.SELF_ONLY)) {
            throw new BizException(AuthErrorCode.INVALID_PARAMETER);
        }
        long principalId;
        try {
            principalId = Long.parseLong(request.getPrincipalId());
        } catch (NumberFormatException exception) {
            throw new BizException(AuthErrorCode.INVALID_PARAMETER);
        }
        boolean exists = switch (request.getPrincipalType()) {
            case USER -> isActiveUser(principalId);
            case DEPT -> {
                var department = departmentMapper.selectById(principalId);
                yield department != null && department.getDeletedAt() == null;
            }
            case ROLE -> roleMapper.selectById(principalId) != null;
        };
        if (!exists) {
            throw new BizException(DocumentAclErrorCode.ACL_PRINCIPAL_NOT_FOUND);
        }
    }

    /**
     * 检查用户主体是否仍为启用且未软删除状态。
     *
     * @param userId 用户主键
     * @return 用户可作为授权主体时返回真
     */
    private boolean isActiveUser(Long userId) {
        UserEntity user = userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getId, userId)
                .eq(UserEntity::getStatus, 1)
                .isNull(UserEntity::getDeletedAt)
                .last("LIMIT 1"));
        return user != null;
    }

    /**
     * 将请求字段写入实体，并记录实际执行授权变更的管理员。
     *
     * @param acl 待写入的实体
     * @param docId 文档主键
     * @param request 授权请求
     */
    private void applyRequest(DocumentAcl acl, Long docId, DocumentAclRequest request) {
        acl.setDocId(docId);
        acl.setPrincipalType(request.getPrincipalType());
        acl.setPrincipalId(Long.toString(Long.parseLong(request.getPrincipalId())));
        acl.setDepartmentScope(request.getDepartmentScope());
        if (acl.getCreatedBy() == null) {
            acl.setCreatedBy(StpUtil.getLoginIdAsString());
        }
    }

    /**
     * 将持久化实体转换为接口视图。
     *
     * @param acl 文档授权规则
     * @return 不暴露持久化实体的规则视图
     */
    private DocumentAclVO toVO(DocumentAcl acl) {
        DocumentAclVO vo = new DocumentAclVO();
        vo.setId(acl.getId());
        vo.setDocId(acl.getDocId());
        vo.setPrincipalType(acl.getPrincipalType());
        vo.setPrincipalId(acl.getPrincipalId());
        vo.setDepartmentScope(acl.getDepartmentScope());
        vo.setCreatedBy(acl.getCreatedBy());
        vo.setCreatedAt(acl.getCreatedAt());
        return vo;
    }
}
