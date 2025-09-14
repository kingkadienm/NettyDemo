package com.wangzs.nettydemo.handler;

import com.wangzs.nettydemo.manager.ConnectionManager;
import com.wangzs.nettydemo.protocol.*;
import com.wangzs.nettydemo.serializer.SerializerType;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * 服务端业务处理器
 * 处理各种业务消息
 */
@Slf4j
@Component
@Scope("prototype")
public class ServerHandler extends SimpleChannelInboundHandler<Message> {

    @Autowired
    private ConnectionManager connectionManager;

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        // 新连接建立
        log.info("TCP客户端连接成功：{}", ctx.channel().remoteAddress());
        
        // 检查连接数限制并添加连接
        if (!connectionManager.addConnection(ctx.channel())) {
            // 连接数达到上限，拒绝连接
            sendResponse(ctx, null, ResponseMessage.error("服务器繁忙，请稍后再试"));
            ctx.close();
            return;
        }
        
        super.channelActive(ctx);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        // 连接断开
        log.info("TCP客户端断开连接：{}", ctx.channel().remoteAddress());
        connectionManager.removeConnection(ctx.channel());
        super.channelInactive(ctx);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, Message message) throws Exception {
        MessageType messageType = MessageType.valueOf(message.getMessageType());
        log.debug("收到TCP消息：类型={}  来源={}", messageType, ctx.channel().remoteAddress());

        switch (messageType) {
            case LOGIN:
                handleLogin(ctx, message);
                break;
            case LOGOUT:
                handleLogout(ctx, message);
                break;
            case CHAT:
                handleChat(ctx, message);
                break;
            case HEARTBEAT:
                // 心跳消息已在HeartbeatHandler中处理，这里不应该收到
                log.debug("在ServerHandler中收到心跳消息");
                break;
            default:
                log.warn("未知的消息类型：{}", messageType);
                sendResponse(ctx, message.getSequenceId(), 
                    ResponseMessage.error("未知消息类型"));
        }
    }

    /**
     * 处理登录请求
     */
    private void handleLogin(ChannelHandlerContext ctx, Message message) {
        try {
            LoginRequest loginRequest = (LoginRequest) message.getMessageBody();
            String username = loginRequest.getUsername();
            String password = loginRequest.getPassword();

            log.info("TCP用户 {} 尝试从 {} 登录", username, ctx.channel().remoteAddress());

            // 简单的用户验证逻辑（实际项目中应该查询数据库）
            if (isValidUser(username, password)) {
                // 绑定用户到连接
                connectionManager.bindUser(username, ctx.channel());
                
                sendResponse(ctx, message.getSequenceId(), 
                    ResponseMessage.success("登录成功"));
                
                log.info("TCP用户 {} 从 {} 登录成功", username, ctx.channel().remoteAddress());
            } else {
                sendResponse(ctx, message.getSequenceId(), 
                    ResponseMessage.error("用户名或密码错误"));
                
                log.warn("TCP用户 {} 从 {} 登录失败", username, ctx.channel().remoteAddress());
            }
        } catch (Exception e) {
            log.error("处理TCP登录错误", e);
            sendResponse(ctx, message.getSequenceId(), 
                ResponseMessage.error("登录处理错误"));
        }
    }

    /**
     * 处理登出请求
     */
    private void handleLogout(ChannelHandlerContext ctx, Message message) {
        String userId = connectionManager.getUserId(ctx.channel());
        if (userId != null) {
            connectionManager.unbindUser(userId);
            log.info("TCP用户 {} 从 {} 退出登录", userId, ctx.channel().remoteAddress());
        }
        
        sendResponse(ctx, message.getSequenceId(), 
            ResponseMessage.success("退出成功"));
        
        // 关闭连接
        ctx.close();
    }

    /**
     * 处理聊天消息
     */
    private void handleChat(ChannelHandlerContext ctx, Message message) {
        try {
            String senderId = connectionManager.getUserId(ctx.channel());
            if (senderId == null) {
                sendResponse(ctx, message.getSequenceId(), 
                    ResponseMessage.error("请先登录"));
                return;
            }

            ChatMessage chatMessage = (ChatMessage) message.getMessageBody();
            chatMessage.setFrom(senderId); // 设置发送者为当前登录用户
            chatMessage.setTimestamp(System.currentTimeMillis());

            String targetUser = chatMessage.getTo();
            
            if (targetUser == null || targetUser.trim().isEmpty()) {
                // 广播消息
                broadcastMessage(chatMessage, senderId);
                sendResponse(ctx, message.getSequenceId(), 
                    ResponseMessage.success("消息已广播"));
            } else {
                // 私聊消息
                if (sendMessageToUser(targetUser, chatMessage)) {
                    sendResponse(ctx, message.getSequenceId(), 
                        ResponseMessage.success("消息已发送"));
                } else {
                    sendResponse(ctx, message.getSequenceId(), 
                        ResponseMessage.error("用户不在线"));
                }
            }

            log.info("TCP聊天消息：从 {} 发送给 {}：{}", 
                senderId, targetUser != null ? targetUser : "所有人", chatMessage.getContent());

        } catch (Exception e) {
            log.error("处理TCP聊天错误", e);
            sendResponse(ctx, message.getSequenceId(), 
                ResponseMessage.error("聊天处理错误"));
        }
    }

    /**
     * 发送响应消息
     */
    private void sendResponse(ChannelHandlerContext ctx, Integer sequenceId, ResponseMessage response) {
        Message responseMessage = new Message();
        responseMessage.setSerializerType(SerializerType.JSON.getCode());
        responseMessage.setMessageType(MessageType.RESPONSE.getCode());
        responseMessage.setSequenceId(sequenceId != null ? sequenceId : 0);
        responseMessage.setMessageBody(response);

        ctx.writeAndFlush(responseMessage).addListener(future -> {
            if (!future.isSuccess()) {
                log.error("向TCP客户端 {} 发送响应失败", ctx.channel().remoteAddress(), future.cause());
            } else {
                log.debug("向TCP客户端 {} 发送响应成功", ctx.channel().remoteAddress());
            }
        });
    }

    /**
     * 广播消息给所有在线用户
     */
    private void broadcastMessage(ChatMessage chatMessage, String excludeUserId) {
        Message message = new Message();
        message.setSerializerType(SerializerType.JSON.getCode());
        message.setMessageType(MessageType.CHAT.getCode());
        message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        message.setMessageBody(chatMessage);

        connectionManager.getAllChannels().stream()
            .filter(channel -> {
                String userId = connectionManager.getUserId(channel);
                return userId != null && !userId.equals(excludeUserId);
            })
            .forEach(channel -> {
                channel.writeAndFlush(message);
            });
    }

    /**
     * 发送消息给指定用户
     */
    private boolean sendMessageToUser(String targetUser, ChatMessage chatMessage) {
        Message message = new Message();
        message.setSerializerType(SerializerType.JSON.getCode());
        message.setMessageType(MessageType.CHAT.getCode());
        message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        message.setMessageBody(chatMessage);

        return connectionManager.sendToUser(targetUser, message);
    }

    /**
     * 简单的用户验证（实际项目中应该查询数据库）
     */
    private boolean isValidUser(String username, String password) {
        // 简单验证逻辑，实际项目中应该查询数据库
        return username != null && !username.trim().isEmpty() 
            && password != null && password.length() >= 4;
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        log.error("TCP连接异常，客户端：{}，错误：{}", ctx.channel().remoteAddress(), cause.getMessage(), cause);
        
        // 发送错误响应
        sendResponse(ctx, null, ResponseMessage.error("服务器内部错误"));
        
        // 清理连接
        connectionManager.removeConnection(ctx.channel());
        
        // 关闭连接
        ctx.close();
    }
}