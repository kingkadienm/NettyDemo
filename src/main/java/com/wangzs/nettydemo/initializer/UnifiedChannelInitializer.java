package com.wangzs.nettydemo.initializer;

import com.wangzs.nettydemo.handler.ProtocolDetectionHandlerFactory;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Unified channel initializer
 * Handles both TCP and WebSocket protocols on the same port
 * Uses protocol detection to determine the appropriate pipeline configuration
 */
@Component
@RequiredArgsConstructor
public class UnifiedChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final ProtocolDetectionHandlerFactory protocolDetectionHandlerFactory;

    @Override
    protected void initChannel(SocketChannel ch) throws Exception {
        ChannelPipeline pipeline = ch.pipeline();

        // 1. Logging handler for debugging
        pipeline.addLast("logging", new LoggingHandler(LogLevel.DEBUG));

        // 2. Protocol detection handler - create new instance for each connection
        // This will determine if it's TCP or WebSocket and configure the rest of the pipeline accordingly
        pipeline.addLast("protocolDetection", protocolDetectionHandlerFactory.createHandler());

        // Note: The rest of the pipeline is configured dynamically by ProtocolDetectionHandler
        // based on the detected protocol type
    }
}