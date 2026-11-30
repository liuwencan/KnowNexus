package cn.lwccxy.knownexus.system.user.service;

import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.system.auth.domain.dto.RegisterRequest;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.auth.service.AuthAuthorizationService;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.role.domain.entity.RoleEntity;
import cn.lwccxy.knownexus.system.role.domain.vo.RoleVO;
import cn.lwccxy.knownexus.system.role.mapper.RoleMapper;
import cn.lwccxy.knownexus.system.user.domain.dto.UserCreateRequest;
import cn.lwccxy.knownexus.system.user.domain.dto.UserUpdateRequest;
import cn.lwccxy.knownexus.system.user.domain.entity.UserEntity;
import cn.lwccxy.knownexus.system.user.domain.entity.UserRoleEntity;
import cn.lwccxy.knownexus.system.user.domain.vo.UserVO;
import cn.lwccxy.knownexus.system.user.mapper.UserMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 负责 users 与 user_roles 表对应的用户资料和基础 CRUD。 */
@Service
public class UserService {
    public static final String EMPLOYEE_ROLE_CODE = "employee";

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuthorizationService authorizationService;

    /**
     * 构造用户服务。
     *
     * @param userMapper 用户 Mapper
     * @param roleMapper 角色 Mapper
     * @param userRoleMapper 用户角色 Mapper
     * @param passwordEncoder 密码编码器
     * @param authorizationService 管理员校验服务
     */
    public UserService(UserMapper userMapper, RoleMapper roleMapper, UserRoleMapper userRoleMapper,
                       PasswordEncoder passwordEncoder, AuthAuthorizationService authorizationService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.authorizationService = authorizationService;
    }

    /**
     * 创建自助注册用户并绑定全局员工角色。
     *
     * @param request 注册请求
     * @return 用户公开视图
     */
    @Transactional
    public UserVO register(RegisterRequest request) {
        return insertUser(request.getEmployeeNo(), request.getUsername(), request.getRealName(),
                request.getPassword(), null, null);
    }

    /**
     * 创建管理员维护的用户并绑定全局员工角色。
     *
     * @param request 用户创建请求
     * @return 用户公开视图
     */
    @Transactional
    public UserVO create(UserCreateRequest request) {
        authorizationService.requireAdmin();
        return insertUser(request.getEmployeeNo(), request.getUsername(), request.getRealName(),
                request.getPassword(), request.getDepartmentId(), request.getAvatarUrl());
    }

    /**
     * 更新用户资料和状态，禁用用户时撤销所有会话。
     *
     * @param userId 用户主键
     * @param request 更新请求
     * @return 更新后的用户视图
     */
    @Transactional
    public UserVO update(Long userId, UserUpdateRequest request) {
        authorizationService.requireAdmin();
        UserEntity user = required(userId);
        user.setRealName(request.getRealName());
        user.setAvatarUrl(request.getAvatarUrl());
        user.setDepartmentId(request.getDepartmentId());
        if (request.getStatus() != null) {
            user.setStatus(request.getStatus());
        }
        userMapper.updateById(user);
        if (user.getStatus() == null || user.getStatus() != 1) {
            StpUtil.logout(userId);
        }
        return toVO(user);
    }

    /**
     * 软删除用户并撤销已有会话。
     *
     * @param userId 用户主键
     */
    @Transactional
    public void delete(Long userId) {
        authorizationService.requireAdmin();
        UserEntity user = required(userId);
        user.setDeletedAt(LocalDateTime.now());
        user.setStatus(0);
        userMapper.updateById(user);
        StpUtil.logout(userId);
    }

    /**
     * 分页查询未删除用户。
     *
     * @param query 分页参数
     * @return 用户分页结果
     */
    public PageResponse<UserVO> page(PageQuery query) {
        authorizationService.requireAdmin();
        long offset = PageResponse.getOffset(query.getPageNo(), query.getPageSize());
        List<UserVO> rows = userMapper.selectPageRows(query.getPageSize(), offset).stream().map(this::toVO).toList();
        return PageResponse.success(rows, query.getPageNo(), userMapper.countActiveUsers(), query.getPageSize());
    }

    /**
     * 按主键查询用户公开资料。
     *
     * @param userId 用户主键
     * @return 用户公开视图，不包含密码和删除时间
     */
    public UserVO get(Long userId) {
        authorizationService.requireAdmin();
        return toVO(required(userId));
    }

    /**
     * 按主键获取用户。
     *
     * @param userId 用户主键
     * @return 用户实体
     */
    public UserEntity required(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null || user.getDeletedAt() != null) {
            throw new BizException(AuthErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    /**
     * 绑定用户角色，重复绑定由数据库唯一约束折叠为幂等成功。
     *
     * @param userId 用户主键
     * @param roleId 角色主键
     * @param departmentId 可空部门作用域
     */
    private void bindRole(Long userId, Long roleId, Long departmentId) {
        UserRoleEntity binding = new UserRoleEntity();
        binding.setUserId(userId);
        binding.setRoleId(roleId);
        binding.setDepartmentId(departmentId);
        try {
            userRoleMapper.insert(binding);
        } catch (DataIntegrityViolationException ignored) {
            // 唯一约束负责并发幂等，避免重复插入角色关联。
        }
    }

    /**
     * 将用户实体转换为不含密码和删除时间的视图。
     *
     * @param user 用户实体
     * @return 用户公开视图
     */
    public UserVO toVO(UserEntity user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setEmployeeNo(user.getEmployeeNo());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setDepartmentId(user.getDepartmentId());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        List<RoleVO> roles = new ArrayList<>();
        for (var scope : userRoleMapper.selectRoleScopes(user.getId())) {
            RoleEntity role = roleMapper.selectById(scope.getRoleId());
            if (role != null) {
                RoleVO roleVO = new RoleVO();
                roleVO.setId(role.getId());
                roleVO.setCode(role.getCode());
                roleVO.setName(role.getName());
                roleVO.setDescription(role.getDescription());
                roles.add(roleVO);
            }
        }
        vo.setRoles(roles);
        return vo;
    }

    /**
     * 写入用户并绑定员工角色。
     *
     * @param employeeNo 工号
     * @param username 登录名
     * @param realName 姓名
     * @param password 明文密码，仅用于立即生成哈希
     * @param departmentId 主部门
     * @param avatarUrl 头像地址
     * @return 新用户视图
     */
    private UserVO insertUser(String employeeNo, String username, String realName, String password,
                              Long departmentId, String avatarUrl) {
        if (userMapper.existsByEmployeeNo(employeeNo) || userMapper.existsByUsername(username)) {
            throw new BizException(AuthErrorCode.USER_ALREADY_EXISTS);
        }
        RoleEntity employeeRole = roleMapper.selectByCode(EMPLOYEE_ROLE_CODE);
        if (employeeRole == null) {
            throw new BizException(AuthErrorCode.ROLE_NOT_FOUND);
        }
        UserEntity user = new UserEntity();
        user.setEmployeeNo(employeeNo);
        user.setUsername(username);
        user.setRealName(realName);
        user.setPassword(passwordEncoder.encode(password));
        user.setDepartmentId(departmentId);
        user.setAvatarUrl(avatarUrl);
        user.setStatus(1);
        try {
            userMapper.insert(user);
            bindRole(user.getId(), employeeRole.getId(), null);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(AuthErrorCode.USER_ALREADY_EXISTS);
        }
        return toVO(user);
    }
}
