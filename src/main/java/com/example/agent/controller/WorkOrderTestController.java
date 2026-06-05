package com.example.agent.controller;

import com.example.agent.dto.AgentResponse;
import com.example.agent.dto.WorkOrderRequest;
import com.example.agent.security.SecurityUtils;
import com.example.agent.service.WorkOrderSubmissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工单提交测试控制器。
 * <p>
 * 绕过 LLM 直接调用工单提交服务，用于验证工单创建与幂等逻辑是否正常。
 * 生产环境可按需禁用或限制访问。
 * </p>
 */
@RestController
@RequestMapping("/api/agent/workorder")
public class WorkOrderTestController {

    /** 工单提交服务，负责校验、发送 MQ 消息及幂等控制 */
    @Autowired
    private WorkOrderSubmissionService workOrderSubmissionService;

    /**
     * 直接提交工单（测试接口）。
     * <p>
     * 从 Security 上下文获取当前用户，强制写入 request.userId，
     * 随后调用 {@link WorkOrderSubmissionService#submit} 完成提交。
     * </p>
     *
     * @param request 工单请求，包含 orderId、reason 等字段
     * @return 包含提交结果描述的成功响应
     * @throws AccessDeniedException 未登录或 userId 不一致时抛出
     */
    @PostMapping("/test-send")
    public AgentResponse testSend(@RequestBody WorkOrderRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        if (!StringUtils.hasText(userId)) {
            throw new AccessDeniedException("未登录，请先 POST /api/auth/login 获取 JWT");
        }
        // 防止客户端伪造其他用户的 userId
        if (StringUtils.hasText(request.getUserId()) && !request.getUserId().equals(userId)) {
            throw new AccessDeniedException("请求体 userId 与当前登录用户不一致");
        }
        request.setUserId(userId);
        return AgentResponse.success(workOrderSubmissionService.submit(request));
    }
}
