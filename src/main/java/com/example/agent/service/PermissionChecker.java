package com.example.agent.service;

import com.example.agent.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 权限检查门面组件。
 * <p>
 * 供 Agent 工具或控制器调用，统一抛出未登录或无权限的运行时异常，
 * 避免各调用方重复编写校验逻辑。
 * </p>
 */
@Component
public class PermissionChecker {

    /** 底层权限服务 */
    @Autowired
    private PermissionService permissionService;

    /**
     * 要求当前请求已登录，否则抛出异常。
     *
     * @throws RuntimeException 未登录时
     */
    public void requireLoggedIn() {
        if (SecurityUtils.getCurrentUserId() == null) {
            throw new RuntimeException("未登录，请先提供用户身份。");
        }
    }

    /**
     * 要求当前用户拥有指定操作权限。
     *
     * @param operation 操作标识
     * @throws RuntimeException 未登录或无权限时
     */
    public void requirePermission(String operation) {
        requireLoggedIn();
        if (!permissionService.hasPermission(operation)) {
            if ("createWorkOrder".equals(operation)) {
                throw new RuntimeException("当前用户无权创建工单，需要VIP或管理员角色。");
            }
            throw new RuntimeException("当前用户无权执行操作：" + operation);
        }
    }
}
