package com.wangzs.nettydemo.serializer.impl;

import com.wangzs.nettydemo.serializer.Serializer;
import lombok.extern.slf4j.Slf4j;

import java.io.*;

/**
 * JDK 序列化实现
 */
@Slf4j
public class JdkSerializer implements Serializer {
    
    @Override
    public <T> byte[] serialize(T object) {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(object);
            return bos.toByteArray();
        } catch (IOException e) {
            log.error("JDK serialize error", e);
            throw new RuntimeException("JDK serialize error", e);
        }
    }
    
    @SuppressWarnings("unchecked")
    @Override
    public <T> T deserialize(Class<T> clazz, byte[] bytes) {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(bytes);
             ObjectInputStream ois = new ObjectInputStream(bis)) {
            return (T) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            log.error("JDK deserialize error", e);
            throw new RuntimeException("JDK deserialize error", e);
        }
    }
}