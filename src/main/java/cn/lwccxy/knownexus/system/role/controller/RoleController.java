package cn.lwccxy.knownexus.system.role.controller;

import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.role.domain.dto.RoleRequest;
import cn.lwccxy.knownexus.system.role.domain.vo.RoleVO;
import cn.lwccxy.knownexus.system.role.service.RoleService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 提供 roles 表对应的角色基础 CRUD 和部门范围关联接口。 */
@RestController
@RequestMapping("/api/system/roles")
public class RoleController {
    private final RoleService roleService;

    /**
     * 构造角色控制器。
     *
     * @param roleService 角色模块服务
     */
    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    /**
     * 分页查询角色定义。
     *
     * @param query 页码和页大小，页大小由请求校验限制
     * @return 角色分页结果
     */
    @GetMapping
    public PageResponse<RoleVO> page(@Valid PageQuery query) {
        return roleService.page(query);
    }

    /**
     * 查询指定角色定义。
     *
     * @param roleId 角色主键
     * @return 角色公开视图
     */
    @GetMapping("/{roleId}")
    public Response<RoleVO> get(@PathVariable Long roleId) {
        return Response.success(roleService.get(roleId));
    }

    /**
     * 创建角色定义。
     *
     * @param request 角色编码、名称和描述
     * @return 新角色公开视图
     */
    @PostMapping
    public Response<RoleVO> create(@Valid @RequestBody RoleRequest request) {
        return Response.success(roleService.create(request));
    }

    /**
     * 更新角色定义；系统保留角色不能修改编码。
     *
     * @param roleId 角色主键
     * @param request 角色编码、名称和描述
     * @return 更新后的角色公开视图
     */
    @PutMapping("/{roleId}")
    public Response<RoleVO> update(@PathVariable Long roleId, @Valid @RequestBody RoleRequest request) {
        return Response.success(roleService.update(roleId, request));
    }

    /**
     * 删除未被用户或部门关联引用的角色。
     *
     * @param roleId 角色主键
     * @return 空成功响应
     */
    @DeleteMapping("/{roleId}")
    public Response<Void> delete(@PathVariable Long roleId) {
        roleService.delete(roleId);
        return Response.success();
    }

    /**
     * 将部门加入角色可作用范围，重复配置保持幂等。
     *
     * @param roleId 角色主键
     * @param departmentId 部门主键
     * @return 空成功响应
     */
    @PostMapping("/{roleId}/departments/{departmentId}")
    public Response<Void> assignDepartment(@PathVariable Long roleId, @PathVariable Long departmentId) {
        roleService.assignDepartment(roleId, departmentId);
        return Response.success();
    }

    /**
     * 从角色作用范围中移除部门。
     *
     * @param roleId 角色主键
     * @param departmentId 部门主键
     * @return 空成功响应
     */
    @DeleteMapping("/{roleId}/departments/{departmentId}")
    public Response<Void> removeDepartment(@PathVariable Long roleId, @PathVariable Long departmentId) {
        roleService.removeDepartment(roleId, departmentId);
        return Response.success();
    }
}
