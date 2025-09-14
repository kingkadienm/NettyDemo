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
import com.wangzs.nettydemo.websocket.WebSocketServerHandler;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Protocol detection handler
 * Automatically detects whether incoming connection is TCP (binary) or WebSocket (HTTP upgrade)
 * and configures the appropriate pipeline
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
        // Need at least 4 bytes to detect protocol
        if (in.readableBytes() < 4) {
            return;
        }

        // Mark reader index to reset if needed
        in.markReaderIndex();

        // Read first 4 bytes to detect protocol
        byte[] headerBytes = new byte[4];
        in.readBytes(headerBytes);

        // Reset reader index
        in.resetReaderIndex();

        // Check if it's an HTTP request (WebSocket upgrade)
        String header = new String(headerBytes);
        boolean isHttp = header.startsWith("GET ") || header.startsWith("POST") || 
                        header.startsWith("PUT ") || header.startsWith("HEAD") ||
                        header.startsWith("DELE") || header.startsWith("OPTI") ||
                        header.startsWith("TRAC") || header.startsWith("CONN");

        ChannelPipeline pipeline = ctx.pipeline();

        if (isHttp) {
            log.debug("检测到来自 {} 的WebSocket/HTTP协议连接", ctx.channel().remoteAddress());
            setupWebSocketPipeline(pipeline);
        } else {
            log.debug("检测到来自 {} 的TCP二进制协议连接", ctx.channel().remoteAddress());
            setupTcpPipeline(pipeline);
        }

        // Remove this handler from pipeline as it's no longer needed
        pipeline.remove(this);

        // Continue processing with the remaining bytes
        // This will trigger the appropriate decoder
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