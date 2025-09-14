package com.wangzs.nettydemo.protocol;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 错误消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ErrorMessage {
    private String code;        // 错误代码
    private String message;     // 错误描述
    private String details;     // 详细信息
    private String suggestion;  // 解决建议
    
    public static ErrorMessage create(String code, String message) {
        return new ErrorMessage(code, message, null, null);
    }
    
    public static ErrorMessage create(String code, String message, String details) {
        return new ErrorMessage(code, message, details, null);
    }
    
    /**
     * 根据错误码创建错误消息
     */
    public static ErrorMessage fromCode(String errorCode) {
        return new ErrorMessage(errorCode, ErrorCode.getMessage(errorCode), null, null);
    }
    
    /**
     * 根据错误码创建错误消息，包含详细信息
     */
    public static ErrorMessage fromCode(String errorCode, String details) {
        return new ErrorMessage(errorCode, ErrorCode.getMessage(errorCode), details, null);
    }
    
    /**
     * 根据错误码创建完整错误消息
     */
    public static ErrorMessage fromCode(String errorCode, String details, String suggestion) {
        return new ErrorMessage(errorCode, ErrorCode.getMessage(errorCode), details, suggestion);
    }
}