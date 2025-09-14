package com.wangzs.nettydemo;

import com.wangzs.nettydemo.codec.MessageDecoder;
import com.wangzs.nettydemo.codec.MessageEncoder;
import com.wangzs.nettydemo.protocol.*;
import com.wangzs.nettydemo.serializer.SerializerType;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.util.Scanner;
import java.util.concurrent.TimeUnit;

/**
 * Netty客户端测试类
 * 用于测试服务端功能
 */
@Slf4j
public class NettyClientTest {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8888;

    @Test
    public void testClient() throws Exception {
        EventLoopGroup group = new NioEventLoopGroup();

        try {
            Bootstrap bootstrap = new Bootstrap();
            bootstrap.group(group)
                    .channel(NioSocketChannel.class)
                    .handler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) throws Exception {
                            ChannelPipeline pipeline = ch.pipeline();

                            // 空闲状态检测
                            pipeline.addLast(new IdleStateHandler(0, 30, 0, TimeUnit.SECONDS));

                            // 编解码器
                            pipeline.addLast(new MessageDecoder());
                            pipeline.addLast(new MessageEncoder());

                            // 客户端处理器
                            pipeline.addLast(new TestClientHandler());
                        }
                    });

            log.info("Connecting to server {}:{}", HOST, PORT);
            ChannelFuture future = bootstrap.connect(HOST, PORT).sync();

            if (future.isSuccess()) {
                log.info("Connected to server successfully");
                Channel channel = future.channel();

                // 发送登录消息
                sendLoginMessage(channel, "testUser", "123456");

                // 等待用户输入
                Scanner scanner = new Scanner(System.in);
                System.out.println("Enter message (type 'quit' to exit):");

                while (scanner.hasNextLine()) {
                    String input = scanner.nextLine();
                    if ("quit".equals(input)) {
                        break;
                    }

                    // 发送聊天消息
                    sendChatMessage(channel, input);
                }

                // 发送登出消息
                sendLogoutMessage(channel);

                channel.closeFuture().sync();
            }

        } finally {
            group.shutdownGracefully();
        }
    }

    private void sendLoginMessage(Channel channel, String username, String password) {
        LoginRequest loginRequest = new LoginRequest(username, password);

        Message message = new Message();
        message.setSerializerType(SerializerType.JSON.getCode());
        message.setMessageType(MessageType.LOGIN.getCode());
        message.setSequenceId(1);
        message.setMessageBody(loginRequest);

        channel.writeAndFlush(message);
        log.info("Sent login message: {}", username);
    }

    private void sendChatMessage(Channel channel, String content) {
        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setContent(content);
        chatMessage.setTimestamp(System.currentTimeMillis());

        Message message = new Message();
        message.setSerializerType(SerializerType.JSON.getCode());
        message.setMessageType(MessageType.CHAT.getCode());
        message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        message.setMessageBody(chatMessage);

        channel.writeAndFlush(message);
        log.info("Sent chat message: {}", content);
    }

    private void sendLogoutMessage(Channel channel) {
        Message message = new Message();
        message.setSerializerType(SerializerType.JSON.getCode());
        message.setMessageType(MessageType.LOGOUT.getCode());
        message.setSequenceId((int) (System.currentTimeMillis() % Integer.MAX_VALUE));
        message.setMessageBody("logout");

        channel.writeAndFlush(message);
        log.info("Sent logout message");
    }

    /**
     * 测试客户端处理器
     */
    @Slf4j
    public static class TestClientHandler extends SimpleChannelInboundHandler<Message> {

        @Override
        public void channelActive(ChannelHandlerContext ctx) throws Exception {
            log.info("Client connected to server: {}", ctx.channel().remoteAddress());
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) throws Exception {
            log.info("Client disconnected from server: {}", ctx.channel().remoteAddress());
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, Message message) throws Exception {
            MessageType messageType = MessageType.valueOf(message.getMessageType());
            log.info("Received message: type={}, body={}", messageType, message.getMessageBody());

            switch (messageType) {
                case RESPONSE:
                    ResponseMessage response = (ResponseMessage) message.getMessageBody();
                    log.info("Server response: code={}, message={}, data={}", 
                        response.getCode(), response.getMessage(), response.getData());
                    break;
                case CHAT:
                    ChatMessage chatMessage = (ChatMessage) message.getMessageBody();
                    log.info("Chat message from {}: {}", chatMessage.getFrom(), chatMessage.getContent());
                    break;
                case HEARTBEAT:
                    String heartbeatMsg = (String) message.getMessageBody();
                    log.debug("Heartbeat: {}", heartbeatMsg);
                    if ("PING".equals(heartbeatMsg)) {
                        // 回复PONG
                        sendHeartbeatResponse(ctx, message.getSequenceId());
                    }
                    break;
                default:
                    log.warn("Unknown message type: {}", messageType);
            }
        }

        private void sendHeartbeatResponse(ChannelHandlerContext ctx, int sequenceId) {
            Message response = new Message();
            response.setSerializerType(SerializerType.JSON.getCode());
            response.setMessageType(MessageType.HEARTBEAT.getCode());
            response.setSequenceId(sequenceId);
            response.setMessageBody("PONG");

            ctx.writeAndFlush(response);
            log.debug("Sent heartbeat response");
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
            log.error("Client exception", cause);
            ctx.close();
        }
    }
}