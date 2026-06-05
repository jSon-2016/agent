package com.example.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RagEvalCaseResult {
    private String id;
    private String question;
    private boolean hit;
    private String topContent;
}
