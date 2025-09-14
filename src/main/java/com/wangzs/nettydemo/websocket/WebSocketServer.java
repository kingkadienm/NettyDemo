package com.wangzs.nettydemo.websocket;

import com.wangzs.nettydemo.config.NettyConfig;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;

/**
 * WebSocket server
 * Runs on a separate port from the TCP server
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tcp.unified-mode", havingValue = "false")
public class WebSocketServer {

    private final NettyConfig nettyConfig;
    private final WebSocketChannelInitializer webSocketChannelInitializer;
    private final ConnectionManager connectionManager;

    @Value("${websocket.host:127.0.0.1}")
    private String host;

    @Value("${websocket.port:9999}")
    private int port;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;
    private volatile boolean isRunning = false;

    /**
     * Start WebSocket server
     */
    @PostConstruct
    public void start() {
        new Thread(() -> {
            try {
                startServer();
            } catch (Exception e) {
                log.error("Failed to start WebSocket server", e);
            }
        }, "websocket-server-thread").start();
    }

    private void startServer() throws InterruptedException {
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup(nettyConfig.getWorkerThreads());

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .handler(new LoggingHandler(LogLevel.INFO))
                    .childHandler(webSocketChannelInitializer)
                    .option(ChannelOption.SO_BACKLOG, nettyConfig.getBacklog())
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.CONNECT_TIMEOUT_MILLIS, nettyConfig.getConnectTimeout());

            log.info("Starting WebSocket server on {}:{}", host, port);

            ChannelFuture future = bootstrap.bind(new InetSocketAddress(host, port));
            future.addListener((ChannelFutureListener) channelFuture -> {
                if (channelFuture.isSuccess()) {
                    isRunning = true;
                    log.info("WebSocket server started successfully on {}:{}", host, port);
                    log.info("WebSocket URL: ws://{}:{}/ws", host, port);
                } else {
                    log.error("Failed to start WebSocket server", channelFuture.cause());
                }
            });

            serverChannel = future.sync().channel();
            serverChannel.closeFuture().sync();

        } finally {
            shutdown();
        }
    }

    /**
     * Gracefully shutdown WebSocket server
     */
    @PreDestroy
    public void shutdown() {
        if (!isRunning) {
            return;
        }

        log.info("Shutting down WebSocket server...");
        isRunning = false;

        try {
            if (serverChannel != null) {
                serverChannel.close().sync();
            }

            if (workerGroup != null) {
                workerGroup.shutdownGracefully().sync();
            }
            if (bossGroup != null) {
                bossGroup.shutdownGracefully().sync();
            }

            log.info("WebSocket server shut down successfully");

        } catch (InterruptedException e) {
            log.error("Error during WebSocket server shutdown", e);
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Check if WebSocket server is running
     */
    public boolean isRunning() {
        return isRunning && serverChannel != null && serverChannel.isActive();
    }

    /**
     * Get WebSocket server status
     */
    public String getServerStatus() {
        if (isRunning()) {
            return String.format("WebSocket server is running on %s:%d", host, port);
        } else {
            return "WebSocket server is not running";
        }
    }

    /**
     * Get WebSocket URL for client connections
     */
    public String getWebSocketUrl() {
        return String.format("ws://%s:%d/ws", host, port);
    }
}