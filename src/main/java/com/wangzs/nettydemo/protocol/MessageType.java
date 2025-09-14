package com.wangzs.nettydemo.protocol;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 消息类型枚举
 */
public enum MessageType {
    HEARTBEAT((byte) 0x01, "heartbeat"),
    LOGIN((byte) 0x02, "login"),
    LOGOUT((byte) 0x03, "logout"),
    CHAT((byte) 0x04, "chat"),
    RESPONSE((byte) 0x05, "response"),
    NOTIFICATION((byte) 0x06, "notification"),
    ERROR((byte) 0x07, "error");

    private final byte code;
    private final String jsonValue;

    MessageType(byte code, String jsonValue) {
        this.code = code;
        this.jsonValue = jsonValue;
    }

    public byte getCode() {
        return code;
    }
    
    @JsonValue
    public String getJsonValue() {
        return jsonValue;
    }

    public static MessageType valueOf(byte code) {
        for (MessageType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown message type: " + code);
    }
    
    @JsonCreator
    public static MessageType fromJsonValue(String jsonValue) {
        for (MessageType type : values()) {
            if (type.jsonValue.equalsIgnoreCase(jsonValue)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown message type: " + jsonValue);
    }
}