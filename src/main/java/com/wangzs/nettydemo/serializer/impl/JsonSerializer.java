package com.wangzs.nettydemo.serializer.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wangzs.nettydemo.serializer.Serializer;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

/**
 * JSON 序列化实现
 */
@Slf4j
public class JsonSerializer implements Serializer {
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    
    @Override
    public <T> byte[] serialize(T object) {
        try {
            return objectMapper.writeValueAsBytes(object);
        } catch (JsonProcessingException e) {
            log.error("JSON serialize error", e);
            throw new RuntimeException("JSON serialize error", e);
        }
    }
    
    @Override
    public <T> T deserialize(Class<T> clazz, byte[] bytes) {
        try {
            return objectMapper.readValue(bytes, clazz);
        } catch (IOException e) {
            log.error("JSON deserialize error", e);
            throw new RuntimeException("JSON deserialize error", e);
        }
    }
}