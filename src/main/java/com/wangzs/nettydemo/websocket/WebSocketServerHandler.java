package com.wangzs.nettydemo.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wangzs.nettydemo.manager.ConnectionManager;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * WebSocket message handler
 * Handles WebSocket text frames and converts them to business logic
 */
@Slf4j
@Component
@Scope("prototype")
@RequiredArgsConstructor
public class WebSocketServerHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    private final ConnectionManager connectionManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        log.info("WebSocket客户端连接成功：{}", ctx.channel().remoteAddress());
        
        if (!connectionManager.addConnection(ctx.channel())) {
            log.warn("连接数达到上限，拒绝WebSocket连接：{}", ctx.channel().remoteAddress());
            sendResponse(ctx, "error", "服务器繁忙，请稍后再试", null);
            ctx.close();
            return;
        }
        
        // 发送欢迎消息
        sendResponse(ctx, "info", "成功连接到服务器", null);
        super.channelActive(ctx);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        log.info("WebSocket客户端断开连接：{}", ctx.channel().remoteAddress());
        connectionManager.removeConnection(ctx.channel());
        super.channelInactive(ctx);
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            
            if (event.state() == IdleState.READER_IDLE) {
                // WebSocket读超时：10秒内没有收到客户端数据，直接关闭连接
                String userId = connectionManager.getUserId(ctx.channel());
                log.warn("WebSocket连接 {} （用户：{}）读取超时（10秒无数据），关闭连接", 
                    ctx.channel().remoteAddress(), userId != null ? userId : "未登录");
                
                // 发送超时通知
                sendResponse(ctx, "error", "连接因不活跃超时，将被关闭", null);
                
                // 关闭连接
                ctx.close();
                return;
                
            } else if (event.state() == IdleState.WRITER_IDLE) {
                // 写超时：主动发送心跳
                log.debug("WebSocket连接 {} 写空闲（30秒），发送心跳包", ctx.channel().remoteAddress());
                sendHeartbeat(ctx);
                
            } else if (event.state() == IdleState.ALL_IDLE) {
                // 读写都超时
                log.warn("WebSocket连接 {} 全部空闲（90秒），发送心跳包", ctx.channel().remoteAddress());
                sendHeartbeat(ctx);
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    /**
     * 发送心跳包
     */
    private void sendHeartbeat(ChannelHandlerContext ctx) {
        WebSocketMessage heartbeat = WebSocketMessage.heartbeat();
        heartbeat.setData("ping");
        sendWebSocketMessage(ctx, heartbeat);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) throws Exception {
        if (frame instanceof TextWebSocketFrame) {
            String text = ((TextWebSocketFrame) frame).text();
            log.debug("收到WebSocket消息：{}", text);
            
            try {
                WebSocketMessage message = objectMapper.readValue(text, WebSocketMessage.class);
                handleWebSocketMessage(ctx, message);
            } catch (Exception e) {
                log.error("解析WebSocket消息失败：{}", text, e);
                sendResponse(ctx, "error", "消息格式无效", null);
            }
        } else {
            log.warn("不支持的WebSocket帧类型：{}", frame.getClass().getSimpleName());
        }
    }

    private void handleWebSocketMessage(ChannelHandlerContext ctx, WebSocketMessage message) {
        String type = message.getType();
        log.debug("处理WebSocket消息类型：{}", type);

        switch (type.toLowerCase()) {
            case "login":
                handleLogin(ctx, message);
                break;
            case "logout":
                handleLogout(ctx, message);
                break;
            case "chat":
                handleChat(ctx, message);
                break;
            case "heartbeat":
                handleHeartbeat(ctx, message);
                break;
            default:
                log.warn("未知的WebSocket消息类型：{}", type);
                sendResponse(ctx, "error", "未知消息类型: " + type, null);
        }
    }

    private void handleLogin(ChannelHandlerContext ctx, WebSocketMessage message) {
        try {
            @SuppressWarnings("unchecked")
            var loginData = objectMapper.convertValue(message.getData(), WebSocketMessage.LoginData.class);
            String username = loginData.getUsername();
            String password = loginData.getPassword();

            log.info("WebSocket用户 {} 尝试从 {} 登录", username, ctx.channel().remoteAddress());

            // 简单验证（实际项目中应该查询数据库）
            if (isValidUser(username, password)) {
                connectionManager.bindUser(username, ctx.channel());
                sendResponse(ctx, "success", "登录成功", username);
                log.info("WebSocket用户 {} 登录成功", username);
            } else {
                sendResponse(ctx, "error", "用户名或密码错误", null);
                log.warn("WebSocket用户 {} 登录失败", username);
            }
        } catch (Exception e) {
            log.error("处理WebSocket登录错误", e);
            sendResponse(ctx, "error", "登录处理错误", null);
        }
    }

    private void handleLogout(ChannelHandlerContext ctx, WebSocketMessage message) {
        String userId = connectionManager.getUserId(ctx.channel());
        if (userId != null) {
            connectionManager.unbindUser(userId);
            log.info("WebSocket用户 {} 退出登录", userId);
        }
        sendResponse(ctx, "success", "退出成功", null);
    }

    private void handleChat(ChannelHandlerContext ctx, WebSocketMessage message) {
        try {
            String senderId = connectionManager.getUserId(ctx.channel());
            if (senderId == null) {
                sendResponse(ctx, "error", "请先登录", null);
                return;
            }

            @SuppressWarnings("unchecked")
            var chatData = objectMapper.convertValue(message.getData(), WebSocketMessage.ChatData.class);
            chatData.setFrom(senderId);

            String targetUser = chatData.getTo();
            
            if (targetUser == null || targetUser.trim().isEmpty()) {
                // 广播消息
                broadcastChatMessage(chatData, senderId);
                sendResponse(ctx, "success", "消息已广播", null);
            } else {
                // 私聊消息
                if (sendChatMessageToUser(targetUser, chatData)) {
                    sendResponse(ctx, "success", "消息已发送给 " + targetUser, null);
                } else {
                    sendResponse(ctx, "error", "用户 " + targetUser + " 不在线", null);
                }
            }

            log.info("WebSocket聊天消息：从 {} 发送给 {}：{}", 
                senderId, targetUser != null ? targetUser : "所有人", chatData.getContent());

        } catch (Exception e) {
            log.error("处理WebSocket聊天错误", e);
            sendResponse(ctx, "error", "聊天处理错误", null);
        }
    }

    private void handleHeartbeat(ChannelHandlerContext ctx, WebSocketMessage message) {
        log.debug("收到来自 {} 的WebSocket心跳包", ctx.channel().remoteAddress());
        
        WebSocketMessage response = WebSocketMessage.heartbeat();
        response.setData("pong");
        response.setSequenceId(message.getSequenceId());
        
        sendWebSocketMessage(ctx, response);
        log.debug("向 {} 回复心跳包", ctx.channel().remoteAddress());
    }

    private void sendResponse(ChannelHandlerContext ctx, String type, String message, Object data) {
        WebSocketMessage response = WebSocketMessage.response(
            "success".equals(type) ? 200 : 500, 
            message, 
            data
        );
        sendWebSocketMessage(ctx, response);
    }

    private void sendWebSocketMessage(ChannelHandlerContext ctx, WebSocketMessage message) {
        try {
            String json = objectMapper.writeValueAsString(message);
            ctx.writeAndFlush(new TextWebSocketFrame(json));
            log.debug("向 {} 发送WebSocket消息成功", ctx.channel().remoteAddress());
        } catch (Exception e) {
            log.error("发送WebSocket消息失败到 {}", ctx.channel().remoteAddress(), e);
        }
    }

    private void broadcastChatMessage(WebSocketMessage.ChatData chatData, String excludeUserId) {
        WebSocketMessage message = WebSocketMessage.chat(chatData.getContent(), null);
        ((WebSocketMessage.ChatData) message.getData()).setFrom(chatData.getFrom());

        connectionManager.getAllChannels().stream()
            .filter(channel -> {
                String userId = connectionManager.getUserId(channel);
                return userId != null && !userId.equals(excludeUserId);
            })
            .forEach(channel -> {
                sendWebSocketMessage(channel.pipeline().lastContext(), message);
            });
    }

    private boolean sendChatMessageToUser(String targetUser, WebSocketMessage.ChatData chatData) {
        var channel = connectionManager.getChannel(targetUser);
        if (channel != null && channel.isActive()) {
            WebSocketMessage message = WebSocketMessage.chat(chatData.getContent(), targetUser);
            ((WebSocketMessage.ChatData) message.getData()).setFrom(chatData.getFrom());
            
            sendWebSocketMessage(channel.pipeline().lastContext(), message);
            return true;
        }
        return false;
    }

    private boolean isValidUser(String username, String password) {
        return username != null && !username.trim().isEmpty() 
            && password != null && password.length() >= 4;
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        log.error("WebSocket异常，客户端：{}，错误：{}", ctx.channel().remoteAddress(), cause.getMessage(), cause);
        connectionManager.removeConnection(ctx.channel());
        ctx.close();
    }
}