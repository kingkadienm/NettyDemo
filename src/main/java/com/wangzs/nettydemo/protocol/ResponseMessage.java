package com.wangzs.nettydemo.protocol;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 响应消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResponseMessage {
    private int code;
    private String message;
    private Object data;

    public static ResponseMessage success(Object data) {
        return new ResponseMessage(200, "Success", data);
    }

    public static ResponseMessage error(String message) {
        return new ResponseMessage(500, message, null);
    }
}