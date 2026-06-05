package com.example.agent.integration;

import java.util.concurrent.TimeUnit;

/**
 * 集成测试是否可启动 Testcontainers（避免 Windows 上 Docker 路径检测抛 InvalidPathException）。
 */
public final class DockerConditions {

    private DockerConditions() {
    }

    /**
     * JUnit {@code @EnabledIf} 入口：{@code INTEGRATION_TEST_DOCKER=true|false} 可强制开关。
     */
    public static boolean isDockerAvailable() {
        String override = System.getenv("INTEGRATION_TEST_DOCKER");
        if ("true".equalsIgnoreCase(override)) {
            return true;
        }
        if ("false".equalsIgnoreCase(override)) {
            return false;
        }
        return probeDockerCli();
    }

    private static boolean probeDockerCli() {
        try {
            Process process = new ProcessBuilder("docker", "version", "--format", "{{.Server.Version}}")
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(8, TimeUnit.SECONDS);
            return finished && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
