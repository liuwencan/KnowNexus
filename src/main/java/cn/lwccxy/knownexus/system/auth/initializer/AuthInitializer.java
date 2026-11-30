package cn.lwccxy.knownexus.system.auth.initializer;

import cn.lwccxy.knownexus.system.auth.config.AuthProperties;
import cn.lwccxy.knownexus.system.role.domain.entity.RoleEntity;
import cn.lwccxy.knownexus.system.user.domain.entity.UserEntity;
import cn.lwccxy.knownexus.system.user.domain.entity.UserRoleEntity;
import cn.lwccxy.knownexus.system.role.mapper.RoleMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserMapper;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import cn.lwccxy.knownexus.system.auth.service.AuthService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 幂等初始化普通员工角色和系统管理员账号。 */
@Component
public class AuthInitializer implements ApplicationRunner {
    private final AuthProperties properties;
    private final RoleMapper roleMapper;
    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 构造认证初始化器。
     *
     * @param properties 管理员配置
     * @param roleMapper 角色 Mapper
     * @param userMapper 用户 Mapper
     * @param userRoleMapper 用户角色 Mapper
     * @param passwordEncoder 密码编码器
     */
    public AuthInitializer(AuthProperties properties, RoleMapper roleMapper, UserMapper userMapper,
                           UserRoleMapper userRoleMapper, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.roleMapper = roleMapper;
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 应用启动后执行幂等角色和管理员初始化。
     *
     * @param args Spring Boot 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureRole(AuthService.EMPLOYEE_ROLE_CODE, "普通员工", "自助注册用户的默认角色");
        RoleEntity admin = ensureRole(AuthService.ADMIN_ROLE_CODE, "系统管理员", "系统超级管理员，拥有全部权限");
        if (!properties.getAdmin().isEnabled()) {
            return;
        }
        String username = properties.getAdmin().getUsername();
        String password = properties.getAdmin().getPassword();
        if (isBlank(username) || isBlank(password)) {
            throw new IllegalStateException("Admin bootstrap credentials must be configured outside local development");
        }
        ensureAdmin(username, password, properties.getAdmin().getEmployeeNo(), admin);
    }

    /**
     * 按唯一编码创建或复用角色。
     *
     * @param code 角色编码
     * @param name 角色名称
     * @param description 角色描述
     * @return 已存在或新建的角色
     */
    private RoleEntity ensureRole(String code, String name, String description) {
        RoleEntity role = roleMapper.selectByCode(code);
        if (role != null) {
            return role;
        }
        role = new RoleEntity();
        role.setCode(code);
        role.setName(name);
        role.setDescription(description);
        try {
            roleMapper.insert(role);
        } catch (DataIntegrityViolationException ignored) {
            role = roleMapper.selectByCode(code);
        }
        if (role == null) {
            throw new IllegalStateException("Role bootstrap failed: " + code);
        }
        return role;
    }

    /**
     * 创建管理员用户和全局管理员角色绑定，不重置既有密码。
     *
     * @param username 管理员账号
     * @param password 管理员明文初始化密码，仅在方法内用于哈希
     * @param employeeNo 管理员工号
     * @param adminRole 管理员角色
     */
    private void ensureAdmin(String username, String password, String employeeNo, RoleEntity adminRole) {
        UserEntity admin = userMapper.selectActiveByUsername(username);
        if (admin == null) {
            admin = new UserEntity();
            admin.setEmployeeNo(employeeNo);
            admin.setUsername(username);
            admin.setRealName("系统管理员");
            admin.setPassword(passwordEncoder.encode(password));
            admin.setStatus(1);
            try {
                userMapper.insert(admin);
            } catch (DataIntegrityViolationException ignored) {
                admin = userMapper.selectActiveByUsername(username);
                if (admin == null) {
                    throw new IllegalStateException("Admin bootstrap failed");
                }
            }
        }
        UserRoleEntity binding = new UserRoleEntity();
        binding.setUserId(admin.getId());
        binding.setRoleId(adminRole.getId());
        binding.setDepartmentId(null);
        try {
            userRoleMapper.insert(binding);
        } catch (DataIntegrityViolationException ignored) {
            // 唯一索引将多实例或重复启动折叠为幂等成功。
        }
    }

    /**
     * 判断字符串是否为空白。
     *
     * @param value 待判断字符串
     * @return 为空或仅包含空白时返回真
     */
    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
