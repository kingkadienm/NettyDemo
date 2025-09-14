package com.wangzs.nettydemo.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Netty配置类
 */
@Data
@Component
@ConfigurationProperties(prefix = "tcp")
public class NettyConfig {
    
    /**
     * 是否启用统一服务器模式（TCP + WebSocket 在同一端口）
     */
    private boolean unifiedMode = true;
    
    /**
     * 服务端监听主机
     */
    private String host = "127.0.0.1";
    
    /**
     * 服务端监听端口
     */
    private int port = 8888;
    
    /**
     * Boss线程数
     */
    private int bossThreads = 1;
    
    /**
     * Worker线程数
     */
    private int workerThreads = Runtime.getRuntime().availableProcessors() * 2;
    
    /**
     * 连接超时时间（毫秒）
     */
    private int connectTimeout = 30000;
    
    /**
     * SO_BACKLOG参数
     */
    private int backlog = 1024;
    
    /**
     * 读空闲时间（秒）- 超过该时间没有收到数据就断开连接
     */
    private int readerIdleTime = 10;
    
    /**
     * 写空闲时间（秒）
     */
    private int writerIdleTime = 30;
    
    /**
     * 读写空闲时间（秒）
     */
    private int allIdleTime = 90;
}