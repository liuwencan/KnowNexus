package cn.lwccxy.knownexus.business.document.service.impl;

import cn.lwccxy.knownexus.business.document.service.DocumentCleanupService;
import cn.lwccxy.knownexus.business.document.service.VectorStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 文档版本清理服务实现
 * 负责删除指定版本自身的向量（ES）
 */
@Slf4j
@Service
public class DocumentCleanupServiceImpl implements DocumentCleanupService {

    @Autowired
    private VectorStoreService vectorStoreService;

    @Override
    public void removeVectorsOfVersion(Long docId, Long versionId) {
        log.info("开始删除文档 {} 版本 {} 的向量数据", docId, versionId);

        // 删除的是 versionId 自身对应的向量，调用方需自行保证该版本可以失效
        vectorStoreService.removeByDocIdAndVersion(docId, versionId);
        log.info("删除文档 {} 版本 {} 的向量数据完成", docId, versionId);
    }
}
