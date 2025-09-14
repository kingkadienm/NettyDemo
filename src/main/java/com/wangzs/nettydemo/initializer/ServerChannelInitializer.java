package com.wangzs.nettydemo.initializer;

import com.wangzs.nettydemo.codec.MessageDecoder;
import com.wangzs.nettydemo.codec.MessageEncoder;
import com.wangzs.nettydemo.config.NettyConfig;
import com.wangzs.nettydemo.handler.HeartbeatHandler;
import com.wangzs.nettydemo.handler.ServerHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 服务端Channel初始化器
 * 配置ChannelPipeline中的各种处理器
 */
@Component
@RequiredArgsConstructor
public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {

    private final NettyConfig nettyConfig;
    private final ServerHandler serverHandler;

    @Override
    protected void initChannel(SocketChannel ch) throws Exception {
        ChannelPipeline pipeline = ch.pipeline();

        // 1. 日志处理器（可选，用于调试）
        pipeline.addLast("logging", new LoggingHandler(LogLevel.DEBUG));

        // 2. 空闲状态检测处理器（心跳检测基础）
        pipeline.addLast("idleStateHandler", new IdleStateHandler(
            nettyConfig.getReaderIdleTime(),    // 读空闲时间
            nettyConfig.getWriterIdleTime(),    // 写空闲时间
            nettyConfig.getAllIdleTime(),       // 读写空闲时间
            TimeUnit.SECONDS
        ));

        // 3. 自定义协议解码器（解决粘包拆包问题）
        pipeline.addLast("decoder", new MessageDecoder());

        // 4. 自定义协议编码器
        pipeline.addLast("encoder", new MessageEncoder());

        // 5. 心跳处理器
        pipeline.addLast("heartbeatHandler", new HeartbeatHandler());

        // 6. 业务逻辑处理器
        pipeline.addLast("serverHandler", serverHandler);
    }
}