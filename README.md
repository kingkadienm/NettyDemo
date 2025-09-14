# Netty服务端Demo

这是一个基于Spring Boot和Netty的TCP服务端实现，包含了完整的网络通信功能。

## 核心功能

### 1. 统一协议支持
- **单端口模式** (默认): TCP和WebSocket共享同一端口，自动协议识别
- **双端口模式**: TCP和WebSocket分别使用不同端口
- **TCP协议**: 自定义二进制协议，适合高性能场景
- **WebSocket协议**: 基于JSON的文本协议，适合Web客户端
- 两种协议共享相同的业务逻辑和连接管理

### 2. 网络通信协议
- 自定义二进制协议，解决TCP粘包拆包问题
- 支持JSON和JDK序列化
- 包含魔数、版本号、消息类型等协议字段

### 3. 心跳检测机制
- 基于Netty的`IdleStateHandler`实现
- 读超时检测：10秒无数据则断开连接
- 写超时检测：30秒无发送则主动发送心跳
- 支持PING/PONG心跳消息

### 4. 连接生命周期管理
- 使用`ChannelGroup`管理所有活跃连接
- 支持用户身份绑定和重复登录踢出
- 连接数限制保护（最大10000连接）
- 连接统计和监控

### 5. 业务消息处理
- 登录/登出功能
- 聊天消息（支持私聊和广播）
- 统一的响应消息格式

### 6. 异常处理
- 统一异常捕获和处理
- 连接异常自动清理
- 错误日志记录

### 7. 优雅停机
- Spring容器关闭时自动停止Netty服务端
- 关闭所有客户端连接
- 释放线程池资源

## 项目结构

```
src/main/java/com/wangzs/nettydemo/
├── codec/                    # 编解码器
│   ├── MessageDecoder.java   # 消息解码器
│   └── MessageEncoder.java   # 消息编码器
├── config/                   # 配置类
│   ├── NettyConfig.java      # Netty配置
│   └── ApplicationShutdownListener.java  # 优雅停机
├── controller/               # HTTP控制器
│   └── NettyController.java  # 服务端管理API
├── handler/                  # 处理器
│   ├── HeartbeatHandler.java # 心跳处理器
│   ├── ProtocolDetectionHandler.java # 协议检测处理器
│   └── ServerHandler.java    # 业务处理器
├── initializer/              # 初始化器
│   ├── ServerChannelInitializer.java  # TCP Channel初始化器
│   ├── UnifiedChannelInitializer.java # 统一Channel初始化器
│   └── WebSocketChannelInitializer.java # WebSocket Channel初始化器
├── manager/                  # 管理器
│   └── ConnectionManager.java # 连接管理器
├── protocol/                 # 协议定义
│   ├── Message.java          # 消息协议
│   ├── MessageType.java      # 消息类型
│   ├── Protocol.java         # 协议常量
│   ├── LoginRequest.java     # 登录请求
│   ├── ChatMessage.java      # 聊天消息
│   └── ResponseMessage.java  # 响应消息
├── serializer/               # 序列化
│   ├── Serializer.java       # 序列化接口
│   ├── SerializerType.java   # 序列化类型
│   ├── SerializerFactory.java # 序列化工厂
│   └── impl/                 # 序列化实现
│       ├── JsonSerializer.java
│       └── JdkSerializer.java
├── server/
│   ├── NettyServer.java      # Netty TCP服务端 (分离模式)
│   └── UnifiedNettyServer.java # 统一Netty服务端 (默认)
└── websocket/                # WebSocket支持
    ├── WebSocketMessage.java  # WebSocket消息格式
    ├── WebSocketServerHandler.java # WebSocket消息处理器
    ├── WebSocketChannelInitializer.java # WebSocket Channel初始化器
    └── WebSocketServer.java   # WebSocket服务端 (分离模式)
```

## 配置说明

在`application.properties`中配置：

### 统一模式（推荐，默认启用）
```properties
# TCP服务器配置
tcp.host=127.0.0.1
tcp.port=8888
tcp.unified-mode=true  # 启用统一模式
tcp.boss-threads=1
tcp.worker-threads=8
tcp.connect-timeout=30000
tcp.backlog=1024
tcp.reader-idle-time=10  # 10秒无数据就断开连接
tcp.writer-idle-time=30
tcp.all-idle-time=90
```

### 分离模式（可选）
```properties
# TCP服务器配置
tcp.host=127.0.0.1
tcp.port=8888
tcp.unified-mode=false  # 禁用统一模式
# ... 其他TCP配置

# WebSocket服务器配置
websocket.host=127.0.0.1
websocket.port=9999
```

## 启动方式

1. 启动Spring Boot应用：
```bash
mvn spring-boot:run
```

2. 服务端会自动启动：

   **统一模式** (默认):
   - 单一端口：监听`tcp.port`指定的端口（默认8888）
   - TCP连接：直接连接到 `127.0.0.1:8888`
   - WebSocket连接：`ws://127.0.0.1:8888/ws`

   **分离模式** (设置`tcp.unified-mode=false`):
   - TCP服务器：监听`tcp.port`指定的端口（默认8888）
   - WebSocket服务器：监听`websocket.port`指定的端口（默认9999）

3. 可以通过HTTP API监控服务状态：
   - GET `/netty/status` - 获取服务状态
   - GET `/netty/connections` - 获取连接信息
   - POST `/netty/broadcast` - 广播消息

## 测试方式

### TCP客户端测试

1. 使用提供的测试客户端：
```java
// 运行 NettyClientTest.java
```

2. 或者使用telnet等工具连接：
```bash
telnet 127.0.0.1 8888
```

### WebSocket客户端测试

#### 方式1：使用内置测试页面

1. 启动服务后，访问：
   ```
   http://localhost:8080/websocket-test.html
   ```

2. 在页面中：
   - 点击 "Connect" 连接到WebSocket服务器
   - 输入用户名和密码，点击 "Login"
   - 发送聊天消息或心跳包

#### 方式2：使用在线工具

1. 访问：[https://www.wetools.com/websocket](https://www.wetools.com/websocket)

2. 连接地址：
   - **统一模式**: `ws://127.0.0.1:8888/ws`
   - **分离模式**: `ws://127.0.0.1:9999/ws`

3. 登录消息格式：
```json
{
  "type": "login",
  "data": {
    "username": "testUser",
    "password": "123456"
  },
  "timestamp": 1640995200000
}
```

4. 聊天消息格式：
```json
{
  "type": "chat",
  "data": {
    "content": "Hello World!",
    "to": null
  },
  "timestamp": 1640995200000
}
```

5. 心跳消息格式：
```json
{
  "type": "heartbeat",
  "data": "ping",
  "timestamp": 1640995200000
}
```

## 协议格式

```
+--------+--------+--------+--------+--------+--------+--------+--------+
| 魔数   | 版本   | 序列化 | 消息   | 序列号 | 数据长度| 消息体 |
| 4字节  | 1字节  | 1字节  | 1字节  | 4字节  | 4字节   | N字节  |
+--------+--------+--------+--------+--------+--------+--------+--------+
```

## 消息类型

- `0x01`: HEARTBEAT - 心跳消息
- `0x02`: LOGIN - 登录请求
- `0x03`: LOGOUT - 登出请求
- `0x04`: CHAT - 聊天消息
- `0x05`: RESPONSE - 响应消息

## 特性亮点

1. **高性能**: 基于Netty的异步非阻塞架构
2. **可靠性**: 完善的心跳检测和异常处理机制
3. **可扩展**: 模块化设计，易于扩展新的消息类型
4. **易监控**: 提供HTTP API进行服务监控和管理
5. **生产就绪**: 包含连接限制、优雅停机等生产环境必需功能