package com.wangzs.nettydemo.websocket;

import com.wangzs.nettydemo.protocol.MessageType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WebSocket消息格式
 * 用于WebSocket客户端和服务端之间的通信
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WebSocketMessage {

    /**
     * 消息类型: login/logout/chat/heartbeat/response/error/notification
     */
    private MessageType type;

    /**
     * 消息内容
     */
    private Object data;

    /**
     * 时间戳
     */
    private long timestamp;

    /**
     * 序列号，用于请求响应匹配
     */
    private String sequenceId;

    /**
     * 协议版本号
     */
    private String version = "1.0";

    /**
     * 是否压缩数据（预留字段）
     */
    private boolean compress = false;

    public static WebSocketMessage login(String username, String password) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType(MessageType.LOGIN);
        LoginData loginData = new LoginData();
        loginData.setUsername(username);
        loginData.setPassword(password);
        message.setData(loginData);
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage chat(String content, String to) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType(MessageType.CHAT);
        ChatData chatData = new ChatData();
        chatData.setContent(content);
        chatData.setTo(to);
        message.setData(chatData);
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage response(int code, String message, Object data) {
        WebSocketMessage wsMessage = new WebSocketMessage();
        wsMessage.setType(MessageType.RESPONSE);
        ResponseData responseData = new ResponseData();
        responseData.setCode(code);
        responseData.setMessage(message);
        responseData.setData(data);
        wsMessage.setData(responseData);
        wsMessage.setTimestamp(System.currentTimeMillis());
        return wsMessage;
    }

    public static WebSocketMessage heartbeat() {
        WebSocketMessage message = new WebSocketMessage();
        message.setType(MessageType.HEARTBEAT);
        message.setData("ping");
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage error(String code, String errorMessage, String details, String suggestion) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType(MessageType.ERROR);
        message.setData(new ErrorData(code, errorMessage, details, suggestion));
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage notification(String title, String content, String level, String category) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType(MessageType.NOTIFICATION);
        NotificationData notificationData = new NotificationData();
        notificationData.setTitle(title);
        notificationData.setContent(content);
        notificationData.setLevel(level);
        notificationData.setCategory(category);
        message.setData(notificationData);
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginData {
        private String username;
        private String password;
        private String clientType = "web";    // 客户端类型: web/mobile/desktop
        private String deviceId;              // 设备唯一标识
        private boolean keepAlive = true;     // 是否保持长连接
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatData {
        private String content;
        private String to;
        private String from;
        private String messageType = "text";  // 消息类型: text/image/file/system
        private Object extra;                 // 额外信息（可选）
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResponseData {
        private int code;
        private String message;
        private Object data;
        private String requestId;             // 对应的请求ID
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ErrorData {
        private String code;                  // 错误代码
        private String message;              // 错误描述
        private String details;              // 详细信息
        private String suggestion;           // 解决建议
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NotificationData {
        private String title;
        private String content;
        private String level;                 // info/warning/error
        private String category;             // system/chat/user
        private Object actions;              // 可操作按钮（可选）
    }
}