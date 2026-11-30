package cn.lwccxy.knownexus.system.auth.controller;

import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.auth.domain.dto.LoginRequest;
import cn.lwccxy.knownexus.system.auth.domain.dto.RegisterRequest;
import cn.lwccxy.knownexus.system.auth.domain.vo.AuthSessionVO;
import cn.lwccxy.knownexus.system.user.domain.vo.UserVO;
import cn.lwccxy.knownexus.system.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供注册、登录、当前用户和登出接口。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    /**
     * 构造认证控制器。
     *
     * @param authService 认证服务
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 注册普通员工账号。
     *
     * @param request 注册参数
     * @return 不含密码的用户视图
     */
    @PostMapping("/register")
    public Response<UserVO> register(@Valid @RequestBody RegisterRequest request) {
        return Response.success(authService.register(request));
    }

    /**
     * 校验账号并创建 Sa-Token 会话。
     *
     * @param request 登录参数
     * @return 会话令牌和用户视图
     */
    @PostMapping("/login")
    public Response<AuthSessionVO> login(@Valid @RequestBody LoginRequest request) {
        return Response.success(authService.login(request));
    }

    /**
     * 返回当前登录用户。
     *
     * @return 当前用户公开资料
     */
    @GetMapping("/me")
    public Response<UserVO> me() {
        return Response.success(authService.currentUser());
    }

    /**
     * 撤销当前会话令牌。
     *
     * @return 空成功响应
     */
    @PostMapping("/logout")
    public Response<Void> logout() {
        authService.logout();
        return Response.success();
    }
}
