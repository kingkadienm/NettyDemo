package com.wangzs.nettydemo.serializer;

/**
 * 序列化算法枚举
 */
public enum SerializerType {
    JSON((byte) 0),
    JDK((byte) 1);

    private final byte code;

    SerializerType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static SerializerType valueOf(byte code) {
        for (SerializerType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown serializer type: " + code);
    }
}