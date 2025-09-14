package com.wangzs.nettydemo.protocol;

/**
 * 消息类型枚举
 */
public enum MessageType {
    HEARTBEAT((byte) 0x01),
    LOGIN((byte) 0x02),
    LOGOUT((byte) 0x03),
    CHAT((byte) 0x04),
    RESPONSE((byte) 0x05);

    private final byte code;

    MessageType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static MessageType valueOf(byte code) {
        for (MessageType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown message type: " + code);
    }
}