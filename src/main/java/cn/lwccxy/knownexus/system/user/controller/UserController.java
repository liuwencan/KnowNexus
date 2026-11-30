package cn.lwccxy.knownexus.system.user.controller;

import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.role.domain.dto.RoleAssignmentRequest;
import cn.lwccxy.knownexus.system.role.service.RoleService;
import cn.lwccxy.knownexus.system.user.domain.dto.UserCreateRequest;
import cn.lwccxy.knownexus.system.user.domain.dto.UserUpdateRequest;
import cn.lwccxy.knownexus.system.user.domain.vo.UserVO;
import cn.lwccxy.knownexus.system.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 提供 users 表对应的用户基础 CRUD 和用户角色关联接口。 */
@RestController
@RequestMapping("/api/system/users")
public class UserController {
    private final UserService userService;
    private final RoleService roleService;

    /**
     * 构造用户控制器。
     *
     * @param userService 用户模块服务
     * @param roleService 角色关联服务
     */
    public UserController(UserService userService, RoleService roleService) {
        this.userService = userService;
        this.roleService = roleService;
    }

    /**
     * 分页查询用户公开资料。
     *
     * @param query 页码和页大小，页大小由请求校验限制
     * @return 用户分页结果，不包含密码等内部字段
     */
    @GetMapping
    public PageResponse<UserVO> page(@Valid PageQuery query) {
        return userService.page(query);
    }

    /**
     * 查询指定用户的公开资料。
     *
     * @param userId 用户主键
     * @return 用户公开视图，不包含密码等内部字段
     */
    @GetMapping("/{userId}")
    public Response<UserVO> get(@PathVariable Long userId) {
        return Response.success(userService.get(userId));
    }

    /**
     * 由管理员创建用户并自动授予普通员工角色。
     *
     * @param request 用户资料和初始密码，密码只用于生成哈希
     * @return 新用户公开视图
     */
    @PostMapping
    public Response<UserVO> create(@Valid @RequestBody UserCreateRequest request) {
        return Response.success(userService.create(request));
    }

    /**
     * 更新用户资料或账号状态；禁用账号时服务会撤销其会话。
     *
     * @param userId 用户主键
     * @param request 可更新的用户资料与状态
     * @return 更新后的用户公开视图
     */
    @PutMapping("/{userId}")
    public Response<UserVO> update(@PathVariable Long userId, @Valid @RequestBody UserUpdateRequest request) {
        return Response.success(userService.update(userId, request));
    }

    /**
     * 软删除用户并撤销其已有会话。
     *
     * @param userId 用户主键
     * @return 空成功响应
     */
    @DeleteMapping("/{userId}")
    public Response<Void> delete(@PathVariable Long userId) {
        userService.delete(userId);
        return Response.success();
    }

    /**
     * 为用户绑定角色和可选部门作用域，重复绑定保持幂等。
     *
     * @param userId 用户主键
     * @param request 角色及可选部门作用域
     * @return 空成功响应
     */
    @PostMapping("/{userId}/roles")
    public Response<Void> assignRole(@PathVariable Long userId, @Valid @RequestBody RoleAssignmentRequest request) {
        roleService.assignUserRole(userId, request);
        return Response.success();
    }

    /**
     * 移除用户的指定角色作用域；未提供部门参数时移除全局绑定。
     *
     * @param userId 用户主键
     * @param roleId 角色主键
     * @param departmentId 可选的部门作用域
     * @return 空成功响应
     */
    @DeleteMapping("/{userId}/roles/{roleId}")
    public Response<Void> removeRole(@PathVariable Long userId, @PathVariable Long roleId,
                                     @RequestParam(required = false) Long departmentId) {
        roleService.removeUserRole(userId, roleId, departmentId);
        return Response.success();
    }
}
