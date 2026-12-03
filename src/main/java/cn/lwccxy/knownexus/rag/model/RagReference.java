package cn.lwccxy.knownexus.rag.model;

import lombok.Data;

/** 面向聊天 UI 的检索引用；url 指向被检索文档的原文地址。 */
@Data
public class RagReference {
    private String documentId;
    private String title;
    private String url;
    private String versionId;
    private String chunkId;
    private String content;
    private Double score;
}
