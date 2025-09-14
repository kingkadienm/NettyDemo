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

### 7. 心跳机制详解

#### 心跳超时配置

- **读超时**: 10秒内无任何数据则断开连接
- **写超时**: 30秒内无发送则主动发送心跳
- **全部超时**: 90秒读写全部空闲则发送心跳

#### TCP心跳流程

```
服务端检测到写超时 -> 发送PING心跳
客户端收到PING -> 自动回复PONG
服务端收到PONG -> 重置超时计数
10秒内无任何数据 -> 服务端关闭连接
```

#### WebSocket心跳流程

```
服务端检测到写超时 -> 发送{"type":"heartbeat","data":"ping"}
客户端收到ping -> 自动回复{"type":"heartbeat","data":"pong"}  
服务端收到pong -> 重置超时计数
10秒内无任何数据 -> 服务端关闭连接
```

#### 心跳失败处理

1. **超时检测**: IdleStateHandler监控读写空闲
2. **重试机制**: 心跳失败后等待3秒重试，最多3次
3. **连接清理**: 心跳失败达到阈值后主动关闭连接
4. **资源释放**: 清理用户会话和Channel资源

### 8. 开发调试指南

#### TCP协议调试

**使用Wireshark抓包:**

```bash
# 抓取本地8888端口的TCP包
wireshark -i lo -f "tcp port 8888"

# 分析二进制协议内容
1. 找到TCP流
2. 查看Raw数据
3. 按照协议格式解析各字段
```

**使用十六进制编辑器:**

```bash
# 查看二进制消息内容
xxd -g 1 message.bin
12 34 56 78 01 00 02 00 00 00 01 00 00 00 30 7b 22 75 73...
```

#### WebSocket协议调试

**使用浏览器开发者工具:**

1. 打开F12开发者工具
2. 切换到Network标签
3. 筛选WS (WebSocket)
4. 查看消息收发详情

**使用在线WebSocket测试工具:**

- [WebSocket Test Tool](https://www.websocket.org/echo.html)
- [WebSocket King](https://websocketking.com/)

#### 日志配置

```properties
# application.properties中配置日志级别
logging.level.com.wangzs.nettydemo=DEBUG
logging.level.io.netty=INFO
# 输出详细的协议解析日志
logging.level.com.wangzs.nettydemo.handler=TRACE
```

### 9. 部署和监控

#### 生产环境配置

**JVM参数优化:**

```bash
java -Xms2g -Xmx4g \
     -XX:+UseG1GC \
     -XX:MaxGCPauseMillis=100 \
     -XX:+HeapDumpOnOutOfMemoryError \
     -Dnetty.leakDetection.level=SIMPLE \
     -Dfile.encoding=UTF-8 \
     -jar netty-demo.jar
```

**系统参数调优:**

```bash
# 增加文件描述符限制
ulimit -n 65536

# 调整TCP参数
echo 65536 > /proc/sys/net/core/somaxconn
echo 1 > /proc/sys/net/ipv4/tcp_tw_reuse
```

#### 监控指标

**连接监控:**

- 当前活跃连接数
- 连接建立速率
- 连接断开速率
- 平均连接持续时间

**消息监控:**

- 消息发送TPS
- 消息接收TPS
- 消息处理延迟
- 消息队列积压

**系统监控:**

- CPU使用率
- 内存使用情况
- 网络I/O
- GC频率和耗时

#### 告警配置

```yaml
# Prometheus告警规则
groups:
  - name: netty-server
    rules:
      - alert: HighConnectionCount
        expr: netty_active_connections > 8000
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "连接数过高"

      - alert: HighMessageLatency
        expr: netty_message_process_duration_seconds > 1
        for: 2m
        labels:
          severity: critical
        annotations:
          summary: "消息处理延迟过高"
```

### 10. 优雅停机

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
    - POST `/netty/send/{userId}` - 向指定用户发送消息
    - GET `/netty/user/{userId}/online` - 检查用户是否在线
    - POST `/netty/user/{userId}/kick` - 踢出指定用户
    - POST `/netty/notification/broadcast` - 广播系统通知
    - POST `/netty/notification/maintenance` - 发送维护通知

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
    "password": "123456",
    "clientType": "web",
    "deviceId": "browser-uuid",
    "keepAlive": true
  },
  "timestamp": 1640995200000,
  "sequenceId": "login-001",
  "version": "1.0"
}
```

4. 聊天消息格式：

```json
{
  "type": "chat",
  "data": {
    "content": "Hello World!",
    "to": null,
    "messageType": "text",
    "extra": {
      "emoji": true,
      "mentions": [
        "@all"
      ]
    }
  },
  "timestamp": 1640995200000,
  "sequenceId": "chat-001"
}
```

5. 心跳消息格式：

```json
{
  "type": "heartbeat",
  "data": "ping",
  "timestamp": 1640995200000,
  "sequenceId": "heartbeat-001"
}
```

## 协议格式详解

本系统支持两种通信协议：TCP二进制协议和WebSocket JSON协议。两种协议共享相同的业务逻辑，但数据格式不同。

### 1. TCP二进制协议

#### 协议设计原理

- **高效性**: 使用二进制格式减少传输开销
- **完整性**: 包含魔数和长度字段确保数据完整性
- **扩展性**: 版本字段支持协议升级
- **可靠性**: 序列号支持请求响应匹配

#### 协议帧结构

```
+----------+----------+----------+----------+----------+----------+----------+
| 魔数     | 版本     | 序列化   | 消息类型 | 序列号   | 数据长度 | 消息体   |
| 4字节    | 1字节    | 1字节    | 1字节    | 4字节    | 4字节    | N字节    |
+----------+----------+----------+----------+----------+----------+----------+
|    Big Endian 字节序    |        Little Endian 字节序        |
```

#### 字段详细说明

| 字段名   | 长度  | 类型     | 范围/值       | 说明                            |
|-------|-----|--------|------------|-------------------------------|
| 魔数    | 4字节 | int    | 0x12345678 | 固定值，用于识别协议包和数据同步              |
| 版本号   | 1字节 | byte   | 1-255      | 协议版本，当前为1，支持向前兼容              |
| 序列化算法 | 1字节 | byte   | 0-255      | 0=JSON, 1=JDK, 2=ProtoBuf(预留) |
| 消息类型  | 1字节 | byte   | 1-255      | 业务消息类型，见消息类型表                 |
| 序列号   | 4字节 | int    | 0-2^31-1   | 请求序列号，用于请求响应匹配和去重             |
| 数据长度  | 4字节 | int    | 0-1048576  | 消息体字节长度，最大1MB                 |
| 消息体   | N字节 | byte[] | -          | 序列化后的业务数据                     |

#### 协议常量定义

```java
public interface Protocol {
    public static final int MAGIC_NUMBER = 0x12345678;  // 魔数
    public static final byte VERSION = 1;               // 版本号
    public static final int MAX_CONTENT_LENGTH = 1024 * 1024; // 最大内容长度1MB
    public static final int HEADER_LENGTH = 15;         // 协议头长度
}
```

#### 消息类型定义

| 类型值  | 消息类型         | 方向  | 说明          | 消息体类型                 |
|------|--------------|-----|-------------|-----------------------|
| 0x01 | HEARTBEAT    | 双向  | 心跳消息，保持连接活跃 | String("PING"/"PONG") |
| 0x02 | LOGIN        | C→S | 用户登录请求      | LoginRequest          |
| 0x03 | LOGOUT       | C→S | 用户登出请求      | String(username)      |
| 0x04 | CHAT         | C→S | 聊天消息发送      | ChatMessage           |
| 0x05 | RESPONSE     | S→C | 服务端响应消息     | ResponseMessage       |
| 0x06 | NOTIFICATION | S→C | 服务端推送通知     | NotificationMessage   |

#### 消息类型映射

系统使用MessageType枚举在TCP和WebSocket之间统一消息类型：

| 枚举值          | TCP码 | JSON字符串        | 说明   |
|--------------|------|----------------|------|
| HEARTBEAT    | 0x01 | "heartbeat"    | 心跳消息 |
| LOGIN        | 0x02 | "login"        | 登录请求 |
| LOGOUT       | 0x03 | "logout"       | 登出请求 |
| CHAT         | 0x04 | "chat"         | 聊天消息 |
| RESPONSE     | 0x05 | "response"     | 响应消息 |
| NOTIFICATION | 0x06 | "notification" | 通知消息 |
| ERROR        | 0x07 | "error"        | 错误消息 |

**JSON序列化支持:**

- 使用`@JsonValue`注解将枚举序列化为字符串
- 使用`@JsonCreator`注解支持从字符串反序列化
- 支持大小写不敏感的转换

#### 序列化算法详解

**JSON序列化 (type=0)**

- 优点：可读性强，调试方便，跨语言支持好
- 缺点：体积较大，解析性能较低
- 适用：开发调试阶段，小数据量场景

**JDK序列化 (type=1)**

- 优点：Java原生支持，序列化速度快
- 缺点：只支持Java，体积较大，版本兼容性差
- 适用：Java环境，对性能要求较高场景

#### 协议示例详解

**心跳包示例 (HEX格式):**

```
原始数据: "PING"
JSON序列化后: "PING" (4字节)

完整二进制包:
12 34 56 78  # 魔数
01           # 版本号
00           # JSON序列化
01           # HEARTBEAT类型
00 00 00 01  # 序列号=1
00 00 00 04  # 数据长度=4
50 49 4E 47  # "PING"的UTF-8编码

总长度: 15 + 4 = 19字节
```

**登录请求示例 (HEX格式):**

```
原始数据: LoginRequest{username="testUser", password="123456"}
JSON序列化后: {"username":"testUser","password":"123456"} (48字节)

完整二进制包:
12 34 56 78  # 魔数
01           # 版本号
00           # JSON序列化
02           # LOGIN类型
00 00 00 02  # 序列号=2
00 00 00 30  # 数据长度=48(0x30)
7B 22 75 73... # JSON数据的UTF-8编码

总长度: 15 + 48 = 63字节
```

#### 编解码实现原理

**编码流程 (MessageEncoder):**

```java
1.创建ByteBuf缓冲区
2.写入协议头字段（魔数、版本、序列化类型等）
        3.序列化消息体到字节数组
4.写入数据长度和消息体
5.返回完整的二进制数据包
```

**解码流程 (MessageDecoder):**

```java
1.基于LengthFieldBasedFrameDecoder解决粘包拆包
2.校验魔数和版本号
3.读取协议头字段
4.根据数据长度读取消息体
5.根据序列化类型反序列化消息体
6.构造Message对象返回
```

### 2. WebSocket JSON协议

WebSocket协议使用JSON格式的文本消息，结构简单易于调试。

#### 协议设计原理

- **易用性**: JSON格式人类可读，调试方便
- **兼容性**: 原生浏览器支持，无需特殊工具
- **灵活性**: 字段可选，易于扩展
- **跨语言**: 各种语言都有JSON支持

#### 消息格式

```json
{
  "type": "消息类型",
  "data": {
    // 具体数据内容
  },
  "timestamp": 1640995200000,
  "sequenceId": "optional-sequence-id",
  "version": "1.0",
  "compress": false
}
```

#### 字段说明

| 字段名        | 类型      | 必填 | 默认值   | 说明                                                           |
|------------|---------|----|-------|--------------------------------------------------------------|
| type       | String  | 是  | -     | 消息类型：login/logout/chat/heartbeat/response/error/notification |
| data       | Object  | 是  | {}    | 具体的业务数据，根据类型而定                                               |
| timestamp  | Long    | 是  | -     | 消息时间戳（毫秒），用于排序和去重                                            |
| sequenceId | String  | 否  | null  | 序列号，用于请求响应匹配                                                 |
| version    | String  | 否  | "1.0" | 协议版本号，支持向前兼容                                                 |
| compress   | Boolean | 否  | false | 是否压缩数据（预留字段）                                                 |

#### 各类型消息格式

**1. 登录消息 (login)**

```json
{
  "type": "login",
  "data": {
    "username": "testUser",
    // 用户名，2-20位
    "password": "123456",
    // 密码，4-50位
    "clientType": "web",
    // 客户端类型: web/mobile/desktop
    "deviceId": "browser-uuid",
    // 设备唯一标识
    "keepAlive": true
    // 是否保持长连接
  },
  "timestamp": 1640995200000,
  "sequenceId": "login-001"
}
```

**2. 登出消息 (logout)**

```json
{
  "type": "logout",
  "data": {
    "reason": "user_request"
    // 登出原因: user_request/timeout/server_shutdown
  },
  "timestamp": 1640995200000,
  "sequenceId": "logout-001"
}
```

**3. 聊天消息 (chat)**

```json
{
  "type": "chat",
  "data": {
    "content": "Hello World!",
    // 消息内容，最大1000字符
    "to": "targetUser",
    // 接收者，null或空字符串表示广播
    "from": "sender",
    // 发送者，服务端自动填充
    "messageType": "text",
    // 消息类型: text/image/file/system
    "extra": {
      // 额外信息（可选）
      "emoji": true,
      "mentions": [
        "@all"
      ]
    }
  },
  "timestamp": 1640995200000,
  "sequenceId": "chat-001"
}
```

**4. 心跳消息 (heartbeat)**

```json
{
  "type": "heartbeat",
  "data": "ping",
  // "ping" 或 "pong"
  "timestamp": 1640995200000,
  "sequenceId": "heartbeat-001"
}
```

**5. 响应消息 (response)**

```json
{
  "type": "response",
  "data": {
    "code": 200,
    // HTTP状态码: 200成功，400参数错误，401未授权，500服务器错误
    "message": "操作成功",
    // 提示信息，支持国际化
    "data": {
      // 附加数据（可选）
      "userId": "user123",
      "token": "jwt-token-here"
    },
    "requestId": "login-001"
    // 对应的请求ID
  },
  "timestamp": 1640995200001,
  "sequenceId": "response-001"
}
```

**6. 错误消息 (error)**

```json
{
  "type": "error",
  "data": {
    "code": "INVALID_MESSAGE_FORMAT",
    // 错误代码
    "message": "消息格式错误",
    // 错误描述
    "details": "Missing required field: type",
    // 详细信息
    "suggestion": "请检查消息格式"
    // 解决建议
  },
  "timestamp": 1640995200002
}
```

**7. 通知消息 (notification)**

```json
{
  "type": "notification",
  "data": {
    "title": "系统通知",
    "content": "服务器将在10分钟后维护",
    "level": "warning",
    // info/warning/error
    "category": "system",
    // system/chat/user
    "actions": [
      // 可操作按钮（可选）
      {
        "text": "确定",
        "action": "confirm"
      }
    ]
  },
  "timestamp": 1640995200003
}
```

### 3. 协议转换和处理流程

系统内部使用统一的消息对象，两种协议会自动转换：

```
TCP二进制 ←→ Message对象 ←→ WebSocket JSON
     ↑           ↓              ↑
  解码器      业务处理器       JSON解析
```

#### 协议检测原理

系统使用`ProtocolDetectionHandler`在单一端口上自动识别协议类型：

```java
// 检测逻辑
if(前4字节 ==0x12345678){
// TCP二进制协议
配置 TCP
Channel Pipeline
}else if(前数字节包含 "GET"或 "HTTP"){
// WebSocket 协议
配置 WebSocket
Channel Pipeline
}else{
        // 未知协议，关闭连接
        }
```

#### 消息对象统一化

所有协议最终转换为统一的`Message`对象：

```java
public class Message {
    private int magicNumber;        // 魔数（TCP専用）
    private byte version;           // 版本号
    private byte serializerType;    // 序列化类型
    private byte messageType;       // 消息类型
    private int sequenceId;         // 序列号
    private int length;             // 数据长度
    private Object body;            // 消息体
}
```

### 4. 错误处理机制

#### TCP协议错误处理

| 错误类型   | 检测机制      | 处理策略    | 日志级别  |
|--------|-----------|---------|-------|
| 魔数不匹配  | 解码器校验     | 立即关闭连接  | ERROR |
| 版本不支持  | 协议头校验     | 返回错误响应  | WARN  |
| 数据长度超限 | 长度字段检查    | 关闭连接    | ERROR |
| 序列化失败  | 解码阶段      | 返回错误响应  | WARN  |
| 消息类型未知 | 业务处理器     | 返回错误响应  | WARN  |
| 网络异常   | Netty异常捕获 | 自动重连/关闭 | ERROR |

#### WebSocket协议错误处理

| 错误类型     | 检测机制        | 处理策略      | 错误代码             |
|----------|-------------|-----------|------------------|
| JSON格式错误 | JSON解析器     | 返回ERROR响应 | INVALID_JSON     |
| 必填字段缺失   | 数据校验        | 返回ERROR响应 | MISSING_FIELD    |
| 消息类型未知   | 类型校验        | 返回ERROR响应 | UNKNOWN_TYPE     |
| 字段值超长    | 字段校验        | 返回ERROR响应 | FIELD_TOO_LONG   |
| 连接异常     | WebSocket异常 | 自动关闭连接    | CONNECTION_ERROR |

#### 错误响应格式

**TCP错误响应:**

```java
Message errorResponse = Message.builder()
        .messageType(MessageType.RESPONSE)
        .sequenceId(originalSequenceId)
        .body(ResponseMessage.error(500, "错误信息"))
        .build();
```

**WebSocket错误响应:**

```json
{
  "type": "error",
  "data": {
    "code": "INVALID_JSON",
    "message": "JSON格式错误",
    "details": "Unexpected character at position 15",
    "suggestion": "请检查JSON语法"
  },
  "timestamp": 1640995200000
}
```

#### 状态码定义

**HTTP标准状态码:**

- `200` - OK: 操作成功
- `400` - Bad Request: 请求参数错误
- `401` - Unauthorized: 认证失败
- `403` - Forbidden: 权限不足
- `404` - Not Found: 资源不存在
- `429` - Too Many Requests: 请求过于频繁
- `500` - Internal Server Error: 服务器内部错误
- `503` - Service Unavailable: 服务不可用

**自定义业务状态码:**

- `1001` - 用户名或密码错误
- `1002` - 用户已在线，被踢下线
- `1003` - 消息发送失败，接收者不存在
- `1004` - 消息内容超出长度限制
- `1005` - 心跳超时，连接即将关闭

#### 错误码定义

系统使用分类错误码管理，便于问题定位和处理：

**系统级错误 (1000-1999):**

- `1000` - 系统内部错误
- `1001` - 系统繁忙
- `1002` - 系统维护中
- `1003` - 服务不可用

**认证相关错误 (2000-2999):**

- `2000` - 认证失败
- `2001` - 需要登录
- `2002` - 权限不足
- `2004` - 用户名或密码错误

**参数相关错误 (3000-3999):**

- `3000` - 参数无效
- `3001` - 缺少必要参数
- `3002` - 参数长度超出限制
- `3003` - 格式不正确

**业务相关错误 (4000-4999):**

- `4000` - 用户不存在
- `4002` - 用户不在线
- `4003` - 消息发送失败

**协议相关错误 (5000-5999):**

- `5000` - 未知消息类型
- `5001` - JSON格式错误
- `5002` - 消息过大
- `5003` - 协议版本不匹配

**连接相关错误 (6000-6999):**

- `6000` - 连接超时
- `6002` - 连接数超过限制
- `6003` - 心跳超时

#### 枚举类型定义

系统使用类型安全的枚举替代魔法字符串：

**客户端类型 (ClientType):**

- `web` - 网页客户端
- `mobile` - 移动端客户端
- `desktop` - 桌面客户端
- `api` - API接口客户端

**聊天消息类型 (ChatMessageType):**

- `text` - 文本消息
- `image` - 图片消息
- `file` - 文件消息
- `system` - 系统消息
- `voice` - 语音消息
- `video` - 视频消息

**通知级别 (NotificationLevel):**

- `info` - 信息（优先级: 1）
- `warning` - 警告（优先级: 2）
- `error` - 错误（优先级: 3）
- `success` - 成功（优先级: 0）

**通知类别 (NotificationCategory):**

- `system` - 系统通知
- `chat` - 聊天通知
- `user` - 用户通知
- `maintenance` - 维护通知
- `security` - 安全通知

### 5. 性能特点和优化

| 特性    | TCP二进制协议 | WebSocket JSON协议 |
|-------|----------|------------------|
| 传输效率  | 高（二进制紧凑） | 中（JSON文本）        |
| 解析性能  | 高（直接二进制） | 中（JSON解析）        |
| 调试便利性 | 低（需要工具）  | 高（可读文本）          |
| 浏览器支持 | 无        | 原生支持             |
| 适用场景  | 高性能服务端   | Web前端、调试         |
| 压缩支持  | 可选二进制压缩  | JSON压缩           |
| 扩展性   | 版本字段支持   | JSON自然支持         |

### 6. 安全机制

#### 连接安全

- **连接数限制**: 单IP最大连接数限制
- **速率限制**: 消息发送频率限制
- **黑名单机制**: IP黑名单自动封禁
- **心跳检测**: 防止恶意长连接占用

#### 数据安全

- **输入验证**: 严格的参数类型和长度校验
- **SQL注入防护**: 使用参数化查询
- **XSS防护**: HTML转义处理
- **敏感信息**: 密码等敏感字段脱敏记录

#### 传输安全

- **WSS支持**: WebSocket over TLS
- **证书验证**: 服务端证书链验证
- **协议升级**: 支持从HTTP升级到HTTPS
