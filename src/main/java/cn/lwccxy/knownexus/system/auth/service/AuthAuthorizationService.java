package cn.lwccxy.knownexus.system.auth.service;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.department.domain.entity.DepartmentEntity;
import cn.lwccxy.knownexus.system.department.mapper.DepartmentMapper;
import cn.lwccxy.knownexus.system.role.mapper.RoleDepartmentMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/** 提供跨模块共用的管理员校验和角色部门范围判断。 */
@Service
public class AuthAuthorizationService {
    private static final String ADMIN_ROLE_CODE = "admin";

    private final UserRoleMapper userRoleMapper;
    private final RoleDepartmentMapper roleDepartmentMapper;
    private final DepartmentMapper departmentMapper;

    /**
     * 构造授权服务。
     *
     * @param userRoleMapper 用户角色关联 Mapper
     * @param roleDepartmentMapper 角色部门范围 Mapper
     * @param departmentMapper 部门 Mapper
     */
    public AuthAuthorizationService(UserRoleMapper userRoleMapper, RoleDepartmentMapper roleDepartmentMapper,
                                    DepartmentMapper departmentMapper) {
        this.userRoleMapper = userRoleMapper;
        this.roleDepartmentMapper = roleDepartmentMapper;
        this.departmentMapper = departmentMapper;
    }

    /**
     * 校验当前会话拥有系统管理员角色。
     *
     * @throws BizException 未登录或不具备管理员角色时抛出
     */
    public void requireAdmin() {
        StpUtil.checkLogin();
        Long userId = StpUtil.getLoginIdAsLong();
        boolean admin = userRoleMapper.selectRoleScopes(userId).stream()
                .anyMatch(scope -> ADMIN_ROLE_CODE.equals(scope.getRoleCode()));
        if (!admin) {
            throw new BizException(AuthErrorCode.AUTH_FORBIDDEN);
        }
    }

    /**
     * 判断角色是否覆盖目标部门；系统管理员绕过所有角色和部门范围限制。
     *
     * @param userId 用户主键
     * @param roleCode 角色编码
     * @param resourceDepartmentId 资源部门主键
     * @return 满足角色和部门范围时返回真
     */
    public boolean hasRoleInDepartment(Long userId, String roleCode, Long resourceDepartmentId) {
        List<UserRoleMapper.RoleScopeRecord> assignments = userRoleMapper.selectRoleScopes(userId);
        if (assignments.stream().anyMatch(scope -> ADMIN_ROLE_CODE.equals(scope.getRoleCode()))) {
            return true;
        }
        DepartmentEntity resource = requiredDepartment(resourceDepartmentId);
        for (UserRoleMapper.RoleScopeRecord assignment : assignments) {
            if (!roleCode.equals(assignment.getRoleCode()) || !contains(assignment.getDepartmentId(), resource)) {
                continue;
            }
            List<Long> configuredDepartments = roleDepartmentMapper.selectDepartmentIdsByRoleId(assignment.getRoleId());
            if (configuredDepartments.isEmpty()) {
                return true;
            }
            for (Long configuredId : configuredDepartments) {
                DepartmentEntity configured = departmentMapper.selectById(configuredId);
                if (configured != null && configured.getDeletedAt() == null && contains(configuredId, resource)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 获取未删除部门。
     *
     * @param departmentId 部门主键
     * @return 部门实体
     */
    public DepartmentEntity requiredDepartment(Long departmentId) {
        DepartmentEntity department = departmentMapper.selectById(departmentId);
        if (department == null || department.getDeletedAt() != null) {
            throw new BizException(AuthErrorCode.DEPARTMENT_NOT_FOUND);
        }
        return department;
    }

    /**
     * 判断部门作用域是否包含资源部门。
     *
     * @param scopeId 作用域部门，空值表示全局
     * @param resource 资源部门
     * @return 包含时返回真
     */
    private boolean contains(Long scopeId, DepartmentEntity resource) {
        if (scopeId == null) {
            return true;
        }
        DepartmentEntity scope = departmentMapper.selectById(scopeId);
        return scope != null && scope.getDeletedAt() == null && resource.getPath().startsWith(scope.getPath());
    }
}
