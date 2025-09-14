package com.wangzs.nettydemo.handler;

import com.wangzs.nettydemo.config.NettyConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Protocol detection handler factory
 * Creates new instances of ProtocolDetectionHandler for each connection
 */
@Component
@RequiredArgsConstructor
public class ProtocolDetectionHandlerFactory {

    private final NettyConfig nettyConfig;
    private final ApplicationContext applicationContext;

    /**
     * Create a new ProtocolDetectionHandler instance
     */
    public ProtocolDetectionHandler createHandler() {
        return new ProtocolDetectionHandler(nettyConfig, applicationContext);
    }
}