package com.example.agent.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全上下文工具类。
 * <p>
 * 提供从 Spring Security {@link SecurityContextHolder} 读取
 * 当前用户 ID 及角色校验的静态方法，供 Controller、Service、Tool 层复用。
 * </p>
 */
public final class SecurityUtils {

    /** 私有构造，禁止实例化工具类 */
    private SecurityUtils() {
    }

    /**
     * 获取当前已认证用户的 userId。
     * <p>
     * 未登录、匿名认证或未设置 Authentication 时返回 {@code null}。
     * userId 对应 {@link AgentUserDetails#getUsername()}。
     * </p>
     *
     * @return 当前用户 ID，未认证时为 null
     */
    public static String getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return auth.getName();
    }

    /**
     * 判断当前用户是否拥有指定角色之一。
     * <p>
     * 角色名可带或不带 {@code ROLE_} 前缀，内部会自动补全后比对。
     * </p>
     *
     * @param roles 待检查的角色名数组，如 {@code "ADMIN"}、{@code "ROLE_VIP"}
     * @return 拥有任一角色返回 true，否则 false
     */
    public static boolean hasAnyRole(String... roles) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (String role : roles) {
            // 统一补全 ROLE_ 前缀后再与 authorities 比对
            String authority = role.startsWith("ROLE_") ? role : "ROLE_" + role;
            if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(authority))) {
                return true;
            }
        }
        return false;
    }
}
