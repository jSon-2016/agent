package com.example.agent.vector;

import com.aliyun.dashvector.DashVectorClient;
import com.aliyun.dashvector.DashVectorCollection;
import com.aliyun.dashvector.models.CollectionMeta;
import com.aliyun.dashvector.models.CollectionStats;
import com.aliyun.dashvector.models.Doc;
import com.aliyun.dashvector.models.Vector;
import com.aliyun.dashvector.models.requests.CreateCollectionRequest;
import com.aliyun.dashvector.models.requests.QueryDocRequest;
import com.aliyun.dashvector.models.requests.UpsertDocRequest;
import com.aliyun.dashvector.models.responses.Response;
import com.aliyun.dashvector.proto.CollectionInfo;
import com.example.agent.config.DashVectorProperties;
import com.example.agent.dto.KnowledgeHit;
import com.example.agent.service.KnowledgeEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * DashVector 向量知识库服务。
 * 向量也叫矢量，在数学中，有大小和方向的量，比较形象的是箭头
 * <p>
 * 将 {@link KnowledgeEntry} 嵌入后写入阿里云 DashVector Collection，
 * 并通过余弦相似度检索返回 {@link KnowledgeHit}；Collection 不存在时自动创建。
 * </p>
 */
@Service
public class DashVectorKnowledgeService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(DashVectorKnowledgeService.class);

    /** DashVector 客户端工厂 */
    private final DashVectorClientFactory clientFactory;
    /** DashVector 配置（Collection 名、维度、TopK 等） */
    private final DashVectorProperties properties;
    /** Spring AI 嵌入模型 */
    private final EmbeddingModel embeddingModel;
    /** 当前 Collection 句柄（懒加载） */
    private volatile DashVectorCollection collection;
    /** Collection 是否已就绪 */
    private volatile boolean collectionReady;

    /**
     * 构造向量知识库服务。
     *
     * @param clientFactory   客户端工厂
     * @param properties      DashVector 配置
     * @param embeddingModel  嵌入模型
     */
    public DashVectorKnowledgeService(DashVectorClientFactory clientFactory,
                                      DashVectorProperties properties,
                                      EmbeddingModel embeddingModel) {
        this.clientFactory = clientFactory;
        this.properties = properties;
        this.embeddingModel = embeddingModel;
    }

    /**
     * 判断 DashVector 客户端是否可用（已配置且已初始化）。
     *
     * @return 可用返回 true
     */
    public boolean isAvailable() {
        return clientFactory.isAvailable();
    }

    /** DashVector 不可用原因（client 为 null 时） */
    public String getUnavailableReason() {
        return clientFactory.getUnavailableReason();
    }

    /**
     * 获取底层 DashVector 客户端，不可用时返回 null。
     *
     * @return 客户端实例或 null
     */
    private DashVectorClient client() {
        return clientFactory.getClient().orElse(null);
    }

    /**
     * 确保 Collection 存在：describe 校验通过后再绑定句柄，不存在则创建。
     */
    public synchronized void ensureCollection() {
        if (collectionReady && collection != null && isCollectionOperational(collection)) {
            return;
        }
        resetCollectionState();

        DashVectorClient dashVectorClient = client();
        if (dashVectorClient == null) {
            throw new IllegalStateException("DashVector client not available");
        }
        String name = properties.getCollectionName();

        DashVectorCollection bound = bindCollection(dashVectorClient, name);
        if (bound != null) {
            this.collection = bound;
            this.collectionReady = true;
            log.info("DashVector Collection 已就绪: {}", name);
            return;
        }

        createCollectionIfAbsent(dashVectorClient, name);
        bound = bindCollection(dashVectorClient, name);
        if (bound == null) {
            throw new IllegalStateException("DashVector Collection 创建后仍无法绑定: " + name);
        }
        this.collection = bound;
        this.collectionReady = true;
        log.info("DashVector Collection 已创建并就绪: {}", name);
    }

    private void resetCollectionState() {
        collectionReady = false;
        collection = null;
    }

    /**
     * 通过 describe + stats 确认 Collection 真实存在且可用。
     */
    private DashVectorCollection bindCollection(DashVectorClient dashVectorClient, String name) {
        Response<CollectionMeta> describe = dashVectorClient.describe(name);
        if (describe == null || !describe.isSuccess()) {
            log.debug("DashVector describe 未命中 Collection {}: {}",
                    name, describe != null ? describe.getMessage() : "null");
            return null;
        }
        DashVectorCollection col = dashVectorClient.get(name);
        if (!isCollectionOperational(col)) {
            log.debug("DashVector get Collection {} 不可用: {}",
                    name, col != null ? col.getMessage() : "null");
            return null;
        }
        return col;
    }

    private static boolean isCollectionOperational(DashVectorCollection col) {
        if (col == null || !Boolean.TRUE.equals(col.isSuccess())) {
            return false;
        }
        Response<CollectionStats> stats = col.stats();
        return stats != null && stats.isSuccess();
    }

    private void createCollectionIfAbsent(DashVectorClient dashVectorClient, String name) {
        CreateCollectionRequest request = CreateCollectionRequest.builder()
                .name(name)
                .dimension(properties.getDimension())
                .metric(CollectionInfo.Metric.cosine)
                .dataType(CollectionInfo.DataType.FLOAT)
                .build();
        Response<Void> created = dashVectorClient.create(request);
        if (created.isSuccess()) {
            log.info("已创建 DashVector Collection: {} (dimension={})", name, properties.getDimension());
            return;
        }
        String msg = created.getMessage() != null ? created.getMessage() : "";
        if (isCollectionAlreadyExists(msg)) {
            log.info("DashVector Collection 已存在: {}", name);
            return;
        }
        throw new IllegalStateException("创建 DashVector Collection 失败: " + msg);
    }

    private static boolean isCollectionAlreadyExists(String message) {
        if (!StringUtils.hasText(message)) {
            return false;
        }
        String lower = message.toLowerCase();
        return lower.contains("exist") || lower.contains("已存在") || message.contains("2049");
    }

    private static boolean isCollectionNotFound(String message) {
        if (!StringUtils.hasText(message)) {
            return false;
        }
        return message.contains("Not found collection") || message.contains("InexistentCollection");
    }

    /**
     * 全量重建向量索引：对每条知识库条目 embed 后 upsert 至 DashVector。
     *
     * @param entries 知识库条目列表
     */
    public void reindex(List<KnowledgeEntry> entries) {
        if (!isAvailable()) {
            return;
        }
        try {
            ensureCollection();
            if (entries.isEmpty()) {
                log.info("知识库为空，跳过 DashVector 索引");
                return;
            }
            int success = 0;
            for (KnowledgeEntry entry : entries) {
                String docId = docId(entry.keyword());
                // 关键词与正文拼接作为嵌入文本，提升检索召回
                String indexText = entry.keyword() + " " + entry.content();
                float[] vector = embeddingModel.embed(indexText);
                Doc doc = Doc.builder()
                        .id(docId)
                        .vector(toVector(vector))
                        .field("keyword", entry.keyword())
                        .field("content", entry.content())
                        .build();
                var response = collection.upsert(UpsertDocRequest.builder().doc(doc).build());
                if (!response.isSuccess() && isCollectionNotFound(response.getMessage())) {
                    log.warn("DashVector Collection 不可用，尝试重新绑定后重试: keyword={}", entry.keyword());
                    resetCollectionState();
                    ensureCollection();
                    response = collection.upsert(UpsertDocRequest.builder().doc(doc).build());
                }
                if (response.isSuccess()) {
                    success++;
                } else {
                    log.warn("DashVector 单条索引失败: keyword={}, msg={}", entry.keyword(), response.getMessage());
                }
            }
            log.info("DashVector 知识库索引完成: {}/{} 条", success, entries.size());
        } catch (Exception e) {
            log.error("DashVector 知识库索引异常", e);
        }
    }

    /**
     * 向量相似度检索：将问题 embed 后 query，按阈值过滤返回 KnowledgeHit。
     *
     * @param question 用户问题
     * @return 命中列表，失败或未配置时返回空列表
     */
    public List<KnowledgeHit> similaritySearch(String question) {
        if (!isAvailable() || !StringUtils.hasText(question)) {
            return List.of();
        }
        try {
            ensureCollection();
            float[] queryVector = embeddingModel.embed(question);
            QueryDocRequest request = QueryDocRequest.builder()
                    .vector(toVector(queryVector))
                    .topk(properties.getTopK())
                    .includeVector(false)
                    .build();
            Response<List<Doc>> response = collection.query(request);
            if (!response.isSuccess() || response.getOutput() == null) {
                return List.of();
            }
            List<Doc> docs = response.getOutput();
            double threshold = properties.getSimilarityThreshold();
            List<KnowledgeHit> hits = docs.stream()
                    .filter(doc -> DashVectorScoring.meetsThreshold(doc.getScore(), threshold))
                    .map(this::toHit)
                    .filter(hit -> StringUtils.hasText(hit.getContent()))
                    .collect(Collectors.toList());

            if (hits.isEmpty() && !docs.isEmpty()) {
                Doc top = docs.get(0);
                log.debug(
                        "DashVector 结果均被阈值过滤: top1 distance={}, similarity={}, threshold={}",
                        top.getScore(),
                        DashVectorScoring.toCosineSimilarity(top.getScore()),
                        threshold);
            }
            return hits;
        } catch (Exception e) {
            log.warn("DashVector 检索失败，将回退关键词匹配: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * 将 DashVector Doc 转为 KnowledgeHit DTO。
     *
     * @param doc 检索文档
     * @return 知识命中对象
     */
    private KnowledgeHit toHit(Doc doc) {
        Map<String, Object> fields = doc.getFields() != null ? doc.getFields() : Map.of();
        String keyword = stringField(fields.get("keyword"));
        String content = stringField(fields.get("content"));
        if (!StringUtils.hasText(content) && StringUtils.hasText(doc.getId())) {
            content = doc.getId();
        }
        return new KnowledgeHit(keyword, content);
    }

    /**
     * 安全将字段值转为字符串。
     *
     * @param value 字段值
     * @return 字符串，null 时返回空串
     */
    private static String stringField(Object value) {
        return value != null ? value.toString() : "";
    }

    /**
     * 由关键词生成稳定文档 ID。
     *
     * @param keyword 关键词
     * @return 文档 ID
     */
    private static String docId(String keyword) {
        return "kw-" + Integer.toHexString(keyword.hashCode());
    }

    /**
     * 将 float 数组转为 DashVector Vector 对象。
     *
     * @param values 嵌入向量
     * @return Vector 实例
     */
    private static Vector toVector(float[] values) {
        List<Float> list = new ArrayList<>(values.length);
        for (float v : values) {
            list.add(v);
        }
        return Vector.builder().value(list).build();
    }
}
