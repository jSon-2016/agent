package com.example.agent.security;

import com.example.agent.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Agent 用户详情适配器。
 * <p>
 * 将业务实体 {@link User} 适配为 Spring Security {@link UserDetails}，
 * 提供角色权限、用户名（userId）等认证所需信息。
 * 密码由 {@link org.springframework.security.crypto.password.PasswordEncoder} 校验（JWT 登录）。
 * </p>
 */
public class AgentUserDetails implements UserDetails {

    /** 底层用户实体，包含 userId、role 等业务字段 */
    private final User user;

    /**
     * 构造用户详情对象。
     *
     * @param user 数据库用户实体
     */
    public AgentUserDetails(User user) {
        this.user = user;
    }

    /**
     * 获取原始用户实体。
     *
     * @return User 实体
     */
    public User getUser() {
        return user;
    }

    /**
     * 返回用户角色权限列表。
     * <p>将数据库 role 字段映射为 {@code ROLE_xxx} 格式的 GrantedAuthority。</p>
     *
     * @return 权限集合
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()));
    }

    /**
     * 返回 BCrypt 哈希密码，供 DaoAuthenticationProvider 校验。
     */
    @Override
    public String getPassword() {
        return user.getPassword();
    }

    /**
     * 返回用户名，此处即 userId。
     *
     * @return 用户唯一标识
     */
    @Override
    public String getUsername() {
        return user.getUserId();
    }

    /** {@inheritDoc} 账户始终未过期 */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /** {@inheritDoc} 账户始终未锁定 */
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /** {@inheritDoc} 凭证始终未过期 */
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** {@inheritDoc} 账户始终启用 */
    @Override
    public boolean isEnabled() {
        return true;
    }
}
