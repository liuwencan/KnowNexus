package cn.lwccxy.knownexus.system.auth.service;

import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpUtil;
import cn.lwccxy.knownexus.common.exception.BizException;
import cn.lwccxy.knownexus.system.auth.domain.dto.LoginRequest;
import cn.lwccxy.knownexus.system.auth.domain.dto.RegisterRequest;
import cn.lwccxy.knownexus.system.auth.domain.vo.AuthSessionVO;
import cn.lwccxy.knownexus.system.auth.exception.AuthErrorCode;
import cn.lwccxy.knownexus.system.user.domain.entity.UserEntity;
import cn.lwccxy.knownexus.system.user.domain.vo.UserVO;
import cn.lwccxy.knownexus.system.user.mapper.UserMapper;
import cn.lwccxy.knownexus.system.user.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 只负责身份认证、注册和 Sa-Token 会话生命周期。 */
@Service
public class AuthService {
    public static final String EMPLOYEE_ROLE_CODE = "employee";
    public static final String ADMIN_ROLE_CODE = "admin";

    private final UserMapper userMapper;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    /**
     * 构造认证服务。
     *
     * @param userMapper 用户查询 Mapper
     * @param userService 用户模块服务
     * @param passwordEncoder BCrypt 编码器
     */
    public AuthService(UserMapper userMapper, UserService userService, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 注册账号并自动获得普通员工全局角色。
     *
     * @param request 注册请求
     * @return 用户公开视图
     */
    @Transactional
    public UserVO register(RegisterRequest request) {
        return userService.register(request);
    }

    /**
     * 使用 BCrypt 校验账号并创建 Redis 持久化会话。
     *
     * @param request 登录请求
     * @return 会话令牌与用户视图
     */
    public AuthSessionVO login(LoginRequest request) {
        UserEntity user = userMapper.selectActiveByUsername(request.getUsername());
        if (user == null || user.getStatus() == null || user.getStatus() != 1
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(AuthErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        SaTokenInfo tokenInfo;
        try {
            // Sa-Token DAO 负责写入 Redis，写入失败时拒绝返回可用会话。
            StpUtil.login(user.getId());
            tokenInfo = StpUtil.getTokenInfo();
        } catch (SaTokenException ex) {
            throw new BizException(AuthErrorCode.AUTH_REDIS_UNAVAILABLE);
        }
        AuthSessionVO session = new AuthSessionVO();
        session.setTokenName(tokenInfo.getTokenName());
        session.setTokenValue(tokenInfo.getTokenValue());
        session.setUser(userService.toVO(user));
        return session;
    }

    /**
     * 查询当前登录用户并再次校验数据库状态。
     *
     * @return 当前用户公开视图
     */
    public UserVO currentUser() {
        StpUtil.checkLogin();
        Long userId = StpUtil.getLoginIdAsLong();
        UserEntity user = userMapper.selectById(userId);
        if (user == null || user.getDeletedAt() != null || user.getStatus() != 1) {
            StpUtil.logout(userId);
            throw new BizException(AuthErrorCode.AUTH_NOT_LOGIN);
        }
        return userService.toVO(user);
    }

    /**
     * 撤销当前会话令牌。
     */
    public void logout() {
        StpUtil.logout();
    }
}
