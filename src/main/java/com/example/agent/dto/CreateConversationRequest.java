package com.example.agent.dto;

import lombok.Data;

@Data
public class CreateConversationRequest {
    /** 可选会话标题，缺省为「新会话」 */
    private String title;
}
