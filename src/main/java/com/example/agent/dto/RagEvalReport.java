package com.example.agent.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class RagEvalReport {
    private int code = 200;
    private boolean vectorAvailable;
    /** vector 不可用时的原因（如 Invalid endpoint） */
    private String vectorUnavailableReason;
    private List<RagEvalModeSummary> modes = new ArrayList<>();

    @Data
    public static class RagEvalModeSummary {
        private String mode;
        private int total;
        private int hits;
        private double hitRate;
        private List<RagEvalCaseResult> cases = new ArrayList<>();
    }
}
