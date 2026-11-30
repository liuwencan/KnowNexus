package cn.lwccxy.knownexus.system.department.service;

import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.auth.service.AuthAuthorizationService;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.department.domain.dto.DepartmentRequest;
import cn.lwccxy.knownexus.system.department.domain.entity.DepartmentEntity;
import cn.lwccxy.knownexus.system.department.domain.vo.DepartmentVO;
import cn.lwccxy.knownexus.system.department.mapper.DepartmentMapper;
import cn.lwccxy.knownexus.system.role.mapper.RoleDepartmentMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 负责 departments 表对应的部门树基础 CRUD 和路径维护。 */
@Service
public class DepartmentService {
    private final DepartmentMapper departmentMapper;
    private final RoleDepartmentMapper roleDepartmentMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserMapper userMapper;
    private final AuthAuthorizationService authorizationService;

    /**
     * 构造部门服务。
     *
     * @param departmentMapper 部门 Mapper
     * @param roleDepartmentMapper 角色部门 Mapper
     * @param userRoleMapper 用户角色 Mapper
     * @param userMapper 用户 Mapper
     * @param authorizationService 管理员校验服务
     */
    public DepartmentService(DepartmentMapper departmentMapper, RoleDepartmentMapper roleDepartmentMapper,
                              UserRoleMapper userRoleMapper, UserMapper userMapper,
                              AuthAuthorizationService authorizationService) {
        this.departmentMapper = departmentMapper;
        this.roleDepartmentMapper = roleDepartmentMapper;
        this.userRoleMapper = userRoleMapper;
        this.userMapper = userMapper;
        this.authorizationService = authorizationService;
    }

    /**
     * 分页查询未删除部门。
     *
     * @param query 分页参数
     * @return 部门分页结果
     */
    public PageResponse<DepartmentVO> page(PageQuery query) {
        authorizationService.requireAdmin();
        List<DepartmentVO> rows = departmentMapper.selectPageRows(query.getPageSize(),
                        PageResponse.getOffset(query.getPageNo(), query.getPageSize()))
                .stream().map(this::toVO).toList();
        return PageResponse.success(rows, query.getPageNo(), departmentMapper.countActiveDepartments(), query.getPageSize());
    }

    /**
     * 按主键查询未删除部门。
     *
     * @param departmentId 部门主键
     * @return 部门公开视图
     */
    public DepartmentVO get(Long departmentId) {
        authorizationService.requireAdmin();
        return toVO(authorizationService.requiredDepartment(departmentId));
    }

    /**
     * 创建部门并生成父路径。
     *
     * @param request 部门资料
     * @return 部门视图
     */
    @Transactional
    public DepartmentVO create(DepartmentRequest request) {
        authorizationService.requireAdmin();
        DepartmentEntity parent = request.getParentId() == null ? null
                : authorizationService.requiredDepartment(request.getParentId());
        DepartmentEntity department = new DepartmentEntity();
        department.setParentId(request.getParentId());
        department.setName(request.getName());
        department.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        department.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        department.setPath(parent == null ? "/" : parent.getPath());
        departmentMapper.insert(department);
        department.setPath((parent == null ? "/" : parent.getPath()) + department.getId() + "/");
        departmentMapper.updateById(department);
        return toVO(department);
    }

    /**
     * 更新部门并在同一事务中同步后代路径。
     *
     * @param departmentId 部门主键
     * @param request 部门资料
     * @return 更新后的部门视图
     */
    @Transactional
    public DepartmentVO update(Long departmentId, DepartmentRequest request) {
        authorizationService.requireAdmin();
        DepartmentEntity department = authorizationService.requiredDepartment(departmentId);
        String oldPath = department.getPath();
        DepartmentEntity parent = request.getParentId() == null ? null
                : authorizationService.requiredDepartment(request.getParentId());
        if (departmentId.equals(request.getParentId()) || parent != null && parent.getPath().startsWith(oldPath)) {
            throw new BizException(AuthErrorCode.RESOURCE_CONFLICT);
        }
        String newPath = (parent == null ? "/" : parent.getPath()) + departmentId + "/";
        department.setParentId(request.getParentId());
        department.setName(request.getName());
        department.setPath(newPath);
        if (request.getSortOrder() != null) department.setSortOrder(request.getSortOrder());
        if (request.getStatus() != null) department.setStatus(request.getStatus());
        departmentMapper.updateById(department);
        for (DepartmentEntity child : departmentMapper.selectDescendants(oldPath)) {
            if (!child.getId().equals(departmentId)) {
                child.setPath(newPath + child.getPath().substring(oldPath.length()));
                departmentMapper.updateById(child);
            }
        }
        return toVO(department);
    }

    /**
     * 删除没有子部门或业务引用的部门。
     *
     * @param departmentId 部门主键
     */
    @Transactional
    public void delete(Long departmentId) {
        authorizationService.requireAdmin();
        authorizationService.requiredDepartment(departmentId);
        if (departmentMapper.hasChildren(departmentId) || roleDepartmentMapper.existsByDepartmentId(departmentId)
                || userRoleMapper.existsByDepartmentId(departmentId)
                || userMapper.existsActiveByDepartmentId(departmentId)) {
            throw new BizException(AuthErrorCode.RESOURCE_CONFLICT);
        }
        departmentMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<DepartmentEntity>()
                .eq(DepartmentEntity::getId, departmentId).set(DepartmentEntity::getDeletedAt, LocalDateTime.now())
                .set(DepartmentEntity::getStatus, 0));
    }

    /**
     * 将部门转换为接口视图。
     *
     * @param department 部门实体
     * @return 部门视图
     */
    public DepartmentVO toVO(DepartmentEntity department) {
        DepartmentVO vo = new DepartmentVO();
        vo.setId(department.getId());
        vo.setParentId(department.getParentId());
        vo.setName(department.getName());
        vo.setPath(department.getPath());
        vo.setSortOrder(department.getSortOrder());
        vo.setStatus(department.getStatus());
        return vo;
    }
}
