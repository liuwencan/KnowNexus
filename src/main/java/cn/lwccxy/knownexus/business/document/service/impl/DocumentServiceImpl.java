package cn.lwccxy.knownexus.business.document.service.impl;

import cn.lwccxy.knownexus.business.document.constant.DocumentStatus;
import cn.lwccxy.knownexus.business.document.constant.BaseType;
import cn.lwccxy.knownexus.business.document.constant.SegmentStatus;
import cn.lwccxy.knownexus.business.document.constant.DistributeLock;
import cn.lwccxy.knownexus.business.document.entity.Document;
import cn.lwccxy.knownexus.business.document.entity.DocumentVersion;
import cn.lwccxy.knownexus.business.document.entity.DocumentSegment;
import cn.lwccxy.knownexus.business.document.event.DocumentInvalidatedEvent;
import cn.lwccxy.knownexus.business.document.mapper.DocumentMapper;
import cn.lwccxy.knownexus.business.document.mapper.DocumentAclMapper;
import cn.lwccxy.knownexus.business.document.mapper.DocumentVersionMapper;
import cn.lwccxy.knownexus.business.document.mapper.DocumentSegmentMapper;
import cn.lwccxy.knownexus.business.document.service.*;
import cn.lwccxy.knownexus.business.document.service.impl.ExcelProcessServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识文档表 Service 实现类
 */
@Slf4j
@Service
public class DocumentServiceImpl extends ServiceImpl<DocumentMapper, Document> implements DocumentService {

    @Autowired
    private DocumentSegmentMapper documentSegmentMapper;

    @Autowired
    private DocumentVersionMapper documentVersionMapper;

    @Autowired
    private DocumentSegmentService documentSegmentService;

    @Autowired
    private DocumentMapper documentMapper;

    @Autowired
    private DocumentAclMapper documentAclMapper;

    @Autowired
    private DocumentVersionService documentVersionService;

    @Autowired
    private VectorStoreService vectorStoreService;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    /**
     * 更新文档并同步失效受影响的缓存。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateById(Document document) {
        Document previous = getById(document.getDocId());
        boolean updated = super.updateById(document);
        if (updated && previous != null) {
            boolean versionChanged = document.getCurrentVersionId() != null
                    && !Objects.equals(previous.getCurrentVersionId(), document.getCurrentVersionId());
            boolean visibilityRevoked = document.getAccessibleBy() != null
                    && "VISITOR".equals(previous.getAccessibleBy())
                    && !"VISITOR".equals(document.getAccessibleBy());
            boolean deleted = Integer.valueOf(1).equals(document.getDeleted());
            if (versionChanged || visibilityRevoked || deleted) {
                eventPublisher.publishEvent(new DocumentInvalidatedEvent(this, List.of(document.getDocId()), null));
            }
        }
        return updated;
    }

    /**
     * 删除文档，并级联物理删除该文档下的所有分段和版本，同时按 docId 清除向量存储中的数据
     *
     * @param docId 文档ID
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDocumentWithSegments(Long docId) {
        // 按 metadata 中的 docId 删除该文档所有向量
        deleteVectorsByDocId(docId);

        // 物理删除该文档下的所有分段
        documentSegmentMapper.physicalDeleteByDocumentId(docId);

        // 删除该文档对应的 DATA_QUERY 动态物理表
        dropDataQueryTableIfExists(docId);

        // 外键约束要求先清理文档访问授权规则。
        documentAclMapper.deleteByDocId(docId);

        // 物理删除该文档的所有版本记录
        documentVersionMapper.physicalDeleteByDocId(docId);

        // 物理删除文档本身
        boolean removed = baseMapper.physicalDeleteByDocId(docId) > 0;
        if (removed) {
            eventPublisher.publishEvent(new DocumentInvalidatedEvent(this, List.of(docId), null));
        }
        return removed;
    }

    /**
     * 批量删除文档，并级联物理删除这些文档下的所有分段和版本，同时按 docId 批量清除向量存储中的数据
     *
     * @param docIds 文档ID列表
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDocumentsWithSegments(List<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return false;
        }
        // 按 metadata 中的 docId 批量删除所有向量
        deleteVectorsByDocIds(docIds);

        // 物理删除这些文档下的所有分段
        documentSegmentMapper.physicalDeleteByDocumentIds(docIds);

        // 删除这些文档对应的 DATA_QUERY 动态物理表
        for (Long docId : docIds) {
            dropDataQueryTableIfExists(docId);
        }

        // 批量删除前先清理 ACL，避免文档外键阻止物理删除。
        documentAclMapper.deleteByDocIds(docIds);

        // 物理删除这些文档的所有版本记录
        documentVersionMapper.physicalDeleteByDocIds(docIds);

        // 物理删除文档本身
        boolean removed = baseMapper.physicalDeleteByDocIds(docIds) > 0;
        if (removed) {
            eventPublisher.publishEvent(new DocumentInvalidatedEvent(this, docIds, null));
        }
        return removed;
    }

    /**
     * 如果文档是 DATA_QUERY 类型且配置了表名，则删除对应的动态物理表及元数据
     */
    private void dropDataQueryTableIfExists(Long docId) {
        Document document = this.getById(docId);
        if (document == null
                || document.getBaseType() != BaseType.DATA_QUERY
                || document.getTableName() == null
                || document.getTableName().isBlank()) {
            return;
        }
        String physicalTableName = excelProcessServiceImpl.generatePhysicalTableName(document.getTableName());
        excelProcessServiceImpl.dropTable(physicalTableName);
    }

    /**
     * 按 metadata 中的 docId 删除该文档所有向量
     */
    private void deleteVectorsByDocId(Long docId) {
        vectorStoreService.removeByDocId(docId);
    }

    /**
     * 按 metadata 中的 docId 批量删除向量
     */
    private void deleteVectorsByDocIds(List<Long> docIds) {
        vectorStoreService.removeByDocIds(docIds);
    }

    @Autowired
    private DocumentCleanupService documentCleanupService;

    @Autowired
    private ExcelProcessServiceImpl excelProcessServiceImpl;

    /**
     * 让指定版本失效：
     * 1. 按 docId + versionId 清理 ES 向量
     * 2. 将该版本下所有分段状态从 VECTOR_STORED 降为 STORED，并清空 embeddingId
     * 3. 将版本记录状态从 VECTOR_STORED 降为 CHUNKED
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deactivateVersion(Long versionId) {
        DocumentVersion version = documentVersionService.getById(versionId);
        Assert.notNull(version, "版本记录不存在: versionId=" + versionId);
        if (version.getStatus() == DocumentStatus.CHUNKED) {
            return;
        }

        Assert.isTrue(DocumentStatus.VECTOR_STORED == version.getStatus(),
                "版本状态不是 VECTOR_STORED，无法执行失效操作，当前状态: " + version.getStatus());

        Long docId = version.getDocId();
        log.info("开始让版本失效, docId={}, versionId={}", docId, versionId);

        // 1. 按 docId + versionId 清理 ES 向量
        documentCleanupService.removeVectorsOfVersion(docId, versionId);

        // 2. 将该版本下所有分段状态从 VECTOR_STORED 降为 STORED，并清空 embeddingId
        LambdaUpdateWrapper<DocumentSegment> segUpdate = Wrappers.<DocumentSegment>lambdaUpdate()
                .set(DocumentSegment::getStatus, SegmentStatus.STORED)
                .set(DocumentSegment::getEmbeddingId, null)
                .eq(DocumentSegment::getDocumentId, docId)
                .eq(DocumentSegment::getDocumentVersion, versionId)
                .eq(DocumentSegment::getStatus, SegmentStatus.VECTOR_STORED);
        int affected = documentSegmentMapper.update(null, segUpdate);
        log.info("降级分段状态完成, versionId={}, affected={}", versionId, affected);

        // 3. 将版本记录状态从 VECTOR_STORED 降为 CHUNKED
        version.setStatus(DocumentStatus.CHUNKED);
        boolean versionUpdateResult = documentVersionService.updateById(version);
        Assert.isTrue(versionUpdateResult, "文档版本状态更新失败");
        eventPublisher.publishEvent(new DocumentInvalidatedEvent(this, List.of(docId), versionId));
        log.info("版本失效完成, versionId={}", versionId);
    }

    /**
     * 让指定版本生效（重新向量化）：
     * 1. 校验版本状态必须为 CHUNKED
     * 2. 对该版本下所有 STORED 且未向量化的分段分批 embed 并写入 ES
     * 3. 更新分段状态为 VECTOR_STORED
     * 4. 将版本记录状态从 CHUNKED 升为 VECTOR_STORED
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateVersion(Long versionId) {
        DocumentVersion version = documentVersionService.getById(versionId);
        Assert.notNull(version, "版本记录不存在: versionId=" + versionId);

        if (version.getStatus() == DocumentStatus.VECTOR_STORED) {
            return;
        }

        Assert.isTrue(DocumentStatus.CHUNKED == version.getStatus(),
                "版本状态不是 CHUNKED，无法执行生效操作，当前状态: " + version.getStatus());

        Long docId = version.getDocId();
        log.info("开始让版本生效（重新向量化）, docId={}, versionId={}", docId, versionId);

        // 分页扫描 STORED 且未向量化的分段（skipEmbedding=0）
        LambdaQueryWrapper<DocumentSegment> queryWrapper = Wrappers.<DocumentSegment>lambdaQuery()
                .eq(DocumentSegment::getDocumentId, docId)
                .eq(DocumentSegment::getDocumentVersion, versionId)
                .eq(DocumentSegment::getStatus, SegmentStatus.STORED)
                .eq(DocumentSegment::getSkipEmbedding, 0)
                .isNull(DocumentSegment::getEmbeddingId);

        Page<DocumentSegment> page = documentSegmentService.page(new Page<>(1, 100), queryWrapper);
        while (!page.getRecords().isEmpty()) {
            List<DocumentSegment> batch = page.getRecords();
            List<String> embeddingIds = vectorStoreService.embedAndStore(batch);

            for (int i = 0; i < batch.size(); i++) {
                DocumentSegment seg = batch.get(i);
                seg.setEmbeddingId(embeddingIds.get(i));
                seg.setStatus(SegmentStatus.VECTOR_STORED);
                boolean updateResult = documentSegmentService.updateById(seg);
                Assert.isTrue(updateResult, "分段更新失败: " + seg.getId());
            }

            page = documentSegmentService.page(new Page<>(page.getCurrent(), 100), queryWrapper);
        }

        // 将版本记录状态升为 VECTOR_STORED
        version.setStatus(DocumentStatus.VECTOR_STORED);
        boolean result = documentVersionService.updateById(version);
        Assert.isTrue(result, "版本记录更新失败: " + versionId);
        log.info("版本生效完成, versionId={}", versionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean advanceDocumentAndVersionStatus(Long docId, Long versionId, DocumentStatus targetStatus) {
        Assert.notNull(docId, "文档ID不能为空");
        Assert.notNull(versionId, "版本ID不能为空");
        Assert.notNull(targetStatus, "目标状态不能为空");

        Document document = this.getById(docId);
        Assert.notNull(document, "文档不存在: docId=" + docId);

        DocumentVersion version = documentVersionService.getById(versionId);
        Assert.notNull(version, "版本记录不存在: versionId=" + versionId);
        Assert.isTrue(docId.equals(version.getDocId()), "版本不属于该文档");

        boolean updated = false;

        if (shouldAdvanceStatus(document.getStatus(), targetStatus)) {
            document.setStatus(targetStatus);
            boolean docResult = this.updateById(document);
            Assert.isTrue(docResult, "文档状态更新失败: docId=" + docId);
            updated = true;
            log.info("文档状态已推进, docId={}, status={}", docId, targetStatus);
        } else {
            log.info("文档状态无需推进, docId={}, currentStatus={}, targetStatus={}",
                    docId, document.getStatus(), targetStatus);
        }

        if (shouldAdvanceStatus(version.getStatus(), targetStatus)) {
            version.setStatus(targetStatus);
            boolean versionResult = documentVersionService.updateById(version);
            Assert.isTrue(versionResult, "版本状态更新失败: versionId=" + versionId);
            updated = true;
            log.info("版本状态已推进, versionId={}, status={}", versionId, targetStatus);
        } else {
            log.info("版本状态无需推进, versionId={}, currentStatus={}, targetStatus={}",
                    versionId, version.getStatus(), targetStatus);
        }

        return updated;
    }

    /**
     * 判断状态是否需要推进。
     * 当前状态为空或按枚举声明顺序早于目标状态时，才允许推进。
     */
    private boolean shouldAdvanceStatus(DocumentStatus current, DocumentStatus target) {
        if (current == null) {
            return true;
        }
        return current.ordinal() < target.ordinal();
    }

    @Override
    public List<Document> scanDocumentsNeedingCleanup() {
        // 1. 候选文档：状态为 VECTOR_STORED 且存在当前版本
        QueryWrapper<Document> docWrapper = new QueryWrapper<>();
        docWrapper.eq("status", DocumentStatus.VECTOR_STORED.name())
                .isNotNull("current_version_id");
        List<Document> documents = this.list(docWrapper);
        if (documents.isEmpty()) {
            return documents;
        }

        // 2. 以版本表为准：当前版本必须已 VECTOR_STORED（新版本向量确实写完），且存在其他仍为 VECTOR_STORED 的版本
        Map<Long, Long> currentVersionIdMap = documents.stream()
                .collect(Collectors.toMap(Document::getDocId, Document::getCurrentVersionId));
        List<DocumentVersion> vectorStoredVersions = documentVersionService.list(
                new QueryWrapper<DocumentVersion>()
                        .in("doc_id", documents.stream().map(Document::getDocId).toList())
                        .eq("status", DocumentStatus.VECTOR_STORED.name()));

        Set<Long> readyDocIds = new HashSet<>();
        Set<Long> docIdsWithStaleVersion = new HashSet<>();
        for (DocumentVersion version : vectorStoredVersions) {
            Long currentVersionId = currentVersionIdMap.get(version.getDocId());
            if (currentVersionId == null) {
                continue;
            }
            if (currentVersionId.equals(version.getVersionId())) {
                readyDocIds.add(version.getDocId());
            } else {
                docIdsWithStaleVersion.add(version.getDocId());
            }
        }

        return documents.stream()
                .filter(doc -> readyDocIds.contains(doc.getDocId())
                        && docIdsWithStaleVersion.contains(doc.getDocId()))
                .toList();
    }

    /**
     * 清理指定文档的旧版本向量数据。
     * 关键约束：只有当前版本记录已经 VECTOR_STORED（向量已写入）时，才允许清理旧版本，
     * 避免在版本切换（新版本尚未写入 ES）期间把旧版本向量删掉。
     */
    @Override
    @DistributeLock(scene = "document-upload", keyExpression = "#docId", waitTime = 3000)
    @Transactional(rollbackFor = Exception.class)
    public void cleanupStaleVersions(Long docId) {
        Document document = this.getById(docId);
        if (document == null || document.getCurrentVersionId() == null) {
            return;
        }
        Long currentVersionId = document.getCurrentVersionId();

        // 前置校验：当前版本必须已完成向量化，否则可能在新版本尚未写入时删掉旧版本数据
        DocumentVersion currentVersion = documentVersionService.getById(currentVersionId);
        if (currentVersion == null || currentVersion.getStatus() != DocumentStatus.VECTOR_STORED) {
            log.info("当前版本尚未完成向量化，跳过旧版本清理, docId={}, currentVersionId={}", docId, currentVersionId);
            return;
        }

        List<DocumentVersion> staleVersions = documentVersionService.list(
                new QueryWrapper<DocumentVersion>()
                        .eq("doc_id", docId)
                        .eq("status", DocumentStatus.VECTOR_STORED.name())
                        .ne("version_id", currentVersionId));

        for (DocumentVersion staleVersion : staleVersions) {
            // 二次校验：清理前重新确认当前版本未发生变化，避免版本切换期间误删
            Document latest = this.getById(docId);
            if (latest == null || !currentVersionId.equals(latest.getCurrentVersionId())) {
                log.info("清理过程中文档当前版本发生变化，中止本次清理, docId={}", docId);
                return;
            }
            log.info("开始清理旧版本数据, docId={}, staleVersionId={}, currentVersionId={}",
                    docId, staleVersion.getVersionId(), currentVersionId);
            deactivateVersion(staleVersion.getVersionId());
        }
    }
}
