package cn.lwccxy.knownexus.rag;

import cn.lwccxy.knownexus.business.document.service.DocumentSegmentService;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.elasticsearch.ElasticsearchContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.elasticsearch.*;
import dev.langchain4j.store.embedding.filter.Filter;
import dev.langchain4j.store.embedding.filter.comparison.IsEqualTo;
import dev.langchain4j.store.embedding.filter.comparison.IsIn;
import dev.langchain4j.store.embedding.filter.logical.And;
import dev.langchain4j.store.embedding.filter.logical.Or;
import org.elasticsearch.client.RestClient;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.BROTHER_CHUNK_ID;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.DOC_ID;
import static cn.lwccxy.knownexus.rag.constant.MetadataKeyConstant.PARENT_CHUNK_ID;
import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;
import static java.util.stream.Collectors.toList;

/**
 * KnowEngine Elasticsearch 内容检索器
 * <p>
 * 基于 Elasticsearch 的向量检索实现，支持以下特性：
 * <ul>
 *   <li><b>向量检索 (KNN)</b>：使用 Embedding 模型将查询文本向量化，进行相似度搜索</li>
 *   <li><b>全文检索</b>：支持 Elasticsearch 全文搜索，扩展了默认检索不支持的权限过滤功能</li>
 *   <li><b>混合检索</b>：结合向量检索和全文检索（需 Elasticsearch 相应许可证）</li>
 *   <li><b>关联内容扩展</b>：自动检索兄弟分段 (brother chunk) 和父分段 (parent chunk) 内容</li>
 * </ul>
 * <p>
 * <b>关联内容扩展机制：</b>
 * <ul>
 *   <li>兄弟分段：具有相同父分段的其他子分段，用于获取完整上下文</li>
 *   <li>父分段：从 Redis 中读取父分段的完整文本，替换子分段以获得更完整的语义</li>
 * </ul>
 * <p>
 *
 * @see ElasticsearchContentRetriever
 * @see ContentRetriever
 */
public class KnowNexusElasticsearchContentRetriever extends AbstractElasticsearchEmbeddingStore implements ContentRetriever {

    private static final Logger log = LoggerFactory.getLogger(ElasticsearchContentRetriever.class);
    private final EmbeddingModel embeddingModel;
    private final int maxResults;
    private final double minScore;
    private final Filter filter;
    private final DocumentSegmentService documentSegmentService;
    private final SseEmitter emitter;

    /**
     * Creates an instance of ElasticsearchContentRetriever using a RestClient.
     *
     * @param configuration  Elasticsearch retriever configuration to use (knn, script, full text, hybrid, hybrid with reranker)
     * @param restClient     Elasticsearch Rest Client (mandatory)
     * @param indexName      Elasticsearch index name (optional). Default value: "default".
     *                       Index will be created automatically if not exists.
     * @param embeddingModel Embedding model to be used by the retriever
     * @param maxResults     Maximum number of results to retrieve
     * @param minScore       Minimum score threshold for retrieved results
     * @param filter         Filter to apply during retrieval
     */
    public KnowNexusElasticsearchContentRetriever(
            ElasticsearchConfiguration configuration,
            RestClient restClient,
            String indexName,
            EmbeddingModel embeddingModel,
            final int maxResults,
            final double minScore,
            final Filter filter,
            DocumentSegmentService documentSegmentService,
            SseEmitter emitter) {
        this.embeddingModel = embeddingModel;
        this.maxResults = maxResults;
        this.minScore = minScore;
        this.filter = filter;
        this.documentSegmentService = documentSegmentService;
        // 初始化ES客户端、index索引、配置
        this.initialize(configuration, restClient, indexName);
        this.emitter = emitter;
    }

    private List<TextSegment> toTextList(SearchResponse<Document> response) {
        return response.hits().hits().stream()
                .map(hit -> Optional.ofNullable(hit.source())
                        .map(document -> document.getText() == null
                                ? null
                                : TextSegment.from(
                                document.getText(),
                                new Metadata(document.getMetadata())
                                        .put(ContentMetadata.SCORE.name(), hit.score())
                                        .put(ContentMetadata.EMBEDDING_ID.name(), hit.id())))
                        .orElse(null))
                .collect(toList());
    }

    /**
     * 根据查询条件检索相关内容
     * <p>
     * 根据当前配置的检索模式执行内容检索，支持以下三种模式：
     * <ul>
     *   <li><b>全文检索</b>：当配置为 {@link ElasticsearchConfigurationFullText} 时，直接执行全文搜索</li>
     *   <li><b>混合检索</b>：当配置为 {@link ElasticsearchConfigurationHybrid} 时，结合向量检索和全文检索</li>
     *   <li><b>向量检索（默认）</b>：将查询文本向量化后进行 KNN 相似度搜索</li>
     * </ul>
     * <p>
     * 在向量检索模式下，检索结果还会进行关联内容扩展：
     * <ul>
     *   <li>兄弟分段扩展：根据 brotherChunkId 检索同一父分段下的其他兄弟分段，补全上下文</li>
     *   <li>父分段替换：根据 parentChunkId 从 Redis 中读取父分段的完整文本，替换子分段以获得更完整的语义</li>
     * </ul>
     *
     * @param query 查询对象，包含待检索的文本内容
     * @return 检索到的内容列表，包含原始检索结果及扩展的关联内容
     */
    @Override
    public List<Content> retrieve(final Query query) {
        // 将查询文本转换为向量
        Embedding referenceEmbedding = embeddingModel.embed(query.text()).content();
        // 构建向量搜索请求，设置查询向量、最大返回数量、最低相似度分数和过滤条件
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(referenceEmbedding) // 查询向量
                .maxResults(maxResults) // 检索结果返回最大条数
                .minScore(minScore) // 检索最低阈值分数
                .filter(filter) // 检索时候过滤条件
                .build();

        List<Content> searchContents;
        // 全文检索模式：直接执行全文搜索并返回结果
        if (configuration instanceof ElasticsearchConfigurationFullText) {
            log.debug("Using a full text search query");
            searchContents = doFullTextQuery(query);
        } else if (configuration instanceof ElasticsearchConfigurationHybrid) {
            // 混合检索模式：结合向量检索和全文检索
            searchContents = mapResultsToContentList(this.hybridSearch(request, query.text()));
        } else {
            searchContents = mapResultsToContentList(this.search(request));
        }

        List<Content> finalContents = proccessParentAndBrotherContent(searchContents);

        return finalContents;
    }

    @NotNull
    private List<Content> proccessParentAndBrotherContent(List<Content> searchContents) {
        EmbeddingSearchRequest request;
        // 去重并按文本内容排序
        searchContents = searchContents.stream().distinct().sorted(Comparator.comparing(content -> content.textSegment().text())).toList();
        List<Content> finalContents = new ArrayList<>(searchContents);

        // 兄弟分段缓存和父分段缓存，避免重复查询
        Map<String, List<Content>> parentDocMap = new HashMap<>();
        Map<String, List<Content>> brotherDocMap = new HashMap<>();

        Iterator<Content> iterator = searchContents.iterator();

        for (; iterator.hasNext(); ) {
            Content content = iterator.next();
            // 兄弟分段扩展：检索具有相同 brotherChunkId 的其他兄弟分段
            String brotherChunkId = content.textSegment().metadata().getString(BROTHER_CHUNK_ID);
            if (brotherChunkId != null) {
                List<Content> cachedBrotherDocs = brotherDocMap.get(brotherChunkId);
                if (cachedBrotherDocs != null) {
                    // 命中缓存，直接使用已检索的兄弟分段
                    finalContents.addAll(cachedBrotherDocs);
                } else {
                    // 未命中缓存，按 brotherChunkId 过滤检索兄弟分段
                    // 兄弟分段扩展必须沿用主检索的 ACL，不能因扩展查询绕过文档权限。
                    Filter brotherFilter = metadataKey(BROTHER_CHUNK_ID).isEqualTo(brotherChunkId);
                    if (filter != null) {
                        brotherFilter = brotherFilter.and(filter);
                    }
                    request = EmbeddingSearchRequest.builder()
                            .filter(brotherFilter)
                            .build();
                    List<Content> brotherDocs = mapResultsToContentList(this.search(request));
                    brotherDocMap.put(brotherChunkId, brotherDocs);
                    finalContents.addAll(brotherDocs);
                }
            }

            // 父分段替换：用父分段的完整文本替换子分段，获取更完整的语义
            String parentChunkId = content.textSegment().metadata().getString(PARENT_CHUNK_ID);
            if (parentChunkId != null) {
                List<Content> cachedParentDocs = parentDocMap.get(parentChunkId);
                if (cachedParentDocs != null) {
                    // 如果已经缓存中有过这个父分段了，说明已经用过了，这里就不用再加了，避免重复
                    finalContents.remove(content);
                } else if (documentSegmentService != null) {
                    // 读取 parentChunk 的文本内容
                    String segmentText = documentSegmentService.getTextByChunkId(parentChunkId);
                    if (segmentText != null) {
                        // 用父分段文本构造新的 Content，替换当前的子分段内容
                        TextSegment parentSegment = TextSegment.from(segmentText, content.textSegment().metadata());
                        Content parentContent = Content.from(parentSegment, content.metadata());
                        List<Content> parentDocs = List.of(parentContent);
                        parentDocMap.put(parentChunkId, parentDocs);
                        finalContents.remove(content);
                        finalContents.addAll(parentDocs);
                    } else {
                        log.warn("parentChunk not found in Redis, chunkId: {}", parentChunkId);
                        finalContents.remove(content);
                    }
                }
            }
        }

        finalContents = finalContents.stream().sorted(new Comparator<Content>() {
            @Override
            public int compare(Content content1, Content content2) {
                return Double.compare((double) content2.metadata().get(ContentMetadata.SCORE), (double) content1.metadata().get(ContentMetadata.SCORE));
            }
        }).collect(Collectors.toList());
        return finalContents;
    }

    /**
     * 执行全文检索查询。默认的全文搜索不支持filter，所以需要定制
     * <p>
     * 使用 bool 查询对 text 做全文匹配，并强制以 metadata.docId terms 条件过滤授权文档。
     * 缺少可识别的 ACL 文档 ID 时直接返回空结果，确保权限判断失败关闭。
     * 查询结果转换为 Content 列表，携带 SCORE 和 EMBEDDING_ID 元数据。
     *
     * @param query 查询对象，包含检索文本
     * @return 带元数据的 Content 列表
     */
    @NotNull
    private List<Content> doFullTextQuery(Query query) {
        try {
            // 全文查询只接受 docId ACL 过滤；缺少可识别过滤时默认返回空结果。
            List<Object> accessibleDocIds = extractFilterValues(filter, DOC_ID);
            if (accessibleDocIds.isEmpty()) {
                return List.of();
            }

            SearchResponse<Document> response = client.search(
                    s -> s.index(indexName)
                            .query(q -> q.bool(b -> b
                                    .must(m -> m.match(mm -> mm.field("text").query(query.text())))
                                    .filter(f -> f.terms(t -> t
                                            .field("metadata.docId")
                                            .terms(tv -> tv.value(accessibleDocIds.stream()
                                                    .map(this::toFieldValue)
                                                    .toList())))))),
                    Document.class);

            // 将 ES 响应转换为 TextSegment 列表
            List<TextSegment> results = toTextList(response);
            // 将 TextSegment 转换为 Content，携带 SCORE 和 EMBEDDING_ID 元数据
            return results.stream()
                    .map(t -> Content.from(
                            t,
                            Map.of(
                                    ContentMetadata.SCORE, t.metadata().getDouble(ContentMetadata.SCORE.name()),
                                    ContentMetadata.EMBEDDING_ID,
                                    t.metadata().getString(ContentMetadata.EMBEDDING_ID.name()))))
                    .toList();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private List<Content> mapResultsToContentList(EmbeddingSearchResult<TextSegment> searchResult) {
        List<Content> result = searchResult.matches().stream()
                .filter(f -> f.score() > minScore)
                .map(m -> Content.from(
                        m.embedded(),
                        Map.of(
                                ContentMetadata.SCORE, m.score(),
                                ContentMetadata.EMBEDDING_ID, m.embeddingId())))
                .toList();
        log.debug("Found [{}] relevant documents in Elasticsearch index [{}].", result.size(), indexName);
        return result;
    }

    /**
     * 从 Filter 树中提取指定元数据键的等值或集合匹配值。
     * 支持 And/Or 组合；ACL 使用 docId 的 IsIn 条件。
     *
     * @param filter LangChain4j 元数据过滤树
     * @param key 需要提取的元数据键
     * @return 可用于 ES terms 查询的过滤值
     */
    private List<Object> extractFilterValues(Filter filter, String key) {
        List<Object> values = new ArrayList<>();
        collectFilterValues(filter, key, values);
        return values;
    }

    /**
     * 递归收集指定元数据键的过滤值。
     *
     * @param filter 当前过滤节点
     * @param key 需要匹配的元数据键
     * @param values 收集结果
     */
    private void collectFilterValues(Filter filter, String key, List<Object> values) {
        if (filter == null) {
            return;
        }
        if (filter instanceof IsEqualTo isEqualTo) {
            if (key.equals(isEqualTo.key()) && isEqualTo.comparisonValue() != null) {
                values.add(isEqualTo.comparisonValue());
            }
        } else if (filter instanceof IsIn isIn) {
            if (key.equals(isIn.key())) {
                values.addAll(isIn.comparisonValues());
            }
        } else if (filter instanceof And and) {
            collectFilterValues(and.left(), key, values);
            collectFilterValues(and.right(), key, values);
        } else if (filter instanceof Or or) {
            collectFilterValues(or.left(), key, values);
            collectFilterValues(or.right(), key, values);
        }
    }

    /**
     * 将 ACL 文档 ID 转为 ES terms 查询值，兼容 MyBatis 返回的 Long 与字符串元数据。
     *
     * @param value ACL 过滤值
     * @return Elasticsearch 字段值
     */
    private co.elastic.clients.elasticsearch._types.FieldValue toFieldValue(Object value) {
        if (value instanceof Number number) {
            return co.elastic.clients.elasticsearch._types.FieldValue.of(number.longValue());
        }
        return co.elastic.clients.elasticsearch._types.FieldValue.of(String.valueOf(value));
    }

    public static KnowNexusElasticsearchContentRetriever.Builder builder() {
        return new KnowNexusElasticsearchContentRetriever.Builder();
    }

    public static class Builder {

        private RestClient restClient;
        private String indexName = "default";
        private ElasticsearchConfiguration configuration =
                ElasticsearchConfigurationKnn.builder().build();
        private EmbeddingModel embeddingModel;
        private int maxResults;
        private double minScore;
        private Filter filter;
        private DocumentSegmentService documentSegmentService;
        private SseEmitter emitter;


        /**
         * @param restClient Elasticsearch RestClient.
         * @return builder
         */
        public KnowNexusElasticsearchContentRetriever.Builder restClient(RestClient restClient) {
            this.restClient = restClient;
            return this;
        }

        /**
         * @param indexName Elasticsearch index name (optional). Default value: "default".
         * @return builder
         */
        public KnowNexusElasticsearchContentRetriever.Builder indexName(String indexName) {
            this.indexName = indexName;
            return this;
        }

        /**
         * @param configuration the configuration to use
         * @return builder
         */
        public KnowNexusElasticsearchContentRetriever.Builder configuration(ElasticsearchConfiguration configuration) {
            this.configuration = configuration;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever.Builder embeddingModel(EmbeddingModel embeddingModel) {
            this.embeddingModel = embeddingModel;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever.Builder maxResults(int maxResults) {
            this.maxResults = maxResults;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever.Builder minScore(double minScore) {
            this.minScore = minScore;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever.Builder filter(Filter filter) {
            this.filter = filter;
            return this;
        }


        public KnowNexusElasticsearchContentRetriever.Builder knowledgeSegmentService(DocumentSegmentService documentSegmentService) {
            this.documentSegmentService = documentSegmentService;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever.Builder emitter(SseEmitter emitter) {
            this.emitter = emitter;
            return this;
        }

        public KnowNexusElasticsearchContentRetriever build() {
            return new KnowNexusElasticsearchContentRetriever(
                    configuration, restClient, indexName, embeddingModel, maxResults, minScore, filter, documentSegmentService, emitter);
        }
    }
}
