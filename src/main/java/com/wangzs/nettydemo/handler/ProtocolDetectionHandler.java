package com.wangzs.nettydemo.handler;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.stream.ChunkedWriteHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import com.wangzs.nettydemo.codec.MessageDecoder;
import com.wangzs.nettydemo.codec.MessageEncoder;
import com.wangzs.nettydemo.config.NettyConfig;
import com.wangzs.nettydemo.protocol.Protocol;
import com.wangzs.nettydemo.websocket.WebSocketServerHandler;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 协议检测处理器
 * 根据协议检测原理自动识别连接协议类型：
 * 1. 如果前4字节 == 0x12345678，则为TCP二进制协议
 * 2. 如果前数字节包含 "GET" 或 "HTTP"，则为WebSocket协议
 * 3. 其他情况则为未知协议，关闭连接
 * 
 * 检测完成后配置相应的Channel Pipeline
 */
@Slf4j
public class ProtocolDetectionHandler extends ByteToMessageDecoder {

    private final NettyConfig nettyConfig;
    private final ApplicationContext applicationContext;

    public ProtocolDetectionHandler(NettyConfig nettyConfig, ApplicationContext applicationContext) {
        this.nettyConfig = nettyConfig;
        this.applicationContext = applicationContext;
    }

    private static final String WEBSOCKET_PATH = "/ws";

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        // 需要至少4个字节来检测协议
        if (in.readableBytes() < 4) {
            return;
        }

        // 标记读取位置，以便重置
        in.markReaderIndex();

        // 读取前4个字节检测协议
        int magicNumber = in.readInt();
        
        // 重置读取位置
        in.resetReaderIndex();

        ChannelPipeline pipeline = ctx.pipeline();

        // 按照协议检测原理检测协议类型
        if (magicNumber == Protocol.MAGIC_NUMBER) {
            // TCP二进制协议：魔数匹配0x12345678
            log.debug("检测到来自 {} 的TCP二进制协议连接，魔数: 0x{}", 
                ctx.channel().remoteAddress(), Integer.toHexString(magicNumber));
            setupTcpPipeline(pipeline);
        } else {
            // 检查是否为HTTP请求（WebSocket握手）
            // 重置并读取前几个字节作为字符串
            byte[] headerBytes = new byte[Math.min(in.readableBytes(), 8)];
            in.getBytes(in.readerIndex(), headerBytes);
            String header = new String(headerBytes);
            
            if (header.startsWith("GET ") || header.startsWith("POST") || 
                header.startsWith("PUT ") || header.startsWith("HEAD") ||
                header.startsWith("DELE") || header.startsWith("OPTI") ||
                header.startsWith("TRAC") || header.startsWith("CONN") ||
                header.contains("HTTP")) {
                // WebSocket/HTTP协议
                log.debug("检测到来自 {} 的WebSocket/HTTP协议连接，请求头: {}", 
                    ctx.channel().remoteAddress(), header.trim());
                setupWebSocketPipeline(pipeline);
            } else {
                // 未知协议，关闭连接
                log.warn("检测到来自 {} 的未知协议，魔数: 0x{}, 头部: {}, 关闭连接", 
                    ctx.channel().remoteAddress(), Integer.toHexString(magicNumber), header.trim());
                ctx.close();
                return;
            }
        }

        // 从管道中移除此处理器，因为不再需要
        pipeline.remove(this);

        // 继续处理剩余字节
        // 这将触发相应的解码器
    }

    /**
     * Setup pipeline for WebSocket connections
     */
    private void setupWebSocketPipeline(ChannelPipeline pipeline) {
        // Add idle state handler with same timeout for WebSocket as TCP
        pipeline.addLast("idleStateHandler", new IdleStateHandler(
            nettyConfig.getReaderIdleTime(),    // 10秒读超时
            nettyConfig.getWriterIdleTime(),    // 30秒写超时
            nettyConfig.getAllIdleTime(),       // 90秒读写超时
            TimeUnit.SECONDS
        ));

        // HTTP codec for WebSocket handshake
        pipeline.addLast("httpServerCodec", new HttpServerCodec());

        // HTTP object aggregator
        pipeline.addLast("httpObjectAggregator", new HttpObjectAggregator(65536));

        // Support for chunked write
        pipeline.addLast("chunkedWriteHandler", new ChunkedWriteHandler());

        // WebSocket compression support - removed due to compatibility issues
        // pipeline.addLast("webSocketServerCompressionHandler", new WebSocketServerCompressionHandler());

        // WebSocket protocol handler
        pipeline.addLast("webSocketServerProtocolHandler", 
            new WebSocketServerProtocolHandler(WEBSOCKET_PATH, null, true, 65536, false, true));

        // Custom WebSocket business handler - get new instance from Spring context
        pipeline.addLast("webSocketServerHandler", applicationContext.getBean(WebSocketServerHandler.class));

        log.info("为 {} 配置WebSocket通信管道成功", pipeline.channel().remoteAddress());
    }

    /**
     * Setup pipeline for TCP binary connections
     */
    private void setupTcpPipeline(ChannelPipeline pipeline) {
        // Add idle state handler
        pipeline.addLast("idleStateHandler", new IdleStateHandler(
            nettyConfig.getReaderIdleTime(),
            nettyConfig.getWriterIdleTime(),
            nettyConfig.getAllIdleTime(),
            TimeUnit.SECONDS
        ));

        // Custom protocol decoder (handles frame detection)
        pipeline.addLast("decoder", new MessageDecoder());

        // Custom protocol encoder
        pipeline.addLast("encoder", new MessageEncoder());

        // Heartbeat handler - get new instance from Spring context
        pipeline.addLast("heartbeatHandler", applicationContext.getBean(HeartbeatHandler.class));

        // Business logic handler - get new instance from Spring context
        pipeline.addLast("serverHandler", applicationContext.getBean(ServerHandler.class));

        log.info("为 {} 配置TCP二进制通信管道成功", pipeline.channel().remoteAddress());
    }
}