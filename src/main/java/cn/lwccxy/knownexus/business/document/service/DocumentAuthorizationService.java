package cn.lwccxy.knownexus.business.document.service;

import java.util.List;

/** 实时计算当前用户可用于文档检索的授权范围。 */
public interface DocumentAuthorizationService {

    /**
     * 查询用户当前可检索的文档 ID；每次 Chat 请求均从数据库重新计算。
     *
     * @param userId 当前登录用户主键
     * @return 可检索文档 ID，未授权时返回空列表
     */
    List<Long> findAccessibleDocumentIds(Long userId);
}
