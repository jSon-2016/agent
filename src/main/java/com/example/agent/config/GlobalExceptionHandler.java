package com.example.agent.config;

import com.example.agent.auth.InvalidRefreshTokenException;
import com.example.agent.auth.RefreshTokenReuseException;
import com.example.agent.dto.AgentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器。
 * <p>
 * 统一捕获并转换控制器层抛出的异常，返回标准化的 {@link AgentResponse} 响应体。
 * </p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理访问拒绝异常（权限不足）。
     * <p>
     * 将 Spring Security 的 {@link AccessDeniedException} 转为 HTTP 403 响应，
     * 响应体中携带异常消息作为提示信息。
     * </p>
     *
     * @param ex 访问拒绝异常
     * @return 包含错误提示的成功格式响应（code=200，data 为异常消息）
     */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public AgentResponse handleAccessDenied(AccessDeniedException ex) {
        return AgentResponse.success(ex.getMessage());
    }

    @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public AgentResponse handleAuth(AuthenticationException ex) {
        return AgentResponse.success(ex.getMessage() != null ? ex.getMessage() : "认证失败");
    }

    @ExceptionHandler({InvalidRefreshTokenException.class, RefreshTokenReuseException.class})
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public AgentResponse handleInvalidRefreshToken(RuntimeException ex) {
        return AgentResponse.success(ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public AgentResponse handleBadRequest(IllegalArgumentException ex) {
        return AgentResponse.success(ex.getMessage());
    }
}
