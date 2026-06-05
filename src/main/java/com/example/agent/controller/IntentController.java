package com.example.agent.controller;

import com.example.agent.dto.IntentClassifyRequest;
import com.example.agent.dto.IntentClassifyResponse;
import com.example.agent.intent.IntentClassificationResult;
import com.example.agent.service.ChatIntentDetector;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 意图分类试跑（ADMIN）：FAQ vs TOOL，不触发完整对话。
 */
@RestController
@RequestMapping("/api/agent/intent")
public class IntentController {

    private final ChatIntentDetector chatIntentDetector;

    public IntentController(ChatIntentDetector chatIntentDetector) {
        this.chatIntentDetector = chatIntentDetector;
    }

    @PostMapping("/classify")
    @PreAuthorize("hasRole('ADMIN')")
    public IntentClassifyResponse classify(@RequestBody IntentClassifyRequest request) {
        String message = request != null ? request.getMessage() : null;
        if (!StringUtils.hasText(message)) {
            return IntentClassifyResponse.from(IntentClassificationResult.blank());
        }
        return IntentClassifyResponse.from(chatIntentDetector.classifyDetailed(message.trim()));
    }
}
