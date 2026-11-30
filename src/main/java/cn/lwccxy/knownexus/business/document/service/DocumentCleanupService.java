package cn.lwccxy.knownexus.business.document.service;

/**
 * 文档版本清理服务
 * 仅提供"删除指定版本自身向量"的原子能力。
 * 注意：本接口不负责判断哪个版本应被清理，调用方必须自行保证传入的版本确实可以失效
 * （例如校验该版本已不是文档的当前版本），否则会误删生效中的向量。
 */
public interface DocumentCleanupService {

    /**
     * 删除指定版本在向量存储（ES）中的数据。
     *
     * @param docId     文档ID
     * @param versionId 待删除向量的版本ID（document_version.version_id）
     */
    void removeVectorsOfVersion(Long docId, Long versionId);
}
