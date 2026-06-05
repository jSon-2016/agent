package com.example.agent.dto;

import com.example.agent.intent.IntentClassificationResult;
import com.example.agent.intent.IntentClassificationSource;
import lombok.Data;

@Data
public class IntentClassifyResponse {
    private int code = 200;
    private String intent;
    private String source;
    private boolean needsTools;
    private long durationMs;
    private String message;

    public static IntentClassifyResponse from(IntentClassificationResult result) {
        IntentClassifyResponse r = new IntentClassifyResponse();
        r.intent = result.intent().name();
        r.source = result.source().name();
        r.needsTools = result.needsTools();
        r.durationMs = result.durationMs();
        r.message = result.messagePreview();
        return r;
    }
}
