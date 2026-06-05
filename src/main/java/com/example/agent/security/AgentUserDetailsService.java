package com.example.agent.security;

import com.example.agent.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Agent 用户详情加载服务。
 * <p>
 * 实现 Spring Security {@link UserDetailsService} 接口，
 * 根据 userId 从数据库查询用户并封装为 {@link AgentUserDetails}。
 * </p>
 */
@Service
public class AgentUserDetailsService implements UserDetailsService {

    /** 用户数据访问层，用于按 userId 查询 t_user 表 */
    private final UserRepository userRepository;

    /**
     * 构造用户详情服务。
     *
     * @param userRepository 用户仓储
     */
    public AgentUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * 根据 userId 加载用户详情。
     * <p>Spring Security 以 username 参数传递 userId（非登录名）。</p>
     *
     * @param userId 用户唯一标识
     * @return 封装了角色等信息的 UserDetails
     * @throws UsernameNotFoundException 用户不存在时抛出
     */
    @Override
    public UserDetails loadUserByUsername(String userId) throws UsernameNotFoundException {
        return userRepository.findByUserId(userId)
                .map(AgentUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在: " + userId));
    }
}
