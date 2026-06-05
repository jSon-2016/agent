package com.example.agent.dto;

import lombok.Data;

@Data
public class LoginRequest {
    private String userId;
    private String password;
    /** 客户端设备 ID（前端生成 UUID，用于多设备会话） */
    private String deviceId;
    /** 设备展示名，如 Web-Chrome */
    private String deviceName;
}
