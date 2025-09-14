package com.wangzs.nettydemo.protocol;

import lombok.Data;

/**
 * 通信消息协议
 */
@Data
public class Message {
    /**
     * 魔数
     */
    private int magicNumber;
    
    /**
     * 版本号
     */
    private byte version;
    
    /**
     * 序列化算法
     */
    private byte serializerType;
    
    /**
     * 消息类型
     */
    private byte messageType;
    
    /**
     * 序列号
     */
    private int sequenceId;
    
    /**
     * 消息体长度
     */
    private int length;
    
    /**
     * 消息体内容
     */
    private Object messageBody;

    public Message() {
        this.magicNumber = Protocol.MAGIC_NUMBER;
        this.version = Protocol.VERSION;
    }

    public static Message heartbeat() {
        Message message = new Message();
        message.setMessageType(MessageType.HEARTBEAT.getCode());
        message.setMessageBody("PING");
        return message;
    }

    public static Message heartbeatResponse() {
        Message message = new Message();
        message.setMessageType(MessageType.HEARTBEAT.getCode());
        message.setMessageBody("PONG");
        return message;
    }
}