package com.wangzs.nettydemo.websocket;

import com.wangzs.nettydemo.config.NettyConfig;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.stream.ChunkedWriteHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * WebSocket server channel initializer
 * Sets up the pipeline for WebSocket connections
 */
@Component
@RequiredArgsConstructor
public class WebSocketChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final NettyConfig nettyConfig;
    private final WebSocketServerHandler webSocketServerHandler;

    private static final String WEBSOCKET_PATH = "/ws";

    @Override
    protected void initChannel(SocketChannel ch) throws Exception {
        ChannelPipeline pipeline = ch.pipeline();

        // 1. Logging handler for debugging
        pipeline.addLast("logging", new LoggingHandler(LogLevel.DEBUG));

        // 2. Idle state detection for heartbeat - same timeout as TCP
        pipeline.addLast("idleStateHandler", new IdleStateHandler(
            nettyConfig.getReaderIdleTime(),   // 10秒读超时
            nettyConfig.getWriterIdleTime(),   // 30秒写超时
            nettyConfig.getAllIdleTime(),      // 90秒读写超时
            TimeUnit.SECONDS
        ));

        // 3. HTTP codec for WebSocket handshake
        pipeline.addLast("httpServerCodec", new HttpServerCodec());

        // 4. HTTP object aggregator
        pipeline.addLast("httpObjectAggregator", new HttpObjectAggregator(65536));

        // 5. Support for chunked write
        pipeline.addLast("chunkedWriteHandler", new ChunkedWriteHandler());

        // 6. WebSocket compression support - removed due to compatibility issues
        // pipeline.addLast("webSocketServerCompressionHandler", new WebSocketServerCompressionHandler());

        // 7. WebSocket protocol handler
        pipeline.addLast("webSocketServerProtocolHandler", 
            new WebSocketServerProtocolHandler(WEBSOCKET_PATH, null, true, 65536, false, true));

        // 8. Custom WebSocket business handler
        pipeline.addLast("webSocketServerHandler", webSocketServerHandler);
    }
}