package com.wangzs.nettydemo.serializer;

import com.wangzs.nettydemo.serializer.impl.JdkSerializer;
import com.wangzs.nettydemo.serializer.impl.JsonSerializer;

/**
 * 序列化器工厂
 */
public class SerializerFactory {
    
    private static final Serializer JSON_SERIALIZER = new JsonSerializer();
    private static final Serializer JDK_SERIALIZER = new JdkSerializer();
    
    public static Serializer getSerializer(SerializerType type) {
        switch (type) {
            case JSON:
                return JSON_SERIALIZER;
            case JDK:
                return JDK_SERIALIZER;
            default:
                throw new IllegalArgumentException("Unknown serializer type: " + type);
        }
    }
}