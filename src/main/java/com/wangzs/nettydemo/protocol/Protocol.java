package com.wangzs.nettydemo.protocol;

/**
 * 协议常量
 */
public interface Protocol {
    /**
     * 魔数：用于快速识别数据包
     */
    int MAGIC_NUMBER = 0x12345678;
    
    /**
     * 协议版本号
     */
    byte VERSION = 1;
    
    /**
     * 协议头长度（字节）
     * 魔数(4) + 版本(1) + 序列化算法(1) + 消息类型(1) + 序列号(4) + 数据长度(4) = 15字节
     */
    int HEADER_LENGTH = 15;
    
    /**
     * 最大内容长度 1MB
     */
    int MAX_CONTENT_LENGTH = 1024 * 1024;
}