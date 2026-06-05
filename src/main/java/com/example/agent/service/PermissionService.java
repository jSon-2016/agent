package com.example.agent.service;

import com.example.agent.config.RedisCacheConfig;
import com.example.agent.repository.UserRepository;
import com.example.agent.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 用户权限校验服务。
 * <p>
 * 基于当前登录用户角色判断是否有权执行指定操作（如创建工单）；
 * 结果通过 Spring Cache 缓存至 Redis，减少数据库查询。
 * </p>
 */
@Service
public class PermissionService {

    /** 用户数据访问 */
    @Autowired
    private UserRepository userRepository;

    /**
     * 判断当前用户是否拥有指定操作权限。
     * <p>
     * 缓存键为「userId:operation」，仅在已登录时缓存。
     * </p>
     *
     * @param operation 操作标识，如 createWorkOrder
     * @return 有权限返回 true
     */
    @Cacheable(
            cacheNames = RedisCacheConfig.CACHE_USER_PERM,
            key = "T(com.example.agent.security.SecurityUtils).getCurrentUserId() + ':' + #operation",
            condition = "T(com.example.agent.security.SecurityUtils).getCurrentUserId() != null"
    )
    public boolean hasPermission(String operation) {
        String userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return false;
        }
        return userRepository.findByUserId(userId)
                .map(user -> switch (operation) {
                    // 创建工单仅 VIP 与 ADMIN 角色允许
                    case "createWorkOrder" -> Set.of("VIP", "ADMIN").contains(user.getRole());
                    default -> true;
                })
                .orElse(false);
    }
}
