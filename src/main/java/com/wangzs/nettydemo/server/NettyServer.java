package com.wangzs.nettydemo.server;

import com.wangzs.nettydemo.config.NettyConfig;
import com.wangzs.nettydemo.initializer.ServerChannelInitializer;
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
 * Netty服务端
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "tcp.unified-mode", havingValue = "false")
public class NettyServer {

    private final NettyConfig nettyConfig;
    private final ServerChannelInitializer channelInitializer;
    private final ConnectionManager connectionManager;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;
    private volatile boolean isRunning = false;

    /**
     * 启动Netty服务端
     */
    @PostConstruct
    public void start() {
        new Thread(() -> {
            try {
                startServer();
            } catch (Exception e) {
                log.error("Failed to start Netty server", e);
            }
        }, "netty-server-thread").start();
    }

    private void startServer() throws InterruptedException {
        // 创建事件循环组
        bossGroup = new NioEventLoopGroup(nettyConfig.getBossThreads());
        workerGroup = new NioEventLoopGroup(nettyConfig.getWorkerThreads());

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .handler(new LoggingHandler(LogLevel.INFO))  // 服务端日志
                    .childHandler(channelInitializer)            // 客户端连接处理器
                    .option(ChannelOption.SO_BACKLOG, nettyConfig.getBacklog())
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.CONNECT_TIMEOUT_MILLIS, nettyConfig.getConnectTimeout());

            log.info("Starting Netty server on {}:{}", nettyConfig.getHost(), nettyConfig.getPort());

            // 绑定端口并启动服务
            ChannelFuture future = bootstrap.bind(new InetSocketAddress(nettyConfig.getHost(), nettyConfig.getPort()));
            future.addListener((ChannelFutureListener) channelFuture -> {
                if (channelFuture.isSuccess()) {
                    isRunning = true;
                    log.info("Netty server started successfully on {}:{}", 
                        nettyConfig.getHost(), nettyConfig.getPort());
                } else {
                    log.error("Failed to start Netty server", channelFuture.cause());
                }
            });

            serverChannel = future.sync().channel();

            // 等待服务端监听端口关闭
            serverChannel.closeFuture().sync();

        } finally {
            shutdown();
        }
    }

    /**
     * 优雅关闭服务端
     */
    @PreDestroy
    public void shutdown() {
        if (!isRunning) {
            return;
        }

        log.info("Shutting down Netty server...");
        isRunning = false;

        try {
            // 关闭所有客户端连接
            connectionManager.closeAllConnections();

            // 关闭服务端Channel
            if (serverChannel != null) {
                serverChannel.close().sync();
            }

            // 优雅关闭事件循环组
            if (workerGroup != null) {
                workerGroup.shutdownGracefully().sync();
            }
            if (bossGroup != null) {
                bossGroup.shutdownGracefully().sync();
            }

            log.info("Netty server shut down successfully");

        } catch (InterruptedException e) {
            log.error("Error during server shutdown", e);
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 检查服务器是否正在运行
     */
    public boolean isRunning() {
        return isRunning && serverChannel != null && serverChannel.isActive();
    }

    /**
     * 获取服务器状态信息
     */
    public String getServerStatus() {
        if (isRunning()) {
            return String.format("Netty server is running on %s:%d, %s", 
                nettyConfig.getHost(), nettyConfig.getPort(), 
                connectionManager.getConnectionStats());
        } else {
            return "Netty server is not running";
        }
    }
}