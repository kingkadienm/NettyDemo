package com.wangzs.nettydemo.config;

import com.wangzs.nettydemo.server.UnifiedNettyServer;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;


/**
 * 应用关闭监听器
 * 确保Netty服务端优雅关闭
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationShutdownListener {

    private final UnifiedNettyServer unifiedNettyServer;

    /**
     * 监听Spring容器关闭事件
     */
    @EventListener
    public void handleContextClosed(ContextClosedEvent event) {
        log.info("Spring context is closing, shutting down unified Netty server...");
        shutdownNettyServer();
    }

    /**
     * 在Bean销毁前关闭Netty服务端
     */
    @PreDestroy
    public void destroy() {
        log.info("Bean is being destroyed, shutting down unified Netty server...");
        shutdownNettyServer();
    }

    private void shutdownNettyServer() {
        try {
            if (unifiedNettyServer.isRunning()) {
                unifiedNettyServer.shutdown();
                log.info("Unified Netty server shutdown completed");
            }
        } catch (Exception e) {
            log.error("Error during unified Netty server shutdown", e);
        }
    }
}