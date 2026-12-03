package cn.lwccxy.knownexus.business.document.controller;

import cn.lwccxy.knownexus.business.document.domain.dto.DocumentAclRequest;
import cn.lwccxy.knownexus.business.document.domain.vo.DocumentAclVO;
import cn.lwccxy.knownexus.business.document.service.DocumentAclService;
import cn.lwccxy.knownexus.common.response.Response;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 提供文档访问授权规则的 HTTP CRUD 接口。 */
@RestController
@RequestMapping("/api/document/{docId}/acl")
public class DocumentAclController {
    private final DocumentAclService documentAclService;

    /**
     * 构造文档授权控制器。
     *
     * @param documentAclService 文档授权服务
     */
    public DocumentAclController(DocumentAclService documentAclService) {
        this.documentAclService = documentAclService;
    }

    /**
     * 查询指定文档的授权规则。
     *
     * @param docId 文档主键
     * @return 授权规则列表
     */
    @GetMapping
    public Response<List<DocumentAclVO>> list(@PathVariable Long docId) {
        return Response.success(documentAclService.list(docId));
    }

    /**
     * 为文档新增用户、部门或角色授权。
     *
     * @param docId 文档主键
     * @param request 授权主体和部门范围
     * @return 新建规则
     */
    @PostMapping
    public Response<DocumentAclVO> create(@PathVariable Long docId,
                                          @Valid @RequestBody DocumentAclRequest request) {
        return Response.success(documentAclService.create(docId, request));
    }

    /**
     * 更新指定授权规则。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     * @param request 新的授权主体和部门范围
     * @return 更新后的规则
     */
    @PutMapping("/{aclId}")
    public Response<DocumentAclVO> update(@PathVariable Long docId, @PathVariable Long aclId,
                                          @Valid @RequestBody DocumentAclRequest request) {
        return Response.success(documentAclService.update(docId, aclId, request));
    }

    /**
     * 移除指定授权规则。
     *
     * @param docId 文档主键
     * @param aclId 授权规则主键
     * @return 空成功响应
     */
    @DeleteMapping("/{aclId}")
    public Response<Void> delete(@PathVariable Long docId, @PathVariable Long aclId) {
        documentAclService.delete(docId, aclId);
        return Response.success();
    }
}
