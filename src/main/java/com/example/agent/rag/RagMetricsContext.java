package com.example.agent.rag;

/**
 * 单次请求内 RAG 统计上下文（ThreadLocal）。
 */
public final class RagMetricsContext {

    private static final ThreadLocal<RagRetrievalSource> SOURCE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> SKIP = new ThreadLocal<>();

    private RagMetricsContext() {
    }

    public static void setSource(RagRetrievalSource source) {
        SOURCE.set(source);
    }

    public static RagRetrievalSource currentSource() {
        RagRetrievalSource source = SOURCE.get();
        return source != null ? source : RagRetrievalSource.CHAT;
    }

    public static void skip() {
        SKIP.set(Boolean.TRUE);
    }

    public static boolean shouldSkip() {
        return Boolean.TRUE.equals(SKIP.get());
    }

    public static void runWith(RagRetrievalSource source, Runnable action) {
        SOURCE.set(source);
        try {
            action.run();
        } finally {
            SOURCE.remove();
        }
    }

    public static <T> T callWith(RagRetrievalSource source, java.util.function.Supplier<T> action) {
        SOURCE.set(source);
        try {
            return action.get();
        } finally {
            SOURCE.remove();
        }
    }

    public static void clear() {
        SOURCE.remove();
        SKIP.remove();
    }
}
