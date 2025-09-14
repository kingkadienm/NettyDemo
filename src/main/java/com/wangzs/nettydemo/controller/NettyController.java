package com.wangzs.nettydemo.controller;

import com.wangzs.nettydemo.manager.ConnectionManager;
import com.wangzs.nettydemo.protocol.*;
import com.wangzs.nettydemo.serializer.SerializerType;
import com.wangzs.nettydemo.server.UnifiedNettyServer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Netty服务端管理控制器
 * 提供HTTP接口来管理和监控Netty服务端
 */
@RestController
@RequestMapping("/netty")
@RequiredArgsConstructor
public class NettyController {

    private final UnifiedNettyServer unifiedNettyServer;
    private final ConnectionManager connectionManager;

    /**
     * 获取服务端状态
     */
    @GetMapping("/status")
    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("server", Map.of(
            "running", unifiedNettyServer.isRunning(),
            "details", unifiedNettyServer.getServerStatus(),
            "tcpConnection", unifiedNettyServer.getTcpConnectionInfo(),
            "webSocketUrl", unifiedNettyServer.getWebSocketUrl()
        ));
        status.put("connectionCount", connectionManager.getConnectionCount());
        return status;
    }

    /**
     * 获取连接统计信息
     */
    @GetMapping("/connections")
    public Map<String, Object> getConnections() {
        Map<String, Object> info = new HashMap<>();
        info.put("activeConnections", connectionManager.getConnectionCount());
        info.put("stats", connectionManager.getConnectionStats());
        return info;
    }

    /**
     * 广播消息给所有连接的客户端
     */
    @PostMapping("/broadcast")
    public ResponseMessage broadcast(@RequestBody BroadcastRequest request) {
        try {
            Message message = new Message();
            message.setSerializerType(SerializerType.JSON.getCode());
            message.setMessageType(MessageType.RESPONSE.getCode());
            message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
            message.setMessageBody(ResponseMessage.success(request.getMessage()));

            connectionManager.broadcast(message);
            
            return ResponseMessage.success("Message broadcasted to " + 
                connectionManager.getConnectionCount() + " connections");
        } catch (Exception e) {
            return ResponseMessage.error("Broadcast failed: " + e.getMessage());
        }
    }

    /**
     * 向指定用户发送消息
     */
    @PostMapping("/send/{userId}")
    public ResponseMessage sendToUser(@PathVariable String userId, 
                                    @RequestBody SendMessageRequest request) {
        try {
            Message message = new Message();
            message.setSerializerType(SerializerType.JSON.getCode());
            message.setMessageType(MessageType.RESPONSE.getCode());
            message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
            message.setMessageBody(ResponseMessage.success(request.getMessage()));

            boolean sent = connectionManager.sendToUser(userId, message);
            
            if (sent) {
                return ResponseMessage.success("Message sent to user: " + userId);
            } else {
                return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.USER_OFFLINE) + ": " + userId);
            }
        } catch (Exception e) {
            return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.SYSTEM_ERROR) + ": " + e.getMessage());
        }
    }

    /**
     * 检查用户是否在线
     */
    @GetMapping("/user/{userId}/online")
    public Map<String, Object> isUserOnline(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("online", connectionManager.isUserOnline(userId));
        return result;
    }

    /**
     * 发送系统通知给所有用户
     */
    @PostMapping("/notification/broadcast")
    public ResponseMessage broadcastNotification(@RequestBody NotificationRequest request) {
        try {
            NotificationMessage notification = new NotificationMessage(
                request.getTitle(),
                request.getContent(),
                NotificationLevel.fromCode(request.getLevel()),
                NotificationCategory.fromCode(request.getCategory()),
                null
            );
            
            Message message = new Message();
            message.setSerializerType(SerializerType.JSON.getCode());
            message.setMessageType(MessageType.NOTIFICATION.getCode());
            message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
            message.setMessageBody(notification);

            connectionManager.broadcast(message);
            
            return ResponseMessage.success("通知已发送给 " + 
                connectionManager.getConnectionCount() + " 个连接");
        } catch (Exception e) {
            return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.SYSTEM_ERROR) + ": " + e.getMessage());
        }
    }
    
    /**
     * 发送维护通知
     */
    @PostMapping("/notification/maintenance")
    public ResponseMessage sendMaintenanceNotification(@RequestBody MaintenanceRequest request) {
        try {
            NotificationMessage notification = NotificationMessage.maintenanceNotification(request.getContent());
            
            Message message = new Message();
            message.setSerializerType(SerializerType.JSON.getCode());
            message.setMessageType(MessageType.NOTIFICATION.getCode());
            message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
            message.setMessageBody(notification);

            connectionManager.broadcast(message);
            
            return ResponseMessage.success("维护通知已发送给所有用户");
        } catch (Exception e) {
            return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.SYSTEM_ERROR) + ": " + e.getMessage());
        }
    }

    /**
     * 踢出指定用户
     */
    @PostMapping("/user/{userId}/kick")
    public ResponseMessage kickUser(@PathVariable String userId) {
        try {
            if (connectionManager.isUserOnline(userId)) {
                // 发送踢出通知
                ErrorMessage errorMsg = ErrorMessage.fromCode(ErrorCode.PERMISSION_DENIED, "管理员操作");
                Message message = new Message();
                message.setSerializerType(SerializerType.JSON.getCode());
                message.setMessageType(MessageType.ERROR.getCode());
                message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
                message.setMessageBody(errorMsg);

                connectionManager.sendToUser(userId, message);
                
                // 关闭用户连接
                connectionManager.getChannel(userId).close();
                
                return ResponseMessage.success("用户已被踢出: " + userId);
            } else {
                return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.USER_OFFLINE) + ": " + userId);
            }
        } catch (Exception e) {
            return ResponseMessage.error(ErrorCode.getMessage(ErrorCode.SYSTEM_ERROR) + ": " + e.getMessage());
        }
    }

    /**
     * 广播请求参数
     */
    public static class BroadcastRequest {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    /**
     * 发送消息请求参数
     */
    public static class SendMessageRequest {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    /**
     * 通知请求参数
     */
    public static class NotificationRequest {
        private String title;
        private String content;
        private String level = "info";
        private String category = "system";

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        
        public String getLevel() { return level; }
        public void setLevel(String level) { this.level = level; }
        
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }

    /**
     * 维护通知请求参数
     */
    public static class MaintenanceRequest {
        private String content;

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
}