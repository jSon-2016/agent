package com.example.agent.multiagent;

import com.example.agent.agent.AgentPlan;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiAgentMemoryHelperTest {

    @Test
    void buildInitialMemory_includesPlanAndKnowledge() {
        AgentPlan plan = new AgentPlan("回答退货政策", List.of("检索知识库"), "与原文一致");
        String memory = MultiAgentMemoryHelper.buildInitialMemory(
                "历史摘要", plan, "- 7天无理由", false);
        assertTrue(memory.contains("历史摘要"));
        assertTrue(memory.contains("7天无理由"));
        assertTrue(memory.contains("回答退货政策"));
    }

    @Test
    void appendSection_addsTitle() {
        String result = MultiAgentMemoryHelper.appendSection("base", "执行结果", "ok");
        assertEquals("base\n\n【执行结果】\nok", result);
    }
}
