package com.wangzs.nettydemo.server;

import com.wangzs.nettydemo.config.NettyConfig;
import com.wangzs.nettydemo.initializer.UnifiedChannelInitializer;
import com.wangzs.nettydemo.manager.ConnectionManager;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;

/**
 * Unified Netty server
 * Handles both TCP and WebSocket protocols on the same port
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tcp.unified-mode", havingValue = "true", matchIfMissing = true)
public class UnifiedNettyServer {

    private final NettyConfig nettyConfig;
    private final UnifiedChannelInitializer unifiedChannelInitializer;
    private final ConnectionManager connectionManager;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;
    private volatile boolean isRunning = false;

    /**
     * Start unified Netty server
     */
    @PostConstruct
    public void start() {
        new Thread(() -> {
            try {
                startServer();
            } catch (Exception e) {
                log.error("Failed to start unified Netty server", e);
            }
        }, "unified-netty-server-thread").start();
    }

    private void startServer() throws InterruptedException {
        // Create event loop groups
        bossGroup = new NioEventLoopGroup(nettyConfig.getBossThreads());
        workerGroup = new NioEventLoopGroup(nettyConfig.getWorkerThreads());

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .handler(new LoggingHandler(LogLevel.INFO))
                    .childHandler(unifiedChannelInitializer)
                    .option(ChannelOption.SO_BACKLOG, nettyConfig.getBacklog())
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.CONNECT_TIMEOUT_MILLIS, nettyConfig.getConnectTimeout());

            log.info("Starting unified Netty server (TCP + WebSocket) on {}:{}", 
                nettyConfig.getHost(), nettyConfig.getPort());

            // Bind port and start server
            ChannelFuture future = bootstrap.bind(new InetSocketAddress(nettyConfig.getHost(), nettyConfig.getPort()));
            future.addListener((ChannelFutureListener) channelFuture -> {
                if (channelFuture.isSuccess()) {
                    isRunning = true;
                    log.info("Unified Netty server started successfully on {}:{}", 
                        nettyConfig.getHost(), nettyConfig.getPort());
                    log.info("Protocols supported:");
                    log.info("  - TCP binary protocol: Connect directly to {}:{}", 
                        nettyConfig.getHost(), nettyConfig.getPort());
                    log.info("  - WebSocket protocol: ws://{}:{}/ws", 
                        nettyConfig.getHost(), nettyConfig.getPort());
                } else {
                    log.error("Failed to start unified Netty server", channelFuture.cause());
                }
            });

            serverChannel = future.sync().channel();

            // Wait for server channel to close
            serverChannel.closeFuture().sync();

        } finally {
            shutdown();
        }
    }

    /**
     * Gracefully shutdown server
     */
    @PreDestroy
    public void shutdown() {
        if (!isRunning) {
            return;
        }

        log.info("Shutting down unified Netty server...");
        isRunning = false;

        try {
            // Close all client connections
            connectionManager.closeAllConnections();

            // Close server channel
            if (serverChannel != null) {
                serverChannel.close().sync();
            }

            // Shutdown event loop groups gracefully
            if (workerGroup != null) {
                workerGroup.shutdownGracefully().sync();
            }
            if (bossGroup != null) {
                bossGroup.shutdownGracefully().sync();
            }

            log.info("Unified Netty server shut down successfully");

        } catch (InterruptedException e) {
            log.error("Error during unified server shutdown", e);
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Check if server is running
     */
    public boolean isRunning() {
        return isRunning && serverChannel != null && serverChannel.isActive();
    }

    /**
     * Get server status information
     */
    public String getServerStatus() {
        if (isRunning()) {
            return String.format("Unified Netty server is running on %s:%d (TCP + WebSocket), %s", 
                nettyConfig.getHost(), nettyConfig.getPort(), 
                connectionManager.getConnectionStats());
        } else {
            return "Unified Netty server is not running";
        }
    }

    /**
     * Get WebSocket URL for client connections
     */
    public String getWebSocketUrl() {
        return String.format("ws://%s:%d/ws", nettyConfig.getHost(), nettyConfig.getPort());
    }

    /**
     * Get TCP connection info
     */
    public String getTcpConnectionInfo() {
        return String.format("%s:%d", nettyConfig.getHost(), nettyConfig.getPort());
    }
}