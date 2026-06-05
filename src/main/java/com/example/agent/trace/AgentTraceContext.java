package com.example.agent.trace;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 单次对话运行的 ThreadLocal 追踪上下文。
 */
public final class AgentTraceContext {

    private static final ThreadLocal<Run> CURRENT = new ThreadLocal<>();

    private AgentTraceContext() {
    }

    public static Run begin(String conversationId, String userId, boolean thinkMode, String userMessage) {
        Run run = new Run(
                UUID.randomUUID().toString().replace("-", ""),
                conversationId,
                userId,
                thinkMode,
                userMessage,
                Instant.now()
        );
        CURRENT.set(run);
        return run;
    }

    public static Run current() {
        return CURRENT.get();
    }

    public static void setIteration(int iteration) {
        Run run = CURRENT.get();
        if (run != null) {
            run.iteration = iteration;
        }
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static final class Run {
        public final String traceId;
        public final String conversationId;
        public final String userId;
        public final boolean thinkMode;
        public final String userMessage;
        public final Instant startedAt;
        public int iteration;
        public final List<Map<String, Object>> langfuseBatch = new ArrayList<>();

        Run(String traceId, String conversationId, String userId, boolean thinkMode,
            String userMessage, Instant startedAt) {
            this.traceId = traceId;
            this.conversationId = conversationId;
            this.userId = userId;
            this.thinkMode = thinkMode;
            this.userMessage = userMessage;
            this.startedAt = startedAt;
        }
    }
}
