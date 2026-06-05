package com.example.agent.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 用户数据访问接口。
 * <p>
 * 提供用户实体的 CRUD 及按业务用户 ID 查询能力，用于认证与权限校验。
 * </p>
 */
public interface UserRepository extends JpaRepository<com.example.agent.entity.User, Long> {

    /**
     * 根据业务用户 ID 查询用户。
     * <p>
     * 认证过滤器及权限 Advisor 加载用户角色时使用。
     * </p>
     *
     * @param userId 业务用户 ID
     * @return 匹配的用户，不存在时为空 Optional
     */
    Optional<com.example.agent.entity.User> findByUserId(String userId);
}
