package com.wangzs.nettydemo.serializer;

/**
 * 序列化接口
 */
public interface Serializer {
    
    /**
     * 序列化
     */
    <T> byte[] serialize(T object);
    
    /**
     * 反序列化
     */
    <T> T deserialize(Class<T> clazz, byte[] bytes);
}