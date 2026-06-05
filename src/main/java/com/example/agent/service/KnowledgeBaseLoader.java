package com.example.agent.service;

import com.example.agent.config.KnowledgeBaseProperties;
import com.example.agent.vector.DashVectorKnowledgeService;
import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 知识库文件加载器。
 * <p>
 * 从配置的 TXT 或 Excel 路径加载「关键词|内容」条目，支持按需重载；
 * 加载完成后清空 RAG 缓存并触发 DashVector 重新索引。
 * </p>
 */
@Component
public class KnowledgeBaseLoader {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseLoader.class);

    /** 知识库路径等配置 */
    private final KnowledgeBaseProperties properties;
    /** Spring 资源加载器 */
    private final ResourceLoader resourceLoader;
    /** DashVector 索引服务 */
    private final DashVectorKnowledgeService dashVectorKnowledgeService;
    /** 相似问题缓存（重载时需 evict RAG） */
    private final RepeatedQuestionCacheService questionCacheService;
    /** 内存中的知识库条目列表（volatile 保证可见性） */
    private volatile List<KnowledgeEntry> entries = List.of();

    /**
     * 构造加载器并在启动时执行首次 reload。
     *
     * @param properties                  知识库配置
     * @param resourceLoader              资源加载器
     * @param dashVectorKnowledgeService  向量索引服务
     * @param questionCacheService        相似问题缓存
     */
    public KnowledgeBaseLoader(KnowledgeBaseProperties properties,
                               ResourceLoader resourceLoader,
                               DashVectorKnowledgeService dashVectorKnowledgeService,
                               RepeatedQuestionCacheService questionCacheService) {
        this.properties = properties;
        this.resourceLoader = resourceLoader;
        this.dashVectorKnowledgeService = dashVectorKnowledgeService;
        this.questionCacheService = questionCacheService;
        reload();
    }

    /**
     * 获取当前知识库条目；若配置为检索时重载则先 reload。
     *
     * @return 不可变条目列表
     */
    public List<KnowledgeEntry> getEntries() {
        if (properties.isReloadOnSearch()) {
            reload();
        }
        return entries;
    }

    /**
     * 从配置路径重新加载知识库，并同步向量索引与缓存。
     */
    public synchronized void reload() {
        String path = properties.getPath();
        try {
            Resource resource = resourceLoader.getResource(path);
            if (!resource.exists()) {
                log.warn("知识库文件不存在: {}，使用空知识库", path);
                entries = List.of();
                return;
            }
            String filename = resource.getFilename() != null ? resource.getFilename().toLowerCase(Locale.ROOT) : "";
            List<KnowledgeEntry> loaded;
            try (InputStream in = resource.getInputStream()) {
                if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) {
                    loaded = loadExcel(in);
                } else {
                    loaded = loadTxt(in);
                }
            }
            entries = List.copyOf(loaded);
            questionCacheService.evictRag();
            dashVectorKnowledgeService.reindex(entries);
            log.info("知识库已加载: path={}, 条数={}", path, entries.size());
        } catch (Exception e) {
            log.error("知识库加载失败: path={}", path, e);
            entries = List.of();
        }
    }

    /**
     * 从 TXT 流解析知识库：每行「关键词|内容」或 Tab 分隔，# 开头为注释。
     *
     * @param in 输入流
     * @return 解析后的条目列表
     * @throws Exception 读取异常
     */
    private List<KnowledgeEntry> loadTxt(InputStream in) throws Exception {
        List<KnowledgeEntry> list = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (!StringUtils.hasText(line) || line.startsWith("#")) {
                    continue;
                }
                String keyword;
                String content;
                if (line.contains("|")) {
                    int idx = line.indexOf('|');
                    keyword = line.substring(0, idx).trim();
                    content = line.substring(idx + 1).trim();
                } else if (line.contains("\t")) {
                    int idx = line.indexOf('\t');
                    keyword = line.substring(0, idx).trim();
                    content = line.substring(idx + 1).trim();
                } else {
                    log.warn("知识库第 {} 行格式无效，需使用「关键词|内容」: {}", lineNo, line);
                    continue;
                }
                if (StringUtils.hasText(keyword) && StringUtils.hasText(content)) {
                    list.add(new KnowledgeEntry(keyword, content));
                }
            }
        }
        return list;
    }

    /**
     * 从 Excel 首 sheet 解析：A 列关键词，B 列内容，首行可为表头。
     *
     * @param in 输入流
     * @return 解析后的条目列表
     * @throws Exception 读取异常
     */
    private List<KnowledgeEntry> loadExcel(InputStream in) throws Exception {
        List<KnowledgeEntry> list = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                if (row == null) {
                    continue;
                }
                String keyword = cellString(row.getCell(0));
                String content = cellString(row.getCell(1));
                if (!StringUtils.hasText(keyword) || !StringUtils.hasText(content)) {
                    continue;
                }
                // 跳过表头行
                if (row.getRowNum() == 0 && isHeaderRow(keyword, content)) {
                    continue;
                }
                list.add(new KnowledgeEntry(keyword.trim(), content.trim()));
            }
        }
        return list;
    }

    /**
     * 判断是否为表头行（关键词/内容列标题）。
     *
     * @param keyword 第一列文本
     * @param content 第二列文本
     * @return 是表头则 true
     */
    private boolean isHeaderRow(String keyword, String content) {
        String k = keyword.trim();
        String c = content.trim();
        return (k.contains("关键词") || k.contains("标题") || k.equalsIgnoreCase("keyword"))
                && (c.contains("内容") || c.equalsIgnoreCase("content"));
    }

    /**
     * 将 Excel 单元格转为字符串（兼容数值、日期、公式等类型）。
     *
     * @param cell 单元格
     * @return 字符串值，空单元格返回空串
     */
    private String cellString(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toString()
                    : new DataFormatter().formatCellValue(cell);
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> new DataFormatter().formatCellValue(cell);
            default -> "";
        };
    }
}
