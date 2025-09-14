package com.wangzs.nettydemo.websocket;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WebSocket message format
 * Used for communication between client and server over WebSocket
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WebSocketMessage {
    
    /**
     * Message type: login, logout, chat, heartbeat, response
     */
    private String type;
    
    /**
     * Message content
     */
    private Object data;
    
    /**
     * Timestamp
     */
    private long timestamp;
    
    /**
     * Sequence ID for request-response mapping
     */
    private String sequenceId;

    public static WebSocketMessage login(String username, String password) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType("login");
        message.setData(new LoginData(username, password));
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage chat(String content, String to) {
        WebSocketMessage message = new WebSocketMessage();
        message.setType("chat");
        ChatData chatData = new ChatData();
        chatData.setContent(content);
        chatData.setTo(to);
        message.setData(chatData);
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    public static WebSocketMessage response(int code, String message, Object data) {
        WebSocketMessage wsMessage = new WebSocketMessage();
        wsMessage.setType("response");
        wsMessage.setData(new ResponseData(code, message, data));
        wsMessage.setTimestamp(System.currentTimeMillis());
        return wsMessage;
    }

    public static WebSocketMessage heartbeat() {
        WebSocketMessage message = new WebSocketMessage();
        message.setType("heartbeat");
        message.setData("ping");
        message.setTimestamp(System.currentTimeMillis());
        return message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginData {
        private String username;
        private String password;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatData {
        private String content;
        private String to;
        private String from;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResponseData {
        private int code;
        private String message;
        private Object data;
    }
}