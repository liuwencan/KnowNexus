package cn.lwccxy.knownexus.system.department.controller;

import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import cn.lwccxy.knownexus.system.department.domain.dto.DepartmentRequest;
import cn.lwccxy.knownexus.system.department.domain.vo.DepartmentVO;
import cn.lwccxy.knownexus.system.department.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 提供 departments 表对应的部门树基础 CRUD 接口。 */
@RestController
@RequestMapping("/api/system/departments")
public class DepartmentController {
    private final DepartmentService departmentService;

    /**
     * 构造部门控制器。
     *
     * @param departmentService 部门模块服务
     */
    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    /**
     * 分页查询未删除的部门。
     *
     * @param query 页码和页大小，页大小由请求校验限制
     * @return 部门分页结果
     */
    @GetMapping
    public PageResponse<DepartmentVO> page(@Valid PageQuery query) {
        return departmentService.page(query);
    }

    /**
     * 查询指定部门公开资料。
     *
     * @param departmentId 部门主键
     * @return 未删除部门的公开视图
     */
    @GetMapping("/{departmentId}")
    public Response<DepartmentVO> get(@PathVariable Long departmentId) {
        return Response.success(departmentService.get(departmentId));
    }

    /**
     * 创建部门并根据父部门生成层级路径。
     *
     * @param request 部门名称、父部门及可选状态
     * @return 新部门公开视图
     */
    @PostMapping
    public Response<DepartmentVO> create(@Valid @RequestBody DepartmentRequest request) {
        return Response.success(departmentService.create(request));
    }

    /**
     * 更新部门并在同一事务内维护后代路径。
     *
     * @param departmentId 部门主键
     * @param request 部门名称、父部门及可选状态
     * @return 更新后的部门公开视图
     */
    @PutMapping("/{departmentId}")
    public Response<DepartmentVO> update(@PathVariable Long departmentId,
                                         @Valid @RequestBody DepartmentRequest request) {
        return Response.success(departmentService.update(departmentId, request));
    }

    /**
     * 软删除没有子部门或业务引用的部门。
     *
     * @param departmentId 部门主键
     * @return 空成功响应
     */
    @DeleteMapping("/{departmentId}")
    public Response<Void> delete(@PathVariable Long departmentId) {
        departmentService.delete(departmentId);
        return Response.success();
    }
}
