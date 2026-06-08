package com.example.agent.multiagent;

import com.example.agent.agent.AgentPlan;
import com.example.agent.agent.AgentReflection;
import com.example.agent.dto.KnowledgeHit;

import java.util.List;

/**
 * 多 Agent 协作共享上下文（黑板）。
 */
public class AgentContext {

    private final String userMessage;
    private final String conversationId;
    private final boolean toolTask;
    private final boolean policyQuestion;
    private final List<KnowledgeHit> knowledgeHits;
    private final String knowledgeBlock;
    private final String priorMemory;

    private AgentPlan plan;
    private String workingMemory;
    private String lastResponse;
    private AgentReflection lastReflection;
    private int iteration;

    public AgentContext(String userMessage,
                        String conversationId,
                        boolean toolTask,
                        boolean policyQuestion,
                        List<KnowledgeHit> knowledgeHits,
                        String knowledgeBlock,
                        String priorMemory) {
        this.userMessage = userMessage;
        this.conversationId = conversationId;
        this.toolTask = toolTask;
        this.policyQuestion = policyQuestion;
        this.knowledgeHits = knowledgeHits;
        this.knowledgeBlock = knowledgeBlock;
        this.priorMemory = priorMemory;
    }

    public String userMessage() {
        return userMessage;
    }

    public String conversationId() {
        return conversationId;
    }

    public boolean toolTask() {
        return toolTask;
    }

    public boolean policyQuestion() {
        return policyQuestion;
    }

    public List<KnowledgeHit> knowledgeHits() {
        return knowledgeHits;
    }

    public String knowledgeBlock() {
        return knowledgeBlock;
    }

    public String priorMemory() {
        return priorMemory;
    }

    public AgentPlan plan() {
        return plan;
    }

    public void setPlan(AgentPlan plan) {
        this.plan = plan;
    }

    public String workingMemory() {
        return workingMemory;
    }

    public void setWorkingMemory(String workingMemory) {
        this.workingMemory = workingMemory;
    }

    public String lastResponse() {
        return lastResponse;
    }

    public void setLastResponse(String lastResponse) {
        this.lastResponse = lastResponse;
    }

    public AgentReflection lastReflection() {
        return lastReflection;
    }

    public void setLastReflection(AgentReflection lastReflection) {
        this.lastReflection = lastReflection;
    }

    public int iteration() {
        return iteration;
    }

    public void setIteration(int iteration) {
        this.iteration = iteration;
    }
}
