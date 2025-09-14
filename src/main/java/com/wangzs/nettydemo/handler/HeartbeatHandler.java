package com.wangzs.nettydemo.handler;

import com.wangzs.nettydemo.protocol.Message;
import com.wangzs.nettydemo.protocol.MessageType;
import com.wangzs.nettydemo.serializer.SerializerType;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * 心跳处理器
 * 处理空闲状态事件，维持连接活跃度
 */
@Slf4j
@Component
@Scope("prototype")
public class HeartbeatHandler extends ChannelInboundHandlerAdapter {
    
    private int lossConnectCount = 0;
    private static final int MAX_LOSS_CONNECT_COUNT = 1; // 10秒超时直接断开

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            
            if (event.state() == IdleState.READER_IDLE) {
                // 读超时：10秒内没有收到客户端数据，直接关闭连接
                lossConnectCount++;
                log.warn("客户端连接 {} 读取超时（10秒无数据），立即关闭连接", 
                    ctx.channel().remoteAddress());
                ctx.close();
                return;
                
            } else if (event.state() == IdleState.WRITER_IDLE) {
                // 写超时：一段时间内没有向客户端发送数据，主动发送心跳
                log.debug("服务端向客户端 {} 发送心跳包（写空闲30秒）", ctx.channel().remoteAddress());
                sendHeartbeat(ctx);
                
            } else if (event.state() == IdleState.ALL_IDLE) {
                // 读写都超时
                log.warn("客户端连接 {} 读写全部空闲（90秒），发送心跳包", ctx.channel().remoteAddress());
                sendHeartbeat(ctx);
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof Message) {
            Message message = (Message) msg;
            
            // 收到任何消息都重置丢失连接计数
            lossConnectCount = 0;
            
            // 处理心跳消息
            if (message.getMessageType() == MessageType.HEARTBEAT.getCode()) {
                String heartbeatMsg = (String) message.getMessageBody();
                
                if ("PING".equals(heartbeatMsg)) {
                    // 收到客户端心跳，回复PONG
                    log.debug("收到客户端 {} 的心跳PING，回复PONG", ctx.channel().remoteAddress());
                    sendHeartbeatResponse(ctx, message.getSequenceId());
                    return; // 心跳消息不传递给下一个处理器
                    
                } else if ("PONG".equals(heartbeatMsg)) {
                    // 收到客户端的心跳回复
                    log.debug("收到客户端 {} 的心跳PONG回复", ctx.channel().remoteAddress());
                    return; // 心跳回复不传递给下一个处理器
                }
            }
        }
        
        // 传递给下一个处理器
        super.channelRead(ctx, msg);
    }

    /**
     * 发送心跳包
     */
    private void sendHeartbeat(ChannelHandlerContext ctx) {
        Message heartbeat = new Message();
        heartbeat.setSerializerType(SerializerType.JSON.getCode());
        heartbeat.setMessageType(MessageType.HEARTBEAT.getCode());
        heartbeat.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        heartbeat.setMessageBody("PING");
        
        ctx.writeAndFlush(heartbeat).addListener(future -> {
            if (!future.isSuccess()) {
                log.error("向客户端 {} 发送心跳包失败", ctx.channel().remoteAddress(), future.cause());
            } else {
                log.debug("向客户端 {} 发送心跳包PING成功", ctx.channel().remoteAddress());
            }
        });
    }

    /**
     * 发送心跳回复
     */
    private void sendHeartbeatResponse(ChannelHandlerContext ctx, int sequenceId) {
        Message response = new Message();
        response.setSerializerType(SerializerType.JSON.getCode());
        response.setMessageType(MessageType.HEARTBEAT.getCode());
        response.setSequenceId(sequenceId);
        response.setMessageBody("PONG");
        
        ctx.writeAndFlush(response).addListener(future -> {
            if (!future.isSuccess()) {
                log.error("向客户端 {} 发送心跳回复PONG失败", ctx.channel().remoteAddress(), future.cause());
            } else {
                log.debug("向客户端 {} 发送心跳回复PONG成功", ctx.channel().remoteAddress());
            }
        });
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        log.error("心跳处理器发生异常，客户端连接：{}", ctx.channel().remoteAddress(), cause);
        ctx.close();
    }
}