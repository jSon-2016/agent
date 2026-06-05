package com.example.agent.aspect;

import com.example.agent.config.AgentTraceProperties;
import com.example.agent.service.AgentTraceService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * 拦截 {@link com.example.agent.tools.AgentTools} 的 Tool 调用并写入 trace。
 */
@Aspect
@Component
public class AgentToolsTraceAspect {

    private final AgentTraceProperties properties;
    private final AgentTraceService traceService;

    public AgentToolsTraceAspect(AgentTraceProperties properties, AgentTraceService traceService) {
        this.properties = properties;
        this.traceService = traceService;
    }

    @Around("execution(* com.example.agent.tools.AgentTools.*(..))")
    public Object traceTool(ProceedingJoinPoint pjp) throws Throwable {
        if (!properties.isEnabled()) {
            return pjp.proceed();
        }
        String toolName = pjp.getSignature().getName();
        Object[] args = pjp.getArgs();
        long start = System.currentTimeMillis();
        try {
            Object result = pjp.proceed();
            traceService.recordTool(toolName, args, result, System.currentTimeMillis() - start, null);
            return result;
        } catch (Throwable e) {
            traceService.recordTool(toolName, args, null, System.currentTimeMillis() - start, e);
            throw e;
        }
    }
}
