package cn.lwccxy.knownexus.business.document.job;

import cn.lwccxy.knownexus.business.document.entity.Document;
import cn.lwccxy.knownexus.business.document.entity.DocumentVersion;
import cn.lwccxy.knownexus.business.document.constant.DocumentStatus;
import cn.lwccxy.knownexus.business.document.service.DocumentProcessService;
import cn.lwccxy.knownexus.business.document.service.DocumentService;
import cn.lwccxy.knownexus.business.document.service.DocumentVersionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 文档处理补偿任务
 * 用于处理事件处理失败后的补偿逻辑
 */
@Slf4j
@Component
public class DocumentCompensationJob {

    @Autowired
    private DocumentService documentService;

    @Autowired
    private DocumentVersionService documentVersionService;

    @Autowired
    private DocumentProcessService documentProcessService;

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRY_COUNT = 5;

    /**
     * 补偿阈值（分钟）- 超过此时间才进行补偿
     */
    private static final int COMPENSATION_THRESHOLD_MINUTES = 5;

    /**
     * 文档分段补偿任务
     * 扫描 CONVERTED 状态超过阈值的文档，重新触发分段
     * @Deprecated 不再需要，靠用户在前端手动触发分段，因为需要用户选择分段方式。
     */
//    @Deprecated
//    @XxlJob("documentSplitCompensation")
//    public void documentSplitCompensation() {
//        log.info("========== 开始执行文档分段补偿任务 ==========");
//        int successCount = 0;
//        int failCount = 0;
//
//        try {
//            // 这里简化处理，查询所有 CONVERTED 状态的文档
//            LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();
//            queryWrapper.eq(Document::getStatus, DocumentStatus.CONVERTED);
//            queryWrapper.isNotNull(Document::getConvertedDocUrl);
//
//            List<Document> documents = documentService.list(queryWrapper);
//            log.info("发现 {} 个待补偿的 CONVERTED 状态文档", documents.size());
//
//            for (Document document : documents) {
//                try {
//                    // 检查重试次数（从 extension 字段解析，或使用默认值）
//                    int retryCount = getRetryCount(document);
//                    if (retryCount >= MAX_RETRY_COUNT) {
//                        log.warn("文档 {} 已达最大重试次数 {}，跳过补偿", document.getDocId(), retryCount);
//                        continue;
//                    }
//
//                    log.info("补偿处理文档分段，documentId: {}, retryCount: {}", document.getDocId(), retryCount);
//
//                    // 执行分段
//                    int segmentCount = documentProcessService.split(document);
//
//                    // 更新重试次数
//                    updateRetryCount(document.getDocId(), retryCount + 1);
//
//                    log.info("文档分段补偿成功，documentId: {}, segmentCount: {}", document.getDocId(), segmentCount);
//                    successCount++;
//                } catch (Exception e) {
//                    log.error("文档分段补偿失败，documentId: {}", document.getDocId(), e);
//                    failCount++;
//                }
//            }
//        } catch (Exception e) {
//            log.error("文档分段补偿任务执行异常", e);
//        }
//
//        log.info("========== 文档分段补偿任务完成，成功: {}，失败: {} ==========", successCount, failCount);
//    }

    /**
     * 向量化补偿任务
     * 扫描 CHUNKED 状态但存在未向量化的 segment，重新触发向量化
     */
    @XxlJob("documentEmbeddingCompensation")
    public void documentEmbeddingCompensation() {
        log.info("========== 开始执行向量化补偿任务 ==========");
        int successCount = 0;
        int failCount = 0;

        try {
            // 查询 CHUNKED 状态的文档
            LambdaQueryWrapper<DocumentVersion> docQueryWrapper = new LambdaQueryWrapper<>();
            docQueryWrapper.eq(DocumentVersion::getStatus, DocumentStatus.CHUNKED);

            List<DocumentVersion> documents = documentVersionService.list(docQueryWrapper);
            log.info("发现 {} 个 CHUNKED 状态的文档", documents.size());

            for (DocumentVersion documentVersion : documents) {
                Document document = documentService.getById(documentVersion.getDocId());
                if (!document.getCurrentVersionId().equals(documentVersion.getVersionId())) {
                    log.warn("文档 {} 当前版本 {} 不匹配，跳过补偿", documentVersion.getDocId(), documentVersion.getVersion());
                    continue;
                }

                try {
                    // 执行向量化
                    boolean success = documentProcessService.embedAndStore(documentVersion);

                    if (success) {
                        // 更新重试次数
                        log.info("向量化补偿成功，documentId: {} , version: {}", documentVersion.getDocId(), documentVersion.getVersion());
                        successCount++;
                    } else {
                        log.warn("向量化补偿失败，documentId: {} , version: {}", documentVersion.getDocId(), documentVersion.getVersion());
                        failCount++;
                    }
                } catch (Exception e) {
                    log.error("向量化补偿失败，documentId: {} , version: {}", documentVersion.getDocId(), documentVersion.getVersion(), e);
                    failCount++;
                }
            }
        } catch (Exception e) {
            log.error("向量化补偿任务执行异常", e);
        }

        log.info("========== 向量化补偿任务完成，成功: {}，失败: {} ==========", successCount, failCount);
    }


    /**
     * 扫描存在旧版本残留数据的文档，逐个清理其旧版本的向量与分段状态。
     * 清理前会加文档级分布式锁并与版本切换互斥，同时校验“当前版本已完成向量化”，
     * 避免在新版本尚未写入时把旧版本向量删掉。
     */
    @XxlJob("retryFailedCleanups")
    public void retryFailedCleanups() {
        try {
            List<Document> docsToCleanup = documentService.scanDocumentsNeedingCleanup();
            if (docsToCleanup.isEmpty()) {
                return;
            }

            log.info("定时任务发现 {} 个文档需要清理旧版本数据", docsToCleanup.size());

            for (Document docInfo : docsToCleanup) {
                try {
                    documentService.cleanupStaleVersions(docInfo.getDocId());
                } catch (Exception e) {
                    // 单个文档失败不影响其他文档，等待下次调度重试
                    log.error("清理文档 {} 旧版本数据失败: {}", docInfo.getDocId(), e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("定时清理任务执行异常: {}", e.getMessage(), e);
        }
    }
}
