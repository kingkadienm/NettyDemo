package com.wangzs.nettydemo.manager;

import io.netty.channel.Channel;
import io.netty.channel.group.ChannelGroup;
import io.netty.channel.group.DefaultChannelGroup;
import io.netty.util.concurrent.GlobalEventExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 连接管理器
 * 管理所有活跃的客户端连接
 */
@Slf4j
@Component
public class ConnectionManager {
    
    /**
     * 存储所有活跃的连接
     */
    private final ChannelGroup channels = new DefaultChannelGroup("netty-server", GlobalEventExecutor.INSTANCE);
    
    /**
     * 用户ID与Channel的映射
     */
    private final ConcurrentHashMap<String, Channel> userChannelMap = new ConcurrentHashMap<>();
    
    /**
     * Channel与用户ID的映射
     */
    private final ConcurrentHashMap<Channel, String> channelUserMap = new ConcurrentHashMap<>();
    
    /**
     * 连接计数器
     */
    private final AtomicInteger connectionCount = new AtomicInteger(0);
    
    /**
     * 最大连接数限制
     */
    private static final int MAX_CONNECTIONS = 10000;

    /**
     * 添加新连接
     */
    public boolean addConnection(Channel channel) {
        if (connectionCount.get() >= MAX_CONNECTIONS) {
            log.warn("连接数达到上限，拒绝新连接：{}", channel.remoteAddress());
            return false;
        }
        
        boolean added = channels.add(channel);
        if (added) {
            int count = connectionCount.incrementAndGet();
            log.info("新增连接：{}，当前总连接数：{}", channel.remoteAddress(), count);
        }
        return added;
    }

    /**
     * 移除连接
     */
    public void removeConnection(Channel channel) {
        boolean removed = channels.remove(channel);
        if (removed) {
            int count = connectionCount.decrementAndGet();
            log.info("移除连接：{}，当前总连接数：{}", channel.remoteAddress(), count);
            
            // 同时清理用户映射
            String userId = channelUserMap.remove(channel);
            if (userId != null) {
                userChannelMap.remove(userId);
                log.info("用户 {} 从 {} 下线", userId, channel.remoteAddress());
            }
        }
    }

    /**
     * 绑定用户ID到Channel
     */
    public boolean bindUser(String userId, Channel channel) {
        if (userId == null || channel == null) {
            return false;
        }
        
        // 检查用户是否已经登录
        Channel existingChannel = userChannelMap.get(userId);
        if (existingChannel != null && existingChannel.isActive()) {
            log.warn("用户 {} 已在 {} 登录，将关闭旧连接", 
                userId, existingChannel.remoteAddress());
            existingChannel.close(); // 踢掉旧连接
        }
        
        userChannelMap.put(userId, channel);
        channelUserMap.put(channel, userId);
        log.info("用户 {} 绑定到连接 {} 成功", userId, channel.remoteAddress());
        return true;
    }

    /**
     * 解绑用户
     */
    public void unbindUser(String userId) {
        Channel channel = userChannelMap.remove(userId);
        if (channel != null) {
            channelUserMap.remove(channel);
            log.info("用户 {} 从连接 {} 解绑成功", userId, channel.remoteAddress());
        }
    }

    /**
     * 根据用户ID获取Channel
     */
    public Channel getChannel(String userId) {
        return userChannelMap.get(userId);
    }

    /**
     * 根据Channel获取用户ID
     */
    public String getUserId(Channel channel) {
        return channelUserMap.get(channel);
    }

    /**
     * 检查用户是否在线
     */
    public boolean isUserOnline(String userId) {
        Channel channel = userChannelMap.get(userId);
        return channel != null && channel.isActive();
    }

    /**
     * 获取当前连接数
     */
    public int getConnectionCount() {
        return connectionCount.get();
    }

    /**
     * 获取所有活跃连接
     */
    public ChannelGroup getAllChannels() {
        return channels;
    }

    /**
     * 广播消息给所有连接
     */
    public void broadcast(Object message) {
        channels.writeAndFlush(message);
        log.info("广播消息给 {} 个连接", channels.size());
    }

    /**
     * 向指定用户发送消息
     */
    public boolean sendToUser(String userId, Object message) {
        Channel channel = getChannel(userId);
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(message);
            log.debug("向用户 {} 发送消息成功", userId);
            return true;
        }
        log.warn("用户 {} 不在线", userId);
        return false;
    }

    /**
     * 关闭所有连接
     */
    public void closeAllConnections() {
        log.info("关闭所有 {} 个连接", channels.size());
        channels.close();
        userChannelMap.clear();
        channelUserMap.clear();
        connectionCount.set(0);
    }

    /**
     * 获取连接统计信息
     */
    public String getConnectionStats() {
        return String.format("活跃连接数: %d, 已认证用户数: %d", 
            channels.size(), userChannelMap.size());
    }
}