package cn.lwccxy.knownexus.business.document.controller;

import cn.lwccxy.knownexus.business.document.entity.DocumentSegment;
import cn.lwccxy.knownexus.business.document.service.DocumentSegmentService;
import cn.lwccxy.knownexus.common.response.PageResponse;
import cn.lwccxy.knownexus.common.response.Response;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 知识片段表 Controller
 */
@RestController
@RequestMapping("/api/segment")
public class SegmentController {

    @Autowired
    private DocumentSegmentService documentSegmentService;

    /**
     * 分页查询
     */
    @GetMapping("/page")
    public PageResponse<DocumentSegment> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size) {
        Page<DocumentSegment> page = documentSegmentService.page(new Page<>(current, size));
        return PageResponse.success(page.getRecords(), page.getCurrent(), page.getTotal(), page.getSize());
    }

    /**
     * 根据ID查询
     */
    @GetMapping("/{id}")
    public Response<DocumentSegment> getById(@PathVariable Long id) {
        return Response.success(documentSegmentService.getById(id));
    }

    /**
     * 根据文档ID查询片段列表
     */
    @GetMapping("/list-by-document")
    public Response<List<DocumentSegment>> listByDocumentId(@RequestParam Long documentId) {
        QueryWrapper<DocumentSegment> wrapper = new QueryWrapper<>();
        wrapper.eq("document_id", documentId).orderByAsc("chunk_order");
        return Response.success(documentSegmentService.list(wrapper));
    }

    /**
     * 根据文档ID分页查询片段
     *
     * @param documentId      文档ID
     * @param documentVersion 版本ID（可选，传入时只查该版本分段，不传时查该文档所有版本分段）
     * @param current         当前页
     * @param size            每页大小
     * @return 分页结果
     */
    @GetMapping("/page-by-document")
    public PageResponse<DocumentSegment> pageByDocumentId(
            @RequestParam Long documentId,
            @RequestParam(required = false) Long documentVersion,
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size) {
        Page<DocumentSegment> page = new Page<>(current, size);
        QueryWrapper<DocumentSegment> wrapper = new QueryWrapper<>();
        wrapper.eq("document_id", documentId);
        if (documentVersion != null) {
            wrapper.eq("document_version", documentVersion);
        }
        wrapper.orderByAsc("chunk_order");
        Page<DocumentSegment> result = documentSegmentService.page(page, wrapper);
        return PageResponse.success(result.getRecords(), result.getCurrent(), result.getTotal(), result.getSize());
    }

    /**
     * 根据文档ID统计片段数量
     *
     * @param documentId      文档ID
     * @param documentVersion 版本ID（可选，传入时只统计该版本分段数量）
     * @return 片段数量
     */
    @GetMapping("/count-by-document")
    public Response<Long> countByDocumentId(
            @RequestParam Long documentId,
            @RequestParam(required = false) Long documentVersion) {
        QueryWrapper<DocumentSegment> wrapper = new QueryWrapper<>();
        wrapper.eq("document_id", documentId);
        if (documentVersion != null) {
            wrapper.eq("document_version", documentVersion);
        }
        return Response.success(documentSegmentService.count(wrapper));
    }

    /**
     * 根据状态查询列表
     */
    @GetMapping("/list-by-status")
    public Response<List<DocumentSegment>> listByStatus(@RequestParam String status) {
        QueryWrapper<DocumentSegment> wrapper = new QueryWrapper<>();
        wrapper.eq("status", status);
        return Response.success(documentSegmentService.list(wrapper));
    }

    /**
     * 新增
     */
    @PostMapping
    public Response<Boolean> save(@RequestBody DocumentSegment segment) {
        return Response.success(documentSegmentService.save(segment));
    }

    /**
     * 批量新增
     */
    @PostMapping("/batch")
    public Response<Boolean> saveBatch(@RequestBody List<DocumentSegment> segments) {
        return Response.success(documentSegmentService.saveBatch(segments));
    }

    /**
     * 根据ID更新
     * <p>
     * 禁止直接修改父分段（skipEmbedding=1），父分段内容由子分段修改时自动同步。
     * 如需修改父分段内容，请修改对应的子分段。
     */
    @PutMapping
    public Response<Boolean> updateById(@RequestBody DocumentSegment segment) {
        DocumentSegment existing = documentSegmentService.getById(segment.getId());
        if (existing != null && existing.getSkipEmbedding() != null && existing.getSkipEmbedding() == 1) {
            throw new IllegalArgumentException("父分段不支持直接修改，请修改对应的子分段");
        }
        return Response.success(documentSegmentService.updateById(segment, true));
    }

    /**
     * 根据ID删除
     */
    @DeleteMapping("/{id}")
    public Response<Boolean> removeById(@PathVariable Long id) {
        return Response.success(documentSegmentService.removeById(id));
    }

    /**
     * 批量删除
     */
    @DeleteMapping("/batch")
    public Response<Boolean> removeByIds(@RequestParam List<Long> ids) {
        return Response.success(documentSegmentService.removeByIds(ids));
    }
}
