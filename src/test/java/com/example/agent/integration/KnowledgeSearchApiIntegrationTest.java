package com.example.agent.integration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 知识库检索 API 集成测试（全上下文 + Testcontainers MySQL）。
 */
@Tag("integration")
class KnowledgeSearchApiIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void search_keywordMode_returnsHits() throws Exception {
        mockMvc.perform(get("/api/agent/knowledge/search")
                        .param("q", "退货政策")
                        .param("mode", "keyword"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hits").isArray())
                .andExpect(jsonPath("$.hits[0].content").value(org.hamcrest.Matchers.containsString("7天无理由")));
    }

    @Test
    void search_withoutAuth_isPermitted() throws Exception {
        mockMvc.perform(get("/api/agent/knowledge/search").param("q", "发票"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("发票"));
    }
}
