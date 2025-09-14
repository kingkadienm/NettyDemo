package com.wangzs.nettydemo.codec;

import com.wangzs.nettydemo.protocol.*;
import com.wangzs.nettydemo.serializer.Serializer;
import com.wangzs.nettydemo.serializer.SerializerFactory;
import com.wangzs.nettydemo.serializer.SerializerType;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import lombok.extern.slf4j.Slf4j;

/**
 * 消息编码器
 */
@Slf4j
public class MessageEncoder extends MessageToByteEncoder<Message> {

    @Override
    protected void encode(ChannelHandlerContext ctx, Message message, ByteBuf out) throws Exception {
        // 1. 写入魔数
        out.writeInt(message.getMagicNumber());
        
        // 2. 写入版本号
        out.writeByte(message.getVersion());
        
        // 3. 写入序列化算法
        out.writeByte(message.getSerializerType());
        
        // 4. 写入消息类型
        out.writeByte(message.getMessageType());
        
        // 5. 写入序列号
        out.writeInt(message.getSequenceId());
        
        // 6. 序列化消息体
        byte[] bodyBytes = null;
        if (message.getMessageBody() != null) {
            SerializerType serializerType = SerializerType.valueOf(message.getSerializerType());
            Serializer serializer = SerializerFactory.getSerializer(serializerType);
            bodyBytes = serializer.serialize(message.getMessageBody());
        }
        
        // 7. 写入消息体长度
        int length = bodyBytes != null ? bodyBytes.length : 0;
        out.writeInt(length);
        
        // 8. 写入消息体
        if (bodyBytes != null) {
            out.writeBytes(bodyBytes);
        }
        
        log.debug("Encode message: type={}, length={}", MessageType.valueOf(message.getMessageType()), length);
    }
}