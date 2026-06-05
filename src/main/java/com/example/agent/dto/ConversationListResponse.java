package com.example.agent.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ConversationListResponse {
    private int code = 200;
    private List<ConversationSummary> conversations = new ArrayList<>();
}
