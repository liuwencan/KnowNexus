package cn.lwccxy.knownexus.system.role.service;

import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.auth.service.AuthAuthorizationService;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.role.domain.dto.RoleAssignmentRequest;
import cn.lwccxy.knownexus.system.role.domain.dto.RoleRequest;
import cn.lwccxy.knownexus.system.role.domain.entity.RoleDepartmentEntity;
import cn.lwccxy.knownexus.system.role.domain.entity.RoleEntity;
import cn.lwccxy.knownexus.system.role.domain.vo.RoleVO;
import cn.lwccxy.knownexus.system.role.mapper.RoleDepartmentMapper;
import cn.lwccxy.knownexus.system.role.mapper.RoleMapper;
import cn.lwccxy.knownexus.system.user.domain.entity.UserRoleEntity;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import cn.lwccxy.knownexus.system.user.service.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 负责 roles、role_departments 表对应的角色和角色范围 CRUD。 */
@Service
public class RoleService {
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleDepartmentMapper roleDepartmentMapper;
    private final UserService userService;
    private final AuthAuthorizationService authorizationService;

    /**
     * 构造角色服务。
     *
     * @param roleMapper 角色 Mapper
     * @param userRoleMapper 用户角色 Mapper
     * @param roleDepartmentMapper 角色部门 Mapper
     * @param userService 用户模块服务
     * @param authorizationService 管理员校验服务
     */
    public RoleService(RoleMapper roleMapper, UserRoleMapper userRoleMapper, RoleDepartmentMapper roleDepartmentMapper,
                       UserService userService, AuthAuthorizationService authorizationService) {
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleDepartmentMapper = roleDepartmentMapper;
        this.userService = userService;
        this.authorizationService = authorizationService;
    }

    /**
     * 创建角色。
     *
     * @param request 角色资料
     * @return 角色视图
     */
    @Transactional
    public RoleVO create(RoleRequest request) {
        authorizationService.requireAdmin();
        RoleEntity role = new RoleEntity();
        role.setCode(request.getCode());
        role.setName(request.getName());
        role.setDescription(request.getDescription());
        try {
            roleMapper.insert(role);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(AuthErrorCode.RESOURCE_CONFLICT);
        }
        return toVO(role);
    }

    /**
     * 更新角色。
     *
     * @param roleId 角色主键
     * @param request 角色资料
     * @return 角色视图
     */
    @Transactional
    public RoleVO update(Long roleId, RoleRequest request) {
        authorizationService.requireAdmin();
        RoleEntity role = required(roleId);
        if (isReserved(role.getCode()) && !role.getCode().equals(request.getCode())) {
            throw new BizException(AuthErrorCode.AUTH_FORBIDDEN);
        }
        role.setCode(request.getCode());
        role.setName(request.getName());
        role.setDescription(request.getDescription());
        try {
            roleMapper.updateById(role);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(AuthErrorCode.RESOURCE_CONFLICT);
        }
        return toVO(role);
    }

    /**
     * 删除未被用户或部门引用的角色。
     *
     * @param roleId 角色主键
     */
    @Transactional
    public void delete(Long roleId) {
        authorizationService.requireAdmin();
        RoleEntity role = required(roleId);
        if (isReserved(role.getCode()) || userRoleMapper.existsByRoleId(roleId)
                || roleDepartmentMapper.existsByRoleId(roleId)) {
            throw new BizException(AuthErrorCode.RESOURCE_CONFLICT);
        }
        roleMapper.deleteById(roleId);
    }

    /**
     * 分页查询角色。
     *
     * @param query 分页参数
     * @return 角色分页结果
     */
    public PageResponse<RoleVO> page(PageQuery query) {
        authorizationService.requireAdmin();
        List<RoleVO> rows = roleMapper.selectPageRows(query.getPageSize(),
                        PageResponse.getOffset(query.getPageNo(), query.getPageSize()))
                .stream().map(this::toVO).toList();
        return PageResponse.success(rows, query.getPageNo(), roleMapper.countRoles(), query.getPageSize());
    }

    /**
     * 按主键查询角色。
     *
     * @param roleId 角色主键
     * @return 角色公开视图
     */
    public RoleVO get(Long roleId) {
        authorizationService.requireAdmin();
        return toVO(required(roleId));
    }

    /**
     * 绑定用户角色及可选部门作用域。
     *
     * @param userId 用户主键
     * @param request 绑定请求
     */
    @Transactional
    public void assignUserRole(Long userId, RoleAssignmentRequest request) {
        authorizationService.requireAdmin();
        userService.required(userId);
        required(request.getRoleId());
        if (request.getDepartmentId() != null) {
            authorizationService.requiredDepartment(request.getDepartmentId());
        }
        UserRoleEntity binding = new UserRoleEntity();
        binding.setUserId(userId);
        binding.setRoleId(request.getRoleId());
        binding.setDepartmentId(request.getDepartmentId());
        try {
            userRoleMapper.insert(binding);
        } catch (DataIntegrityViolationException ignored) {
            // 唯一索引将重复授权折叠为幂等成功。
        }
    }

    /**
     * 移除用户角色绑定。
     *
     * @param userId 用户主键
     * @param roleId 角色主键
     * @param departmentId 部门作用域，空值表示全局
     */
    @Transactional
    public void removeUserRole(Long userId, Long roleId, Long departmentId) {
        authorizationService.requireAdmin();
        userService.required(userId);
        RoleEntity role = required(roleId);
        if (isReserved(role.getCode())) {
            throw new BizException(AuthErrorCode.AUTH_FORBIDDEN);
        }
        userRoleMapper.deleteBinding(userId, roleId, departmentId);
    }

    /**
     * 为角色绑定部门范围。
     *
     * @param roleId 角色主键
     * @param departmentId 部门主键
     */
    @Transactional
    public void assignDepartment(Long roleId, Long departmentId) {
        authorizationService.requireAdmin();
        required(roleId);
        authorizationService.requiredDepartment(departmentId);
        RoleDepartmentEntity binding = new RoleDepartmentEntity();
        binding.setRoleId(roleId);
        binding.setDepartmentId(departmentId);
        try {
            roleDepartmentMapper.insert(binding);
        } catch (DataIntegrityViolationException ignored) {
            // 联合主键使重复配置保持幂等。
        }
    }

    /**
     * 移除角色部门范围。
     *
     * @param roleId 角色主键
     * @param departmentId 部门主键
     */
    @Transactional
    public void removeDepartment(Long roleId, Long departmentId) {
        authorizationService.requireAdmin();
        required(roleId);
        authorizationService.requiredDepartment(departmentId);
        roleDepartmentMapper.deleteBinding(roleId, departmentId);
    }

    /**
     * 按主键获取角色。
     *
     * @param roleId 角色主键
     * @return 角色实体
     */
    public RoleEntity required(Long roleId) {
        RoleEntity role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(AuthErrorCode.ROLE_NOT_FOUND);
        }
        return role;
    }

    /**
     * 将角色转换为接口视图。
     *
     * @param role 角色实体
     * @return 角色视图
     */
    public RoleVO toVO(RoleEntity role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setCode(role.getCode());
        vo.setName(role.getName());
        vo.setDescription(role.getDescription());
        return vo;
    }

    /**
     * 判断是否为不可删除或改编码的系统角色。
     *
     * @param code 角色编码
     * @return 保留角色返回真
     */
    private boolean isReserved(String code) {
        return "admin".equals(code) || "employee".equals(code);
    }
}
