# gRPC 与 Protobuf 面试复习

---

## 一、gRPC 概述

### 1.1 什么是 gRPC

gRPC（gRPC Remote Procedure Call）是 Google 于 2015 年开源的高性能、通用的 RPC 框架。它基于 **HTTP/2** 协议进行传输，使用 **Protocol Buffers（Protobuf）** 作为默认的接口定义语言（IDL）和序列化格式。

核心特点：

- **高性能**：基于 HTTP/2 的多路复用和 Protobuf 的二进制序列化，吞吐量远超传统 REST + JSON 方案
- **多语言支持**：官方提供 Java、Go、Python、C++、C#、Node.js、Ruby、PHP 等十余种语言的 SDK，天然支持跨语言调用
- **强类型约束**：通过 `.proto` 文件定义接口契约，编译期即可发现类型不匹配的错误
- **流式通信**：原生支持客户端流、服务端流、双向流三种流式 RPC 模式
- **生态完善**：内置健康检查、负载均衡、拦截器、认证等微服务治理能力

### 1.2 gRPC 与 RESTful API 的定位区别

| 维度 | gRPC | RESTful API |
|------|------|-------------|
| 设计理念 | 面向服务/方法调用（RPC 风格） | 面向资源（Resource-Oriented） |
| 传输协议 | HTTP/2 | HTTP/1.1（也可用 HTTP/2） |
| 数据格式 | Protobuf（二进制） | JSON/XML（文本） |
| 接口定义 | `.proto` 文件强约束 | OpenAPI/Swagger（可选） |
| 代码生成 | 自动生成客户端/服务端桩代码 | 通常手工编写或用工具生成 |
| 浏览器支持 | 不直接支持（需 gRPC-Web） | 天然支持 |
| 典型场景 | 微服务间内部通信 | 对外暴露 API、前后端交互 |

> **面试要点**：gRPC 更适合微服务之间的高性能内部调用；RESTful 更适合面向外部客户端、浏览器的开放接口。二者并非对立关系，在实际架构中经常搭配使用——内部走 gRPC，对外走 REST Gateway。

---

## 二、HTTP/2 核心特性

gRPC 选择 HTTP/2 作为传输层协议，是其高性能的基础保障之一。理解 HTTP/2 的核心特性，有助于深入理解 gRPC 的工作原理。

### 2.1 多路复用（Multiplexing）

- 在同一个 TCP 连接上可以同时发送多个请求和响应，互不阻塞
- 每个请求/响应被拆分为多个 **帧（Frame）**，通过 **流（Stream）** 标识符区分归属
- 彻底解决了 HTTP/1.1 的 **队头阻塞（Head-of-Line Blocking）** 问题

### 2.2 头部压缩（HPACK）

- HTTP/2 使用 **HPACK** 算法对请求/响应头部进行压缩
- 维护客户端和服务端共享的 **静态表** 和 **动态表**，对重复出现的头部字段进行索引编码
- 相比 HTTP/1.1 每次都携带完整头部，显著减少了带宽消耗

### 2.3 服务端推送（Server Push）

- 服务端可以主动向客户端推送资源，无需客户端显式请求
- 在 gRPC 中，这一能力体现为 **Server Streaming RPC**

### 2.4 二进制分帧

- HTTP/2 将所有传输信息分割为更小的 **帧（Frame）**，并采用二进制编码
- 主要帧类型：HEADERS 帧、DATA 帧、SETTINGS 帧、PING 帧、GOAWAY 帧等
- 二进制格式比 HTTP/1.1 的文本格式解析效率更高

### 2.5 HTTP/1.1 vs HTTP/2 对比

| 特性 | HTTP/1.1 | HTTP/2 |
|------|----------|--------|
| 传输格式 | 文本 | 二进制 |
| 连接复用 | 需要多个 TCP 连接（或 Keep-Alive 串行复用） | 单连接多路复用 |
| 头部处理 | 每次完整发送，无压缩 | HPACK 压缩 |
| 队头阻塞 | 存在（应用层） | 解决（应用层，TCP 层仍存在） |
| 服务端推送 | 不支持 | 支持 |
| 流控制 | 无（依赖 TCP） | 流级别的流量控制 |
| 优先级 | 不支持 | 支持流优先级 |

---

## 三、Protocol Buffers（Protobuf）

### 3.1 什么是 Protobuf

Protocol Buffers 是 Google 开发的一种 **语言无关、平台无关** 的可扩展序列化协议。它既是一种 **IDL（接口定义语言）**，也是一种 **序列化格式**。

核心优势：

- **体积小**：采用二进制编码，序列化后的数据比 JSON 小 3~10 倍
- **速度快**：序列化/反序列化速度比 JSON 快 20~100 倍
- **强类型**：编译期检查类型安全
- **向后兼容**：支持平滑的 schema 演进
- **多语言支持**：通过 `protoc` 编译器自动生成目标语言代码

当前主流版本为 **proto3**（语法更简洁，去掉了 required 关键字）。

### 3.2 .proto 文件语法

#### 基本结构

```protobuf
// 指定语法版本
syntax = "proto3";

// 包声明
package com.example.grpc;

// Java 选项
option java_multiple_files = true;
option java_package = "com.example.grpc.user";
option java_outer_classname = "UserProto";

// 导入其他 proto 文件
import "google/protobuf/timestamp.proto";
```

#### message 定义

```protobuf
message User {
    int64 id = 1;                          // 字段编号
    string name = 2;
    string email = 3;
    UserStatus status = 4;                 // 枚举类型
    Address address = 5;                   // 嵌套消息
    repeated string tags = 6;             // 列表
    map<string, string> metadata = 7;     // Map
    optional string nickname = 8;         // 可选字段（proto3.15+）
    google.protobuf.Timestamp created_at = 9;  // 外部消息类型
}
```

#### 字段类型

**标量类型（Scalar Types）**：

| Protobuf 类型 | Java 类型 | 说明 |
|---------------|-----------|------|
| `double` | `double` | 双精度浮点 |
| `float` | `float` | 单精度浮点 |
| `int32` | `int` | 变长编码，负数效率低 |
| `int64` | `long` | 变长编码 |
| `sint32` | `int` | ZigZag 编码，适合负数 |
| `sint64` | `long` | ZigZag 编码 |
| `uint32` | `int` | 无符号变长编码 |
| `uint64` | `long` | 无符号变长编码 |
| `fixed32` | `int` | 固定 4 字节，值大于 2^28 时比 uint32 高效 |
| `fixed64` | `long` | 固定 8 字节 |
| `bool` | `boolean` | 布尔 |
| `string` | `String` | UTF-8 字符串 |
| `bytes` | `ByteString` | 字节数组 |

**枚举类型**：

```protobuf
enum UserStatus {
    UNKNOWN = 0;     // 必须有一个 0 值作为默认值
    ACTIVE = 1;
    INACTIVE = 2;
    BANNED = 3;
}
```

**嵌套消息**：

```protobuf
message Address {
    string province = 1;
    string city = 2;
    string street = 3;
    string zip_code = 4;
}
```

#### service 定义（RPC 方法）

```protobuf
service UserService {
    // 一元调用
    rpc GetUser(GetUserRequest) returns (GetUserResponse);

    // 服务端流
    rpc ListUsers(ListUsersRequest) returns (stream User);

    // 客户端流
    rpc UploadUsers(stream User) returns (UploadUsersResponse);

    // 双向流
    rpc Chat(stream ChatMessage) returns (stream ChatMessage);
}

message GetUserRequest {
    int64 id = 1;
}

message GetUserResponse {
    User user = 1;
}

message ListUsersRequest {
    int32 page_size = 1;
    string page_token = 2;
}

message UploadUsersResponse {
    int32 count = 1;
}

message ChatMessage {
    string sender = 1;
    string content = 2;
}
```

### 3.3 编码原理

#### Varint 编码

Protobuf 使用 **Varint（可变长度整数编码）** 来编码整数，小数值用更少的字节表示：

- 每个字节的最高位（MSB）为标志位：1 表示后面还有字节，0 表示当前是最后一个字节
- 值 1 只需 1 字节，值 300 需要 2 字节，值 150000 需要 3 字节
- 对于负数，`int32/int64` 会使用 10 字节（因为补码表示），因此负数较多时应使用 `sint32/sint64`（ZigZag 编码）

```
数值 150 的 Varint 编码过程：
150 = 10010110 (二进制)
拆分为 7 位一组（低位在前）：
  -> 0010110 | 0000001
加上 MSB 标志位：
  -> 10010110  00000001
十六进制：0x96 0x01（2 字节）
```

#### Tag-Length-Value（TLV）结构

Protobuf 的每个字段在编码时由三部分组成：

```
| Tag (field_number << 3 | wire_type) | [Length] | Value |
```

- **Tag**：由字段编号和线型（Wire Type）组合而成
- **Length**：仅在 Wire Type = 2（长度界定型，如 string、bytes、嵌套 message）时存在
- **Value**：实际数据

Wire Type 类型表：

| Wire Type | 含义 | 适用类型 |
|-----------|------|---------|
| 0 | Varint | int32, int64, uint32, uint64, sint32, sint64, bool, enum |
| 1 | 64-bit | fixed64, sfixed64, double |
| 2 | Length-delimited | string, bytes, 嵌套 message, repeated |
| 5 | 32-bit | fixed32, sfixed32, float |

#### 字段编号的重要性

- 字段编号在编码后的二进制数据中代替了字段名，因此 **字段编号一旦分配，不应更改**
- 编号 1~15 只需 1 字节的 Tag，16~2047 需要 2 字节，因此高频字段应使用 1~15 的编号
- 编号 19000~19999 是 Protobuf 内部保留的，不可使用

#### 为什么比 JSON 小

| 因素 | JSON | Protobuf |
|------|------|----------|
| 字段标识 | 完整字段名（字符串） | 字段编号（1~2 字节） |
| 数据格式 | 文本（如数字 `12345` 占 5 字节） | 二进制（Varint，占 2 字节） |
| 结构符号 | `{`, `}`, `:`, `,`, `"` 等冗余字符 | 无冗余字符 |
| 数值编码 | ASCII 字符表示 | Varint 等紧凑编码 |

### 3.4 向后/向前兼容

Protobuf 的核心设计目标之一就是 **schema 演进的兼容性**。

#### 新增字段

- **向后兼容**（旧代码读取新数据）：旧代码遇到未知字段编号会直接跳过（proto3 默认行为）
- **向前兼容**（新代码读取旧数据）：新增字段在旧数据中不存在，会使用默认值

```protobuf
// v1
message User {
    int64 id = 1;
    string name = 2;
}

// v2 —— 新增字段，完全兼容
message User {
    int64 id = 1;
    string name = 2;
    string email = 3;   // 新增
    int32 age = 4;       // 新增
}
```

#### 删除字段

- 删除字段后，旧编号 **不可复用**，否则会导致数据错乱
- 使用 `reserved` 关键字保护已删除字段的编号和名称

```protobuf
message User {
    reserved 3, 4;                   // 保留编号
    reserved "email", "age";         // 保留名称

    int64 id = 1;
    string name = 2;
}
```

#### 兼容性规则总结

| 操作 | 是否兼容 | 注意事项 |
|------|---------|---------|
| 新增字段 | 兼容 | 使用新编号 |
| 删除字段 | 兼容 | 编号用 reserved 保留 |
| 修改字段编号 | **不兼容** | 绝对禁止 |
| 修改字段类型 | 部分兼容 | 兼容类型间可互转（如 int32 <-> int64） |
| 修改字段名称 | 兼容 | 二进制编码只依赖编号 |
| 复用已删除的编号 | **不兼容** | 会导致数据解析错乱 |

---

## 四、gRPC 四种通信模式

### 4.1 Unary RPC（一元调用）

最基本的模式，类似于传统的 HTTP 请求-响应。客户端发送一个请求，服务端返回一个响应。

```protobuf
rpc GetUser(GetUserRequest) returns (GetUserResponse);
```

```
客户端 ──── 请求 ────> 服务端
客户端 <── 响应 ────── 服务端
```

**适用场景**：简单的查询、创建、更新操作。

### 4.2 Server Streaming RPC（服务端流）

客户端发送一个请求，服务端返回一个流式响应（多个消息）。

```protobuf
rpc ListUsers(ListUsersRequest) returns (stream User);
```

```
客户端 ──── 请求 ──────────> 服务端
客户端 <── 响应消息 1 ────── 服务端
客户端 <── 响应消息 2 ────── 服务端
客户端 <── 响应消息 3 ────── 服务端
客户端 <── 流结束标志 ────── 服务端
```

**适用场景**：
- 大量数据分页查询
- 实时日志/事件推送
- 股票行情推送
- 查询结果逐条返回

### 4.3 Client Streaming RPC（客户端流）

客户端流式发送多个消息，服务端收到全部后返回一个响应。

```protobuf
rpc UploadUsers(stream User) returns (UploadUsersResponse);
```

```
客户端 ──── 请求消息 1 ────> 服务端
客户端 ──── 请求消息 2 ────> 服务端
客户端 ──── 请求消息 3 ────> 服务端
客户端 ──── 流结束标志 ────> 服务端
客户端 <── 响应 ──────────── 服务端
```

**适用场景**：
- 文件分块上传
- 批量数据导入
- 传感器数据采集

### 4.4 Bidirectional Streaming RPC（双向流）

客户端和服务端都可以独立地流式发送消息，双方的流互不依赖。

```protobuf
rpc Chat(stream ChatMessage) returns (stream ChatMessage);
```

```
客户端 ──── 消息 A1 ────> 服务端
客户端 <── 消息 B1 ────── 服务端
客户端 ──── 消息 A2 ────> 服务端
客户端 ──── 消息 A3 ────> 服务端
客户端 <── 消息 B2 ────── 服务端
```

**适用场景**：
- 即时聊天
- 实时协作编辑
- 游戏数据同步
- 双向心跳监控

### 4.5 四种模式对比

| 模式 | 请求 | 响应 | 典型场景 | HTTP 类比 |
|------|------|------|---------|-----------|
| Unary | 单个 | 单个 | CRUD 操作 | 普通 HTTP 请求 |
| Server Streaming | 单个 | 流式（多个） | 数据推送、日志流 | SSE（Server-Sent Events） |
| Client Streaming | 流式（多个） | 单个 | 文件上传、批量导入 | 分块上传 |
| Bidirectional Streaming | 流式（多个） | 流式（多个） | 聊天、实时协作 | WebSocket |

---

## 五、gRPC 在 Java 中的使用

### 5.1 依赖与插件

#### Maven 依赖

```xml
<properties>
    <grpc.version>1.58.0</grpc.version>
    <protobuf.version>3.24.0</protobuf.version>
</properties>

<dependencies>
    <!-- gRPC 核心依赖 -->
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-netty-shaded</artifactId>
        <version>${grpc.version}</version>
    </dependency>
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-protobuf</artifactId>
        <version>${grpc.version}</version>
    </dependency>
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-stub</artifactId>
        <version>${grpc.version}</version>
    </dependency>

    <!-- Protobuf 运行时 -->
    <dependency>
        <groupId>com.google.protobuf</groupId>
        <artifactId>protobuf-java</artifactId>
        <version>${protobuf.version}</version>
    </dependency>

    <!-- Java 9+ 需要额外引入注解库 -->
    <dependency>
        <groupId>org.apache.tomcat</groupId>
        <artifactId>annotations-api</artifactId>
        <version>6.0.53</version>
        <scope>provided</scope>
    </dependency>
</dependencies>
```

#### protobuf-maven-plugin 配置

```xml
<build>
    <extensions>
        <extension>
            <groupId>kr.motd.maven</groupId>
            <artifactId>os-maven-plugin</artifactId>
            <version>1.7.1</version>
        </extension>
    </extensions>
    <plugins>
        <plugin>
            <groupId>org.xolstice.maven.plugins</groupId>
            <artifactId>protobuf-maven-plugin</artifactId>
            <version>0.6.1</version>
            <configuration>
                <protocArtifact>
                    com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}
                </protocArtifact>
                <pluginId>grpc-java</pluginId>
                <pluginArtifact>
                    io.grpc:protoc-gen-grpc-java:${grpc.version}:exe:${os.detected.classifier}
                </pluginArtifact>
            </configuration>
            <executions>
                <execution>
                    <goals>
                        <goal>compile</goal>
                        <goal>compile-custom</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

### 5.2 定义 .proto 文件

在 `src/main/proto/` 目录下创建 `user_service.proto`：

```protobuf
syntax = "proto3";

package user;

option java_multiple_files = true;
option java_package = "com.example.grpc.user";

message GetUserRequest {
    int64 id = 1;
}

message UserResponse {
    int64 id = 1;
    string name = 2;
    string email = 3;
}

service UserService {
    rpc GetUser(GetUserRequest) returns (UserResponse);
    rpc ListUsers(GetUserRequest) returns (stream UserResponse);
}
```

### 5.3 生成 Java 代码

执行 Maven 编译命令，自动生成 Java 代码：

```bash
mvn compile
```

生成的代码位于 `target/generated-sources/protobuf/` 目录下，主要包括：

- **消息类**：`GetUserRequest.java`、`UserResponse.java`（Protobuf 消息的 Java 表示）
- **Grpc 类**：`UserServiceGrpc.java`（包含服务端基类和客户端 Stub）

### 5.4 实现服务端

```java
public class UserServiceImpl extends UserServiceGrpc.UserServiceImplBase {

    @Override
    public void getUser(GetUserRequest request,
                        StreamObserver<UserResponse> responseObserver) {
        // 模拟从数据库查询
        UserResponse response = UserResponse.newBuilder()
                .setId(request.getId())
                .setName("张三")
                .setEmail("zhangsan@example.com")
                .build();

        // 返回响应
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void listUsers(GetUserRequest request,
                          StreamObserver<UserResponse> responseObserver) {
        // 服务端流式返回多个用户
        for (int i = 1; i <= 10; i++) {
            UserResponse user = UserResponse.newBuilder()
                    .setId(i)
                    .setName("用户" + i)
                    .setEmail("user" + i + "@example.com")
                    .build();
            responseObserver.onNext(user);
        }
        responseObserver.onCompleted();
    }
}
```

启动服务端：

```java
public class GrpcServer {
    public static void main(String[] args) throws Exception {
        Server server = ServerBuilder.forPort(9090)
                .addService(new UserServiceImpl())
                .build()
                .start();

        System.out.println("gRPC Server started on port 9090");

        // 添加 JVM 关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down gRPC server...");
            server.shutdown();
        }));

        server.awaitTermination();
    }
}
```

### 5.5 实现客户端

```java
public class GrpcClient {
    public static void main(String[] args) {
        // 创建 Channel
        ManagedChannel channel = ManagedChannelBuilder
                .forAddress("localhost", 9090)
                .usePlaintext()       // 非 TLS（开发环境）
                .build();

        // 创建同步阻塞 Stub
        UserServiceGrpc.UserServiceBlockingStub blockingStub =
                UserServiceGrpc.newBlockingStub(channel);

        // 一元调用
        GetUserRequest request = GetUserRequest.newBuilder()
                .setId(1L)
                .build();
        UserResponse response = blockingStub.getUser(request);
        System.out.println("User: " + response.getName());

        // 服务端流调用
        Iterator<UserResponse> users = blockingStub.listUsers(request);
        while (users.hasNext()) {
            UserResponse user = users.next();
            System.out.println("Stream User: " + user.getName());
        }

        // 关闭 Channel
        channel.shutdown();
    }
}
```

三种 Stub 类型：

| Stub 类型 | 创建方式 | 特点 |
|-----------|---------|------|
| `BlockingStub` | `newBlockingStub(channel)` | 同步阻塞，适合 Unary 和 Server Streaming |
| `FutureStub` | `newFutureStub(channel)` | 返回 `ListenableFuture`，仅支持 Unary |
| `Stub`（异步） | `newStub(channel)` | 完全异步回调，支持所有四种模式 |

### 5.6 拦截器（Interceptor）

gRPC 拦截器类似于 Servlet 中的 Filter 或 Spring 中的 Interceptor，可以在 RPC 调用前后插入横切逻辑。

#### 服务端拦截器

```java
public class ServerLogInterceptor implements ServerInterceptor {

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {

        String methodName = call.getMethodDescriptor().getFullMethodName();
        long startTime = System.currentTimeMillis();
        System.out.println("[Server] 开始调用: " + methodName);

        // 继续处理链
        ServerCall.Listener<ReqT> listener = next.startCall(call, headers);

        return new ForwardingServerCallListener.SimpleForwardingServerCallListener<ReqT>(listener) {
            @Override
            public void onComplete() {
                long cost = System.currentTimeMillis() - startTime;
                System.out.println("[Server] 调用完成: " + methodName + ", 耗时: " + cost + "ms");
                super.onComplete();
            }
        };
    }
}

// 注册拦截器
Server server = ServerBuilder.forPort(9090)
        .addService(ServerInterceptors.intercept(new UserServiceImpl(), new ServerLogInterceptor()))
        .build();
```

#### 客户端拦截器

```java
public class ClientAuthInterceptor implements ClientInterceptor {

    @Override
    public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
            MethodDescriptor<ReqT, RespT> method,
            CallOptions callOptions,
            Channel next) {

        return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
                next.newCall(method, callOptions)) {

            @Override
            public void start(Listener<RespT> responseListener, Metadata headers) {
                // 在请求头中添加认证信息
                headers.put(
                    Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER),
                    "Bearer my-token"
                );
                super.start(responseListener, headers);
            }
        };
    }
}

// 注册拦截器
ManagedChannel channel = ManagedChannelBuilder
        .forAddress("localhost", 9090)
        .intercept(new ClientAuthInterceptor())
        .usePlaintext()
        .build();
```

#### 拦截器常见用途

| 用途 | 说明 |
|------|------|
| 认证/鉴权 | 在 Metadata 中携带 Token，服务端校验 |
| 日志记录 | 记录方法名、耗时、参数摘要 |
| 链路追踪 | 传递 traceId/spanId（OpenTelemetry/Brave） |
| 限流/熔断 | 结合 Sentinel/Resilience4j 实现 |
| 指标采集 | Prometheus 指标埋点 |

---

## 六、gRPC 高级特性

### 6.1 超时与截止时间（Deadline）

gRPC 推荐使用 **Deadline**（绝对截止时间）而非 Timeout（相对超时时间），原因在于 Deadline 在跨服务调用链中可以自动传播和递减。

```java
// 客户端设置 Deadline
UserResponse response = blockingStub
        .withDeadlineAfter(5, TimeUnit.SECONDS)   // 5 秒超时
        .getUser(request);
```

```java
// 服务端检查 Deadline 是否已过期
@Override
public void getUser(GetUserRequest request,
                    StreamObserver<UserResponse> responseObserver) {
    if (Context.current().isCancelled()) {
        responseObserver.onError(Status.CANCELLED
                .withDescription("Request cancelled by client")
                .asRuntimeException());
        return;
    }
    // 正常处理...
}
```

> **面试要点**：Deadline 会随 RPC 调用链自动传播。例如 A -> B -> C，A 设置 Deadline 为 5 秒，B 处理花了 2 秒后调用 C，那么 C 的 Deadline 自动变为 3 秒。

### 6.2 元数据（Metadata）传递

Metadata 相当于 HTTP 的 Header，用于传递与业务无关的附加信息（认证令牌、追踪 ID、租户 ID 等）。

```java
// 客户端发送 Metadata
Metadata metadata = new Metadata();
metadata.put(
    Metadata.Key.of("x-request-id", Metadata.ASCII_STRING_MARSHALLER),
    UUID.randomUUID().toString()
);
metadata.put(
    Metadata.Key.of("x-tenant-id", Metadata.ASCII_STRING_MARSHALLER),
    "tenant-001"
);

// 通过 MetadataUtils 附加到 Stub
UserServiceGrpc.UserServiceBlockingStub stubWithMetadata =
    MetadataUtils.attachHeaders(blockingStub, metadata);
```

```java
// 服务端读取 Metadata
@Override
public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
        ServerCall<ReqT, RespT> call, Metadata headers,
        ServerCallHandler<ReqT, RespT> next) {

    String requestId = headers.get(
        Metadata.Key.of("x-request-id", Metadata.ASCII_STRING_MARSHALLER));
    System.out.println("Request ID: " + requestId);

    return next.startCall(call, headers);
}
```

### 6.3 错误处理（Status Code）

gRPC 定义了一套标准的状态码体系，类似于 HTTP 状态码但语义更精确：

| Status Code | 含义 | HTTP 等价 |
|-------------|------|-----------|
| `OK` (0) | 成功 | 200 |
| `CANCELLED` (1) | 调用被取消 | 499 |
| `UNKNOWN` (2) | 未知错误 | 500 |
| `INVALID_ARGUMENT` (3) | 参数无效 | 400 |
| `DEADLINE_EXCEEDED` (4) | 超时 | 504 |
| `NOT_FOUND` (5) | 资源不存在 | 404 |
| `ALREADY_EXISTS` (6) | 资源已存在 | 409 |
| `PERMISSION_DENIED` (7) | 权限不足 | 403 |
| `RESOURCE_EXHAUSTED` (8) | 资源耗尽（限流） | 429 |
| `UNAUTHENTICATED` (16) | 未认证 | 401 |
| `UNAVAILABLE` (14) | 服务不可用 | 503 |
| `UNIMPLEMENTED` (12) | 方法未实现 | 501 |
| `INTERNAL` (13) | 内部错误 | 500 |

```java
// 服务端返回错误
responseObserver.onError(Status.NOT_FOUND
        .withDescription("User not found: id=" + request.getId())
        .asRuntimeException());

// 携带详细错误信息（Rich Error Model）
StatusRuntimeException exception = Status.INVALID_ARGUMENT
        .withDescription("Invalid user ID")
        .asRuntimeException();
```

### 6.4 负载均衡

#### 客户端负载均衡

gRPC 内置了客户端负载均衡机制，由 **NameResolver**（服务发现）和 **LoadBalancer**（负载均衡策略）两个组件协作完成。

```
 NameResolver（DNS/Consul/Nacos）
        |
        v
   地址列表 [addr1, addr2, addr3]
        |
        v
   LoadBalancer（round_robin / pick_first）
        |
        v
   选择一个 SubChannel 发送请求
```

```java
// 使用 round_robin 策略
ManagedChannel channel = ManagedChannelBuilder
        .forTarget("dns:///my-service.default.svc.cluster.local:9090")
        .defaultLoadBalancingPolicy("round_robin")
        .usePlaintext()
        .build();
```

内置策略：
- **pick_first**（默认）：选择第一个可用地址，主备模式
- **round_robin**：轮询所有地址

#### 代理端负载均衡

通过 L7 代理（如 Envoy、Nginx）或 Service Mesh 实现：

- **Envoy**：原生支持 gRPC 负载均衡，是 Istio 的数据面
- **Nginx**：1.13.10+ 支持 gRPC 代理（`grpc_pass`）
- **优势**：客户端无感知，集中管理，支持更丰富的负载均衡算法

### 6.5 健康检查

gRPC 定义了标准的 **Health Checking Protocol**（`grpc.health.v1.Health`），使得负载均衡器和编排系统可以探测服务的健康状态。

```java
// 服务端注册健康检查服务
HealthStatusManager healthManager = new HealthStatusManager();

Server server = ServerBuilder.forPort(9090)
        .addService(new UserServiceImpl())
        .addService(healthManager.getHealthService())   // 注册健康检查
        .build()
        .start();

// 设置服务状态
healthManager.setStatus("user.UserService",
        HealthCheckResponse.ServingStatus.SERVING);
```

健康状态枚举：

| 状态 | 说明 |
|------|------|
| `UNKNOWN` | 未知状态 |
| `SERVING` | 正常服务中 |
| `NOT_SERVING` | 不可用 |
| `SERVICE_UNKNOWN` | 服务未注册 |

---

## 七、gRPC vs RESTful vs Dubbo

### 综合对比表

| 维度 | gRPC | RESTful | Dubbo |
|------|------|---------|-------|
| **传输协议** | HTTP/2 | HTTP/1.1 / HTTP/2 | TCP（自定义协议）/ Triple（HTTP/2） |
| **序列化** | Protobuf（二进制） | JSON / XML（文本） | Hessian2 / Protobuf / JSON |
| **IDL** | `.proto` 文件（强约束） | OpenAPI（可选） | Java 接口（强约束） |
| **性能** | 高（二进制 + HTTP/2 多路复用） | 中（文本 + 文本解析开销） | 高（TCP 长连接 + 二进制） |
| **跨语言** | 原生支持 10+ 种语言 | 天然支持（HTTP 是通用协议） | 主要面向 Java（Triple 协议扩展了跨语言能力） |
| **流式通信** | 原生四种流模式 | 不原生支持（需 SSE/WebSocket） | Triple 协议支持流式 |
| **浏览器支持** | 需要 gRPC-Web 代理 | 天然支持 | 不直接支持 |
| **服务治理** | 拦截器、健康检查、Deadline | 需框架支持（Spring Cloud） | 内置丰富治理能力（注册发现、路由、熔断） |
| **学习曲线** | 中高（需学习 Protobuf、HTTP/2） | 低 | 中（需学习 Dubbo 体系） |
| **生态** | CNCF 生态、Service Mesh 友好 | 最广泛 | 阿里/Apache 生态 |
| **调试便捷性** | 较难（二进制，需专用工具如 grpcurl） | 简单（cURL、Postman 即可） | 较难（需 Dubbo Admin） |

### 选择建议

| 场景 | 推荐方案 |
|------|---------|
| 面向浏览器/移动端的 API | RESTful |
| 微服务间的高性能内部通信 | gRPC |
| Java 技术栈、需要丰富治理能力 | Dubbo |
| 多语言微服务架构 | gRPC |
| Service Mesh 架构 | gRPC（与 Envoy/Istio 天然兼容） |
| 对外开放的第三方 API | RESTful |
| 需要流式通信的场景 | gRPC |

---

## 八、gRPC 在微服务中的应用

### 8.1 与 Spring Boot 集成

社区提供了 `grpc-spring-boot-starter`（常用的有 `net.devh:grpc-spring-boot-starter`），可以将 gRPC 无缝集成到 Spring Boot 应用中。

```xml
<!-- 依赖引入 -->
<dependency>
    <groupId>net.devh</groupId>
    <artifactId>grpc-server-spring-boot-starter</artifactId>
    <version>2.15.0.RELEASE</version>
</dependency>
<dependency>
    <groupId>net.devh</groupId>
    <artifactId>grpc-client-spring-boot-starter</artifactId>
    <version>2.15.0.RELEASE</version>
</dependency>
```

```yaml
# application.yml
grpc:
  server:
    port: 9090
  client:
    user-service:
      address: 'static://localhost:9090'
      negotiationType: plaintext
```

```java
// 服务端 —— 使用 @GrpcService 注解
@GrpcService
public class UserGrpcService extends UserServiceGrpc.UserServiceImplBase {

    @Autowired
    private UserRepository userRepository;

    @Override
    public void getUser(GetUserRequest request,
                        StreamObserver<UserResponse> responseObserver) {
        User user = userRepository.findById(request.getId());
        // 构建响应...
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }
}
```

```java
// 客户端 —— 使用 @GrpcClient 注入 Stub
@Service
public class UserClientService {

    @GrpcClient("user-service")
    private UserServiceGrpc.UserServiceBlockingStub userStub;

    public UserResponse getUser(long id) {
        return userStub.getUser(
            GetUserRequest.newBuilder().setId(id).build());
    }
}
```

### 8.2 与 Kubernetes 集成

- Kubernetes 原生支持 **gRPC 健康检查**（1.24+ 版本的 `grpc` 探针类型）
- 可以在 Pod 的 `livenessProbe` 和 `readinessProbe` 中直接配置 gRPC 健康检查

```yaml
apiVersion: v1
kind: Pod
spec:
  containers:
    - name: my-grpc-service
      ports:
        - containerPort: 9090
      livenessProbe:
        grpc:
          port: 9090
        initialDelaySeconds: 10
        periodSeconds: 5
      readinessProbe:
        grpc:
          port: 9090
        initialDelaySeconds: 5
        periodSeconds: 3
```

- **注意**：Kubernetes 的 Service 默认基于 L4（TCP）负载均衡，对于 gRPC 的 HTTP/2 长连接可能导致负载不均。解决方案：
  - 使用客户端负载均衡（`round_robin`）
  - 使用 Headless Service + 客户端 DNS 解析
  - 引入 Service Mesh（Istio/Linkerd）

### 8.3 与 Service Mesh（Istio/Envoy）

gRPC 基于 HTTP/2，与 Service Mesh 天然兼容：

- **Envoy** 原生支持 gRPC 协议的 L7 路由、负载均衡、流量控制
- **Istio** 可以透明地为 gRPC 服务提供 mTLS、流量管理、可观测性
- 无需修改应用代码，通过 Sidecar 代理即可获得以下能力：
  - 自动重试
  - 超时控制
  - 熔断
  - 金丝雀发布
  - 链路追踪（Zipkin/Jaeger）

### 8.4 Dubbo 3.x Triple 协议

Dubbo 3.x 引入了 **Triple 协议**，基于 HTTP/2 构建，**兼容 gRPC 协议**：

- Triple 协议可以与标准 gRPC 客户端/服务端互通
- 在保留 Dubbo 强大的服务治理能力的同时，获得了跨语言和 Mesh 友好的特性
- Dubbo 3.x 推荐使用 Triple 作为默认协议

```java
// Dubbo 3.x 使用 Triple 协议
@DubboService(protocol = "tri")
public class UserServiceImpl implements UserService {
    // ...
}
```

---

## 九、面试高频问题

### Q1：gRPC 和 REST 的区别是什么？什么场景下选择 gRPC？

**回答要点**：
- REST 面向资源，使用 HTTP/1.1 + JSON，可读性好，浏览器友好，适合对外 API
- gRPC 面向方法调用，使用 HTTP/2 + Protobuf，性能高，支持流式通信，适合微服务内部通信
- gRPC 通过 `.proto` 文件强约束接口契约，代码生成保证类型安全
- 选择 gRPC 的典型场景：微服务间高频调用、对延迟敏感、需要流式通信、多语言技术栈

### Q2：Protobuf 为什么比 JSON 更快更小？

**回答要点**：
- **更小**：使用字段编号替代字段名（1~2 字节 vs 多字节字符串）；整数用 Varint 编码而非 ASCII 文本；无冗余分隔符
- **更快**：二进制格式直接映射内存结构，无需文本解析；编译期生成高效的序列化/反序列化代码；无需运行时反射
- **代价**：人类不可读，调试需要专用工具；需要 `.proto` 文件和代码生成步骤

### Q3：gRPC 的四种通信模式分别适用于什么场景？

**回答要点**：
- **Unary**：最常用，等价于普通请求-响应，适合 CRUD 操作
- **Server Streaming**：服务端持续推送数据，适合实时行情、日志流、大结果集分批返回
- **Client Streaming**：客户端持续发送数据，适合文件分块上传、批量数据导入、传感器数据采集
- **Bidirectional Streaming**：双向实时交互，适合聊天、实时协作、游戏同步

### Q4：gRPC 如何实现服务发现和负载均衡？

**回答要点**：
- **客户端负载均衡**：NameResolver 负责服务发现（解析服务名为地址列表），LoadBalancer 负责选择目标地址（内置 pick_first 和 round_robin 策略）
- **代理端负载均衡**：通过 Envoy/Nginx 等 L7 代理实现，客户端无感知
- **Service Mesh**：Istio Sidecar 透明代理，提供更丰富的流量管理能力
- **注意**：Kubernetes 默认的 L4 Service 对 gRPC 的 HTTP/2 长连接可能导致负载不均，需要使用客户端负载均衡或 Service Mesh

### Q5：Protobuf 的字段编号为什么不能修改和复用？

**回答要点**：
- Protobuf 的二进制编码使用 **字段编号**（而非字段名）来标识字段
- 修改编号 = 改变了二进制数据中字段的身份标识，已编码的旧数据将无法正确解析
- 复用已删除字段的编号，可能导致旧数据中该编号对应的值被错误地解读为新字段的值，造成数据错乱
- 正确做法：使用 `reserved` 关键字保留已删除字段的编号，永不复用

### Q6：gRPC 的 Deadline 机制与 HTTP 超时有什么区别？

**回答要点**：
- HTTP 超时是每一跳独立设置的相对时间，不会跨服务传播
- gRPC 的 Deadline 是一个绝对时间点，会 **随调用链自动传播和递减**
- 例如：A 设置 Deadline 为 5 秒，A 调用 B 花了 2 秒，B 再调用 C 时 Deadline 自动变为 3 秒
- 这种机制避免了下游服务在上游已超时的情况下仍然继续执行无意义的计算，有效防止级联资源浪费
- 超时后返回 `DEADLINE_EXCEEDED` 状态码

### Q7：在 Kubernetes 环境中使用 gRPC 有哪些注意事项？

**回答要点**：
- gRPC 基于 HTTP/2 长连接，默认的 Kubernetes Service（L4 负载均衡）只在连接建立时分配后端 Pod，后续所有请求都走同一连接，导致负载不均
- 解决方案：(1) 使用 Headless Service + 客户端负载均衡（round_robin）；(2) 引入 Service Mesh（Istio/Linkerd）在 L7 层做负载均衡；(3) 使用 Envoy 作为 gRPC 代理
- Kubernetes 1.24+ 原生支持 gRPC 健康检查探针，可直接配置 `grpc` 类型的 `livenessProbe` 和 `readinessProbe`

---

## 十、知识点速记卡片

| 知识点 | 要点 |
|--------|------|
| gRPC 全称 | gRPC Remote Procedure Call |
| 底层协议 | HTTP/2 |
| 默认序列化 | Protocol Buffers（Protobuf） |
| 四种通信模式 | Unary / Server Streaming / Client Streaming / Bidirectional Streaming |
| Protobuf 编码核心 | Varint + TLV（Tag-Length-Value） |
| 字段编号 1~15 | 仅需 1 字节 Tag，适合高频字段 |
| 兼容性核心规则 | 编号不可修改、不可复用，新增字段用新编号 |
| 三种 Stub | BlockingStub / FutureStub / AsyncStub |
| Deadline 特性 | 绝对时间，跨调用链自动传播递减 |
| 健康检查协议 | `grpc.health.v1.Health` |
| Spring Boot 集成 | `net.devh:grpc-spring-boot-starter` |
| Dubbo 兼容 | Dubbo 3.x Triple 协议兼容 gRPC |
| K8s 负载均衡问题 | HTTP/2 长连接导致 L4 LB 负载不均 |
| 与 Service Mesh | 基于 HTTP/2，与 Envoy/Istio 天然兼容 |
