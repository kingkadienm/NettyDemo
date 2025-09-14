package com.wangzs.nettydemo.protocol;

/**
 * 错误码常量定义
 */
public interface ErrorCode {
    
    // 系统级错误 1000-1999
    String SYSTEM_ERROR = "1000";
    String SYSTEM_BUSY = "1001";
    String SYSTEM_MAINTENANCE = "1002";
    String SERVICE_UNAVAILABLE = "1003";
    
    // 认证相关错误 2000-2999
    String AUTH_FAILED = "2000";
    String LOGIN_REQUIRED = "2001";
    String PERMISSION_DENIED = "2002";
    String TOKEN_EXPIRED = "2003";
    String INVALID_CREDENTIALS = "2004";
    
    // 参数相关错误 3000-3999
    String INVALID_PARAMETER = "3000";
    String MISSING_PARAMETER = "3001";
    String PARAMETER_TOO_LONG = "3002";
    String INVALID_FORMAT = "3003";
    
    // 业务相关错误 4000-4999
    String USER_NOT_FOUND = "4000";
    String USER_ALREADY_EXISTS = "4001";
    String USER_OFFLINE = "4002";
    String MESSAGE_SEND_FAILED = "4003";
    String CHAT_ROOM_FULL = "4004";
    
    // 协议相关错误 5000-5999
    String INVALID_MESSAGE_TYPE = "5000";
    String INVALID_JSON = "5001";
    String MESSAGE_TOO_LARGE = "5002";
    String PROTOCOL_VERSION_MISMATCH = "5003";
    String UNSUPPORTED_OPERATION = "5004";
    
    // 连接相关错误 6000-6999
    String CONNECTION_TIMEOUT = "6000";
    String CONNECTION_LOST = "6001";
    String TOO_MANY_CONNECTIONS = "6002";
    String HEARTBEAT_TIMEOUT = "6003";
    String RATE_LIMIT_EXCEEDED = "6004";

    /**
     * 错误码对应的消息描述
     */
    interface Message {
        String SYSTEM_ERROR = "系统内部错误";
        String SYSTEM_BUSY = "系统繁忙，请稍后再试";
        String SYSTEM_MAINTENANCE = "系统维护中";
        String SERVICE_UNAVAILABLE = "服务不可用";
        
        String AUTH_FAILED = "认证失败";
        String LOGIN_REQUIRED = "请先登录";
        String PERMISSION_DENIED = "权限不足";
        String TOKEN_EXPIRED = "令牌已过期";
        String INVALID_CREDENTIALS = "用户名或密码错误";
        
        String INVALID_PARAMETER = "参数无效";
        String MISSING_PARAMETER = "缺少必要参数";
        String PARAMETER_TOO_LONG = "参数长度超出限制";
        String INVALID_FORMAT = "格式不正确";
        
        String USER_NOT_FOUND = "用户不存在";
        String USER_ALREADY_EXISTS = "用户已存在";
        String USER_OFFLINE = "用户不在线";
        String MESSAGE_SEND_FAILED = "消息发送失败";
        String CHAT_ROOM_FULL = "聊天室人数已满";
        
        String INVALID_MESSAGE_TYPE = "未知消息类型";
        String INVALID_JSON = "JSON格式错误";
        String MESSAGE_TOO_LARGE = "消息内容过长";
        String PROTOCOL_VERSION_MISMATCH = "协议版本不匹配";
        String UNSUPPORTED_OPERATION = "不支持的操作";
        
        String CONNECTION_TIMEOUT = "连接超时";
        String CONNECTION_LOST = "连接丢失";
        String TOO_MANY_CONNECTIONS = "连接数量超过限制";
        String HEARTBEAT_TIMEOUT = "心跳超时";
        String RATE_LIMIT_EXCEEDED = "请求频率过高";
    }
    
    /**
     * 获取错误码对应的消息
     */
    static String getMessage(String errorCode) {
        switch (errorCode) {
            case SYSTEM_ERROR: return Message.SYSTEM_ERROR;
            case SYSTEM_BUSY: return Message.SYSTEM_BUSY;
            case SYSTEM_MAINTENANCE: return Message.SYSTEM_MAINTENANCE;
            case SERVICE_UNAVAILABLE: return Message.SERVICE_UNAVAILABLE;
            
            case AUTH_FAILED: return Message.AUTH_FAILED;
            case LOGIN_REQUIRED: return Message.LOGIN_REQUIRED;
            case PERMISSION_DENIED: return Message.PERMISSION_DENIED;
            case TOKEN_EXPIRED: return Message.TOKEN_EXPIRED;
            case INVALID_CREDENTIALS: return Message.INVALID_CREDENTIALS;
            
            case INVALID_PARAMETER: return Message.INVALID_PARAMETER;
            case MISSING_PARAMETER: return Message.MISSING_PARAMETER;
            case PARAMETER_TOO_LONG: return Message.PARAMETER_TOO_LONG;
            case INVALID_FORMAT: return Message.INVALID_FORMAT;
            
            case USER_NOT_FOUND: return Message.USER_NOT_FOUND;
            case USER_ALREADY_EXISTS: return Message.USER_ALREADY_EXISTS;
            case USER_OFFLINE: return Message.USER_OFFLINE;
            case MESSAGE_SEND_FAILED: return Message.MESSAGE_SEND_FAILED;
            case CHAT_ROOM_FULL: return Message.CHAT_ROOM_FULL;
            
            case INVALID_MESSAGE_TYPE: return Message.INVALID_MESSAGE_TYPE;
            case INVALID_JSON: return Message.INVALID_JSON;
            case MESSAGE_TOO_LARGE: return Message.MESSAGE_TOO_LARGE;
            case PROTOCOL_VERSION_MISMATCH: return Message.PROTOCOL_VERSION_MISMATCH;
            case UNSUPPORTED_OPERATION: return Message.UNSUPPORTED_OPERATION;
            
            case CONNECTION_TIMEOUT: return Message.CONNECTION_TIMEOUT;
            case CONNECTION_LOST: return Message.CONNECTION_LOST;
            case TOO_MANY_CONNECTIONS: return Message.TOO_MANY_CONNECTIONS;
            case HEARTBEAT_TIMEOUT: return Message.HEARTBEAT_TIMEOUT;
            case RATE_LIMIT_EXCEEDED: return Message.RATE_LIMIT_EXCEEDED;
            
            default: return "未知错误";
        }
    }
}