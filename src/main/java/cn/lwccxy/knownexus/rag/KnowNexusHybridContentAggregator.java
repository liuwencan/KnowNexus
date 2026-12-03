package cn.lwccxy.knownexus.rag;

import cn.lwccxy.knownexus.common.utils.ContentUtil;
import cn.lwccxy.knownexus.rag.model.RagReference;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.aggregator.ContentAggregator;
import dev.langchain4j.rag.query.Query;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.DOC_ID;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.FILE_NAME;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.URL;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.VERSION;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.CHUNK_ID;

/**
 * 混合内容聚合器
 * <p>
 * 将检索结果分为两类：
 * <ul>
 *   <li><b>结构化结果</b>：来自 SQL/Cypher 查询，标记了 {@code skipRerank}，直接透传，不参与 RRF 融合和 scoring model 重排序</li>
 *   <li><b>非结构化结果</b>：来自向量/全文检索，委托给底层聚合器（如重排序聚合器）进行融合和重排序</li>
 * </ul>
 * 最终输出顺序：结构化结果在前，非结构化结果在后。
 */
public class KnowNexusHybridContentAggregator implements ContentAggregator {

    private final ContentAggregator unstructuredAggregator;
    private final SseEmitter emitter;
    private volatile List<RagReference> references = List.of();

    public KnowNexusHybridContentAggregator(ContentAggregator unstructuredAggregator, SseEmitter emitter) {
        this.unstructuredAggregator = unstructuredAggregator;
        this.emitter = emitter;
    }

    /**
     * @param queryToContents Kv结构, k是查询, value是检索回来的对应知识列表
     */
    @Override
    public List<Content> aggregate(Map<Query, Collection<List<Content>>> queryToContents) {
        if (queryToContents == null || queryToContents.isEmpty()) {
            references = List.of();
            return new ArrayList<>();
        }

        List<Content> structuredContents = new ArrayList<>();
        Map<Query, Collection<List<Content>>> unstructuredQueryToContents = new LinkedHashMap<>();

        // 遍历每一个Query
        for (Map.Entry<Query, Collection<List<Content>>> entry : queryToContents.entrySet()) {
            Query query = entry.getKey();
            Collection<List<Content>> contentLists = entry.getValue();

            List<List<Content>> unstructuredLists = new ArrayList<>();

            // 遍历Query检索到的对应知识列表
            for (List<Content> contents : contentLists) {
                List<Content> unstructured = new ArrayList<>();
                for (Content content : contents) {
                    if (ContentUtil.isSkipRerank(content)) {
                        // 如果有跳过标记, 代表是结构化内容, 放到 structuredContents
                        structuredContents.add(content);
                    } else {
                        // 如果是非结构化标记
                        unstructured.add(content);
                    }
                }

                if (!unstructured.isEmpty()) {
                    unstructuredLists.add(unstructured);
                }
            }

            if (!unstructuredLists.isEmpty()) {
                unstructuredQueryToContents.put(query, unstructuredLists);
            }
        }

        List<Content> unstructuredResults = unstructuredAggregator.aggregate(unstructuredQueryToContents);

        List<Content> combined = new ArrayList<>(structuredContents.size() + unstructuredResults.size());
        combined.addAll(structuredContents);
        combined.addAll(unstructuredResults);
        references = toReferences(combined);
        return combined;
    }

    /** 获取本轮最终入模内容对应的引用快照。
     *
     * @return 去重后的引用列表
     */
    public List<RagReference> getReferences() {
        return references;
    }

    /** 从检索元数据组装前端引用，并按文档、版本和分块去重。
     *
     * @param contents 最终检索内容
     * @return 可展示的引用列表
     */
    private List<RagReference> toReferences(List<Content> contents) {
        List<RagReference> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Content content : contents) {
            if (content == null || content.textSegment() == null || content.textSegment().metadata() == null) {
                continue;
            }
            var metadata = content.textSegment().metadata();
            String documentId = metadataValue(metadata, DOC_ID);
            String title = metadataValue(metadata, FILE_NAME);
            String url = metadataValue(metadata, URL);
            String versionId = metadataValue(metadata, VERSION);
            String chunkId = metadataValue(metadata, CHUNK_ID);
            if (!StringUtils.hasText(documentId) && !StringUtils.hasText(url) && !StringUtils.hasText(title)) {
                continue;
            }
            String identity = String.join("|", nullToEmpty(documentId), nullToEmpty(versionId), nullToEmpty(chunkId),
                    nullToEmpty(url), nullToEmpty(content.textSegment().text()));
            if (!seen.add(identity)) {
                continue;
            }
            RagReference reference = new RagReference();
            reference.setDocumentId(documentId);
            reference.setTitle(title);
            reference.setUrl(url);
            reference.setVersionId(versionId);
            reference.setChunkId(chunkId);
            reference.setContent(content.textSegment().text());
            Object score = content.metadata().get(dev.langchain4j.rag.content.ContentMetadata.RERANKED_SCORE);
            if (score instanceof Number number) {
                reference.setScore(number.doubleValue());
            }
            result.add(reference);
        }
        return List.copyOf(result);
    }

    /** 将空元数据值规范化，保证引用去重键稳定。
     *
     * @param value 原始值
     * @return 非空字符串或空串
     */
    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 从元数据中读取字符串，兼容文档 ID 和版本 ID 以数值类型写入的情况。
     *
     * @param metadata 内容元数据
     * @param key 元数据键
     * @return 格式化后的值
     */
    private String metadataValue(dev.langchain4j.data.document.Metadata metadata, String key) {
        Object value = metadata.toMap().get(key);
        return value == null ? null : String.valueOf(value);
    }
}
