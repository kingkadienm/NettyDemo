package com.wangzs.nettydemo.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wangzs.nettydemo.manager.ConnectionManager;
import com.wangzs.nettydemo.protocol.*;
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
import java.util.Map;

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
            log.warn("连接数达到上限，拒绝 WebSocket连接：{}", ctx.channel().remoteAddress());
            sendErrorMessage(ctx, ErrorCode.TOO_MANY_CONNECTIONS, null);
            ctx.close();
            return;
        }
        
        // 发送欢迎消息
        sendResponse(ctx, "success", "成功连接到服务器", null);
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
                sendErrorMessage(ctx, ErrorCode.HEARTBEAT_TIMEOUT, "连接将在 3 秒后关闭");
                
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
                sendErrorMessage(ctx, ErrorCode.INVALID_JSON, text.length() > 100 ? text.substring(0, 100) + "..." : text);
            }
        } else {
            log.warn("不支持的WebSocket帧类型：{}", frame.getClass().getSimpleName());
        }
    }

    private void handleWebSocketMessage(ChannelHandlerContext ctx, WebSocketMessage message) {
        MessageType type = message.getType();
        log.debug("处理WebSocket消息类型：{}", type);
        
        // 验证消息基本字段
        if (!validateMessage(ctx, message)) {
            return;
        }
        
        switch (type) {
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
                handleHeartbeat(ctx, message);
                break;
            case ERROR:
                handleError(ctx, message);
                break;
            case NOTIFICATION:
                handleNotification(ctx, message);
                break;
            case RESPONSE:
                // 客户端一般不会发送RESPONSE类型消息，这里只做日志记录
                log.info("收到来自 {} 的响应消息：{}", ctx.channel().remoteAddress(), message.getData());
                break;
            default:
                log.warn("未知的WebSocket消息类型：{}", type);
                sendErrorMessage(ctx, ErrorCode.INVALID_MESSAGE_TYPE, "message type: " + type);
        }
    }
    
    /**
     * 验证WebSocket消息格式
     */
    private boolean validateMessage(ChannelHandlerContext ctx, WebSocketMessage message) {
        // 检查必填字段
        if (message.getType() == null) {
            sendErrorMessage(ctx, ErrorCode.MISSING_PARAMETER, "type field is required");
            return false;
        }
        
        if (message.getData() == null) {
            sendErrorMessage(ctx, ErrorCode.MISSING_PARAMETER, "data field is required");
            return false;
        }
        
        if (message.getTimestamp() <= 0) {
            sendErrorMessage(ctx, ErrorCode.INVALID_PARAMETER, "invalid timestamp");
            return false;
        }
        
        // 检查协议版本
        if (message.getVersion() != null && !"1.0".equals(message.getVersion())) {
            sendErrorMessage(ctx, ErrorCode.PROTOCOL_VERSION_MISMATCH, "unsupported version: " + message.getVersion());
            return false;
        }
        
        return true;
    }
    
    /**
     * 处理错误消息（从客户端接收到）
     */
    private void handleError(ChannelHandlerContext ctx, WebSocketMessage message) {
        log.info("收到来自 {} 的错误消息：{}", ctx.channel().remoteAddress(), message.getData());
        // 客户端发送的错误消息可能是反馈或状态报告，这里只做日志记录
        // 可以根据具体业务需求做进一步处理
    }
    
    /**
     * 处理通知消息（从客户端接收到）
     */
    private void handleNotification(ChannelHandlerContext ctx, WebSocketMessage message) {
        log.info("收到来自 {} 的通知消息：{}", ctx.channel().remoteAddress(), message.getData());
        // 客户端发送的通知可能是状态更新或反馈，这里只做日志记录
        // 可以根据具体业务需求做进一步处理
        sendResponse(ctx, "success", "通知已收到", null);
    }

    private void handleLogin(ChannelHandlerContext ctx, WebSocketMessage message) {
        try {
            @SuppressWarnings("unchecked")
            var loginData = objectMapper.convertValue(message.getData(), WebSocketMessage.LoginData.class);
            String username = loginData.getUsername();
            String password = loginData.getPassword();
            String clientType = loginData.getClientType();
            String deviceId = loginData.getDeviceId();

            log.info("WebSocket用户 {} 尝试从 {} 登录，客户端类型: {}, 设备ID: {}", 
                username, ctx.channel().remoteAddress(), clientType, deviceId);

            // 验证用户名和密码
            if (!isValidUser(username, password)) {
                sendErrorMessage(ctx, ErrorCode.INVALID_CREDENTIALS, null);
                log.warn("WebSocket用户 {} 登录失败：凭据无效", username);
                return;
            }
            
            // 检查是否已登录
            if (connectionManager.isUserOnline(username)) {
                // 发送通知给已在线用户
                var existingChannel = connectionManager.getChannel(username);
                if (existingChannel != null && existingChannel.isActive()) {
                    NotificationMessage kickNotification = NotificationMessage.warningNotification(
                        "账号异常", "您的账号在其他地方登录，即将被踢下线");
                    sendNotification(existingChannel.pipeline().lastContext(), kickNotification);
                }
                
                // 踢下线原有连接
                connectionManager.unbindUser(username);
                log.info("用户 {} 重复登录，踢下线原有连接", username);
            }

            // 绑定用户
            connectionManager.bindUser(username, ctx.channel());
            
            // 发送登录成功响应
            WebSocketMessage.ResponseData responseData = new WebSocketMessage.ResponseData();
            responseData.setCode(200);
            responseData.setMessage("登录成功");
            responseData.setData(Map.of(
                "userId", username,
                "clientType", clientType,
                "loginTime", System.currentTimeMillis()
            ));
            responseData.setRequestId(message.getSequenceId());
            
            WebSocketMessage response = WebSocketMessage.response(200, "登录成功", responseData.getData());
            response.setSequenceId(message.getSequenceId());
            sendWebSocketMessage(ctx, response);
            
            // 发送欢迎通知
            NotificationMessage welcomeNotification = NotificationMessage.systemNotification(
                "欢迎使用", "欢迎 " + username + " 进入聊天室！");
            sendNotification(ctx, welcomeNotification);
            
            log.info("WebSocket用户 {} 登录成功", username);
            
        } catch (Exception e) {
            log.error("处理WebSocket登录错误", e);
            sendErrorMessage(ctx, ErrorCode.SYSTEM_ERROR, e.getMessage());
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
                sendErrorMessage(ctx, ErrorCode.LOGIN_REQUIRED, null);
                return;
            }

            @SuppressWarnings("unchecked")
            var chatData = objectMapper.convertValue(message.getData(), WebSocketMessage.ChatData.class);
            
            // 验证消息内容
            if (chatData.getContent() == null || chatData.getContent().trim().isEmpty()) {
                sendErrorMessage(ctx, ErrorCode.INVALID_PARAMETER, "message content cannot be empty");
                return;
            }
            
            if (chatData.getContent().length() > 1000) {
                sendErrorMessage(ctx, ErrorCode.PARAMETER_TOO_LONG, "message content too long (max 1000 characters)");
                return;
            }
            
            chatData.setFrom(senderId);
            
            // 设置默认消息类型
            if (chatData.getMessageType() == null) {
                chatData.setMessageType(ChatMessageType.TEXT.getCode());
            }
            
            // 验证消息类型
            ChatMessageType messageType = ChatMessageType.fromCode(chatData.getMessageType());
            log.debug("消息类型: {}", messageType.getDescription());

            String targetUser = chatData.getTo();
            
            if (targetUser == null || targetUser.trim().isEmpty()) {
                // 广播消息
                int broadcastCount = broadcastChatMessage(chatData, senderId);
                sendResponse(ctx, "success", "消息已广播给 " + broadcastCount + " 个用户", null);
            } else {
                // 私聊消息
                if (sendChatMessageToUser(targetUser, chatData)) {
                    sendResponse(ctx, "success", "消息已发送给 " + targetUser, null);
                } else {
                    sendErrorMessage(ctx, ErrorCode.USER_OFFLINE, "user: " + targetUser);
                }
            }

            log.info("WebSocket聊天消息：从 {} 发送给 {}：{} (类型: {})", 
                senderId, targetUser != null ? targetUser : "所有人", 
                chatData.getContent(), messageType.getDescription());

        } catch (Exception e) {
            log.error("处理WebSocket聊天错误", e);
            sendErrorMessage(ctx, ErrorCode.SYSTEM_ERROR, e.getMessage());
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
    
    /**
     * 发送错误消息
     */
    private void sendErrorMessage(ChannelHandlerContext ctx, String errorCode, String details) {
        ErrorMessage errorMsg = ErrorMessage.fromCode(errorCode, details);
        WebSocketMessage message = WebSocketMessage.error(
            errorMsg.getCode(), 
            errorMsg.getMessage(), 
            errorMsg.getDetails(), 
            errorMsg.getSuggestion()
        );
        sendWebSocketMessage(ctx, message);
    }
    
    /**
     * 发送通知消息
     */
    private void sendNotification(ChannelHandlerContext ctx, NotificationMessage notification) {
        WebSocketMessage message = WebSocketMessage.notification(
            notification.getTitle(),
            notification.getContent(),
            notification.getLevel().getCode(),
            notification.getCategory().getCode()
        );
        sendWebSocketMessage(ctx, message);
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

    private int broadcastChatMessage(WebSocketMessage.ChatData chatData, String excludeUserId) {
        WebSocketMessage message = WebSocketMessage.chat(chatData.getContent(), null);
        ((WebSocketMessage.ChatData) message.getData()).setFrom(chatData.getFrom());
        ((WebSocketMessage.ChatData) message.getData()).setMessageType(chatData.getMessageType());
        ((WebSocketMessage.ChatData) message.getData()).setExtra(chatData.getExtra());

        var channels = connectionManager.getAllChannels().stream()
            .filter(channel -> {
                String userId = connectionManager.getUserId(channel);
                return userId != null && !userId.equals(excludeUserId);
            })
            .toList();
            
        channels.forEach(channel -> {
            sendWebSocketMessage(channel.pipeline().lastContext(), message);
        });
        
        return channels.size();
    }

    private boolean sendChatMessageToUser(String targetUser, WebSocketMessage.ChatData chatData) {
        var channel = connectionManager.getChannel(targetUser);
        if (channel != null && channel.isActive()) {
            WebSocketMessage message = WebSocketMessage.chat(chatData.getContent(), targetUser);
            var targetChatData = (WebSocketMessage.ChatData) message.getData();
            targetChatData.setFrom(chatData.getFrom());
            targetChatData.setMessageType(chatData.getMessageType());
            targetChatData.setExtra(chatData.getExtra());
            
            sendWebSocketMessage(channel.pipeline().lastContext(), message);
            return true;
        }
        return false;
    }

    private boolean isValidUser(String username, String password) {
        return username != null && !username.trim().isEmpty() 
            && password != null && password.length() >= 4;
    }
    
    /**
     * 向所有在线用户发送系统通知
     */
    public void broadcastSystemNotification(String title, String content) {
        NotificationMessage notification = NotificationMessage.systemNotification(title, content);
        connectionManager.getAllChannels().stream()
            .filter(channel -> {
                String userId = connectionManager.getUserId(channel);
                return userId != null; // 只向已登录用户发送
            })
            .forEach(channel -> {
                sendNotification(channel.pipeline().lastContext(), notification);
            });
        log.info("系统通知已发送给所有在线用户: {}", title);
    }
    
    /**
     * 向指定用户发送通知
     */
    public boolean sendNotificationToUser(String userId, NotificationMessage notification) {
        var channel = connectionManager.getChannel(userId);
        if (channel != null && channel.isActive()) {
            sendNotification(channel.pipeline().lastContext(), notification);
            return true;
        }
        return false;
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        log.error("WebSocket异常，客户端：{}，错误：{}", ctx.channel().remoteAddress(), cause.getMessage(), cause);
        connectionManager.removeConnection(ctx.channel());
        ctx.close();
    }
}