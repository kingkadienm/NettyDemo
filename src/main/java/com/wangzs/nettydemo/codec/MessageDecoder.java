package com.wangzs.nettydemo.codec;

import com.wangzs.nettydemo.protocol.*;
import com.wangzs.nettydemo.serializer.Serializer;
import com.wangzs.nettydemo.serializer.SerializerFactory;
import com.wangzs.nettydemo.serializer.SerializerType;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import lombok.extern.slf4j.Slf4j;

/**
 * 消息解码器
 * 继承LengthFieldBasedFrameDecoder解决粘包拆包问题
 */
@Slf4j
public class MessageDecoder extends LengthFieldBasedFrameDecoder {

    public MessageDecoder() {
        this(Protocol.MAX_CONTENT_LENGTH, 11, 4, 0, 0);
    }

    public MessageDecoder(int maxFrameLength, int lengthFieldOffset, int lengthFieldLength, int lengthAdjustment, int initialBytesToStrip) {
        super(maxFrameLength, lengthFieldOffset, lengthFieldLength, lengthAdjustment, initialBytesToStrip);
    }

    @Override
    protected Object decode(ChannelHandlerContext ctx, ByteBuf in) throws Exception {
        ByteBuf frame = (ByteBuf) super.decode(ctx, in);
        if (frame == null) {
            return null;
        }

        try {
            return decodeMessage(frame);
        } finally {
            frame.release();
        }
    }

    private Message decodeMessage(ByteBuf in) {
        // 1. 读取魔数
        int magicNumber = in.readInt();
        if (magicNumber != Protocol.MAGIC_NUMBER) {
            throw new IllegalArgumentException("Invalid magic number: " + magicNumber);
        }

        // 2. 读取版本号
        byte version = in.readByte();
        if (version != Protocol.VERSION) {
            throw new IllegalArgumentException("Unsupported version: " + version);
        }

        // 3. 读取序列化算法
        byte serializerType = in.readByte();

        // 4. 读取消息类型
        byte messageType = in.readByte();

        // 5. 读取序列号
        int sequenceId = in.readInt();

        // 6. 读取消息体长度
        int length = in.readInt();

        // 7. 读取消息体
        Object messageBody = null;
        if (length > 0) {
            byte[] bodyBytes = new byte[length];
            in.readBytes(bodyBytes);

            SerializerType type = SerializerType.valueOf(serializerType);
            Serializer serializer = SerializerFactory.getSerializer(type);
            
            // 根据消息类型选择对应的类进行反序列化
            Class<?> bodyClass = getMessageBodyClass(messageType);
            if (bodyClass != null) {
                messageBody = serializer.deserialize(bodyClass, bodyBytes);
            } else {
                messageBody = new String(bodyBytes);
            }
        }

        // 8. 构造消息对象
        Message message = new Message();
        message.setMagicNumber(magicNumber);
        message.setVersion(version);
        message.setSerializerType(serializerType);
        message.setMessageType(messageType);
        message.setSequenceId(sequenceId);
        message.setLength(length);
        message.setMessageBody(messageBody);

        log.debug("Decode message: type={}, length={}", MessageType.valueOf(messageType), length);
        return message;
    }

    /**
     * 根据消息类型获取消息体对应的类
     */
    private Class<?> getMessageBodyClass(byte messageType) {
        MessageType type = MessageType.valueOf(messageType);
        switch (type) {
            case LOGIN:
                return LoginRequest.class;
            case CHAT:
                return ChatMessage.class;
            case RESPONSE:
                return ResponseMessage.class;
            case HEARTBEAT:
            case LOGOUT:
            default:
                return null; // 对于心跳等简单消息，使用String
        }
    }
}