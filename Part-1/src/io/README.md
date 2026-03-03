# Java IO 知识体系索引

> Day-1 / src / io — Java 后端面试 IO 专题复习

---

## 文件索引

| # | 文件 | 主题 | 层级 | 关联知识 |
|---|------|------|------|----------|
| 1 | [ByteStreamDemo.java](#1-bytestreamdemojava) | BIO 字节流 | 基础 | InputStream/OutputStream 体系 |
| 2 | [CharStreamDemo.java](#2-charstreamdemojava) | BIO 字符流 | 基础 | Reader/Writer 体系、编码问题 |
| 3 | [DecoratorPatternDemo.java](#3-decoratorpatterndemojava) | IO 中的装饰器模式 | 设计模式 | FilterInputStream、开闭原则 |
| 4 | [NIOBufferDemo.java](#4-niobufferdemojava) | NIO Buffer | NIO 核心 | capacity/limit/position/mark |
| 5 | [NIOChannelDemo.java](#5-niochanneldemojava) | NIO Channel | NIO 核心 | FileChannel、零拷贝、内存映射 |
| 6 | [NIOSelectorDemo.java](#6-nioselectordemojava) | NIO Selector 多路复用 | NIO 核心 | epoll、Reactor 模式 |
| 7 | [ZeroCopyDemo.java](#7-zerocopydemojava) | 零拷贝 | 性能优化 | sendfile、mmap、Kafka |
| 8 | [AIOFileDemo.java](#8-aiofiledemojava) | AIO 异步文件操作 | AIO | Future、CompletionHandler |
| 9 | [AIONetworkDemo.java](#9-aionetworkdemojava) | AIO 异步网络编程 | AIO | Proactor 模式、IOCP |

---

## 知识体系全景图

```
Java IO 体系
├── BIO (同步阻塞)
│   ├── 字节流 ──────── [1] ByteStreamDemo
│   │   ├── FileInputStream / FileOutputStream
│   │   ├── BufferedInputStream / BufferedOutputStream
│   │   ├── ByteArrayInputStream / ByteArrayOutputStream
│   │   ├── DataInputStream / DataOutputStream
│   │   └── ObjectInputStream / ObjectOutputStream（序列化）
│   ├── 字符流 ──────── [2] CharStreamDemo
│   │   ├── FileReader / FileWriter
│   │   ├── BufferedReader / BufferedWriter
│   │   ├── InputStreamReader / OutputStreamWriter（桥接流）
│   │   ├── PrintWriter
│   │   └── StringReader / StringWriter
│   └── 设计模式 ────── [3] DecoratorPatternDemo
│       └── 装饰器模式：FilterInputStream 为基类，灵活组合功能
│
├── NIO (同步非阻塞, JDK 1.4)
│   ├── Buffer ─────── [4] NIOBufferDemo
│   │   └── 核心属性: capacity / limit / position / mark
│   ├── Channel ────── [5] NIOChannelDemo
│   │   └── FileChannel / SocketChannel / ServerSocketChannel
│   ├── Selector ───── [6] NIOSelectorDemo
│   │   └── 多路复用: 一个线程管理多个 Channel
│   └── 零拷贝 ────── [7] ZeroCopyDemo
│       ├── transferTo/transferFrom (sendfile)
│       └── MappedByteBuffer (mmap)
│
└── AIO (异步非阻塞, JDK 7)
    ├── 文件异步 ────── [8] AIOFileDemo
    │   ├── Future 方式
    │   └── CompletionHandler 回调方式
    └── 网络异步 ────── [9] AIONetworkDemo
        ├── AsynchronousServerSocketChannel
        ├── AsynchronousSocketChannel
        └── AsynchronousChannelGroup
```

---

## 各文件知识点详解

### 1. ByteStreamDemo.java

**主题**: BIO 字节流基础

**核心知识点**:
- `InputStream` / `OutputStream` 是所有字节流的抽象基类
- 处理单位是 **byte (8 bit)**，适用于所有文件类型（图片、音视频、二进制）
- `read()` 返回 -1 表示流结束
- 必须关闭资源，推荐 **try-with-resources**

**覆盖的流类型**:
| 流 | 用途 |
|----|------|
| FileInputStream / FileOutputStream | 文件读写基础 |
| BufferedInputStream / BufferedOutputStream | 8KB 内部缓冲区，减少系统调用 |
| ByteArrayInputStream / ByteArrayOutputStream | 内存中操作字节，用于深拷贝/数据转换 |
| DataInputStream / DataOutputStream | 读写基本数据类型（int, double, boolean, UTF） |
| ObjectInputStream / ObjectOutputStream | 对象序列化/反序列化 |

**面试高频题**:
- `BufferedInputStream` 为什么快？ → 内部 8KB 缓冲区减少系统调用
- `serialVersionUID` 的作用？ → 反序列化时校验类版本一致性
- `transient` 关键字？ → 标记的字段不参与序列化

---

### 2. CharStreamDemo.java

**主题**: BIO 字符流基础 + 编码问题

**核心知识点**:
- `Reader` / `Writer` 是所有字符流的基类
- 处理单位是 **char (16 bit)**，只适用于纯文本文件
- 字符流内部自带缓冲，字节流需手动包装
- **桥接流** `InputStreamReader` / `OutputStreamWriter` 是字节流与字符流的桥梁

**覆盖的流类型**:
| 流 | 用途 |
|----|------|
| FileReader / FileWriter | 基础字符读写（使用系统默认编码） |
| BufferedReader / BufferedWriter | 缓冲 + `readLine()` 逐行读取 |
| InputStreamReader / OutputStreamWriter | **桥接流**，可指定编码 |
| PrintWriter | 便捷输出，支持 `printf`，可 auto-flush |
| StringReader / StringWriter | 内存中操作字符串 |

**面试高频题**:
- 字节流 vs 字符流区别？ → 单位、适用场景、缓冲、编码
- 如何解决乱码？ → `InputStreamReader` 指定正确编码
- 编码/解码必须使用相同字符集

---

### 3. DecoratorPatternDemo.java

**主题**: 装饰器模式在 Java IO 中的应用

**核心知识点**:
- **装饰器模式**：动态给对象添加额外职责，避免继承导致的类爆炸
- IO 中的装饰器结构：
  - `InputStream` → 抽象组件 (Component)
  - `FileInputStream` → 具体组件 (ConcreteComponent)
  - `FilterInputStream` → 装饰器基类 (Decorator)
  - `BufferedInputStream` / `DataInputStream` → 具体装饰器
- 装饰器链可自由组合：`new DataOutputStream(new BufferedOutputStream(new FileOutputStream(...)))`

**代码亮点**:
- 自定义装饰器 `CountingInputStream`（统计读取字节数）
- 自定义装饰器 `UpperCaseInputStream`（大写转换）
- 常见最佳实践组合清单

**面试高频题**:
- 为什么 IO 用装饰器而不用继承？ → 避免组合爆炸，符合开闭原则
- `FilterInputStream` 的作用？ → 装饰器基类，所有装饰器流的父类

**如何区分基类与装饰类？**

核心判断标准：**构造函数里有没有同类型参数**

| 特征 | 基类（被装饰者） | 装饰类 |
|------|-----------------|--------|
| 构造函数参数 | 接收数据源（文件路径、byte[] 等） | 接收同类型对象（InputStream） |
| 能否独立使用 | 能，自身就是数据源 | 不能，必须包装一个已有对象 |
| 持有同类型字段 | 无 | 有（`protected volatile InputStream in;`） |
| 职责 | 提供原始数据 | 增强/扩展已有行为 |

```
InputStream                         ← Component（抽象组件）
├── FileInputStream                 ← ConcreteComponent（基类/被装饰者）
├── ByteArrayInputStream            ← ConcreteComponent（基类/被装饰者）
│
└── FilterInputStream               ← Decorator（装饰器基类）
    ├── BufferedInputStream         ← ConcreteDecorator（具体装饰器）
    ├── DataInputStream             ← ConcreteDecorator（具体装饰器）
    └── 自定义装饰器...
```

`FilterInputStream` 作为装饰器基类的三个标志性特征：
1. **继承了 `InputStream`**（和被装饰者同一类型）
2. **持有一个 `InputStream` 字段**（包装被装饰者）
3. **默认实现是直接委托给内部对象**（子类选择性重写来增强）

> **一句话判断法**：看构造函数——接收"原材料"（文件、字节数组）的是基类，接收"同类型对象"的是装饰类。

**装饰器模式 vs 代理模式**（结构几乎一样，区别在设计意图）：

| 维度 | 装饰器模式 | 代理模式 |
|------|-----------|---------|
| 意图 | 动态增强功能 | 控制访问 |
| 对象创建 | 由客户端组合 | 由代理内部创建/管理 |
| 层数 | 可多层嵌套 | 通常一层 |
| 典型场景 | Java IO | Spring AOP、RPC 远程代理 |

---

### 4. NIOBufferDemo.java

**主题**: NIO Buffer 的核心机制

**核心知识点**:
- Buffer 四大核心属性：`capacity >= limit >= position >= mark`
- 状态切换方法：
  - `flip()`：写→读，`limit=position, position=0`
  - `clear()`：逻辑清空，`position=0, limit=capacity`（数据仍在）
  - `compact()`：保留未读数据移到开头，继续写入
  - `mark()` / `reset()`：标记/回到标记位置
- **直接缓冲区 vs 非直接缓冲区**：
  - `allocate()` → 堆内存，分配快，受 GC 管理
  - `allocateDirect()` → 堆外直接内存，IO 效率高（零拷贝），不受 GC 管理

**面试高频题**:
- `flip()` 和 `clear()` 的区别？
- 什么时候用直接缓冲区？ → 大文件 IO、长期存在的 buffer
- Buffer 的 `slice()` 与原 buffer 共享数据

---

### 5. NIOChannelDemo.java

**主题**: NIO Channel 读写与高级特性

**核心知识点**:
- Channel 是**双向的**（Stream 是单向的），必须配合 Buffer 使用
- `FileChannel` 不能设为非阻塞模式
- **Scatter/Gather**：一个 Channel 分散到多个 Buffer / 多个 Buffer 聚集写入一个 Channel
- **transferTo/transferFrom**：Channel 间传输，底层用 sendfile 实现零拷贝
- **MappedByteBuffer**：内存映射文件，直接操作内存即操作文件
- **FileLock**：文件锁（进程级别，非线程级别）

**面试高频题**:
- Channel 和 Stream 的区别？ → 双向 vs 单向，必须配合 Buffer
- `transferTo` 实现原理？ → 底层 sendfile 系统调用
- MappedByteBuffer 的优势？ → 无需系统调用，适合随机访问大文件

---

### 6. NIOSelectorDemo.java

**主题**: NIO 多路复用 Selector

**核心知识点**:
- Selector 是多路复用器，**一个线程管理多个 Channel**
- 底层依赖 OS：Linux → epoll，MacOS → kqueue，Windows → select
- SelectionKey 四种事件：`OP_ACCEPT(16)` / `OP_CONNECT(8)` / `OP_READ(1)` / `OP_WRITE(4)`
- 事件循环核心流程：`open → register → select → selectedKeys → 处理 → remove`
- `iterator.remove()` 必须手动调用，否则重复处理

**面试高频题**:
- BIO vs NIO vs AIO 对比？ → 同步阻塞 / 同步非阻塞 / 异步非阻塞
- select vs poll vs epoll？ → fd 限制 / 无限制但遍历 / 事件驱动
- Netty 为什么比原生 NIO 好？ → 修复 epoll bug、API 简洁、内存管理

---

### 7. ZeroCopyDemo.java

**主题**: 零拷贝原理与性能对比

**核心知识点**:
- 传统 IO：4 次拷贝 + 4 次上下文切换（磁盘→内核→用户→Socket→网卡）
- **sendfile**（transferTo）：2 次 DMA 拷贝 + 2 次上下文切换，数据不经过用户空间
- **mmap**（MappedByteBuffer）：文件映射到进程地址空间，1 次 CPU 拷贝 + 4 次上下文切换

| 方式 | CPU 拷贝 | 上下文切换 | 适用场景 |
|------|---------|-----------|---------|
| 传统 IO | 2 次 | 4 次 | 小文件、简单场景 |
| mmap | 1 次 | 4 次 | 随机访问、频繁读写 |
| sendfile | 0 次* | 2 次 | 大文件传输、网络发送 |

**实际应用**:
- **Kafka**: sendfile 发送消息给消费者
- **RocketMQ**: mmap 读写 CommitLog
- **Netty**: FileRegion 封装 transferTo
- **Nginx**: sendfile 指令

**面试高频题**:
- Kafka 为什么快？ → 顺序写 + Page Cache + 零拷贝 + 批量压缩
- mmap 和 sendfile 区别？ → mmap 可修改，sendfile 纯传输

---

### 8. AIOFileDemo.java

**主题**: AIO 异步文件操作

**核心知识点**:
- AIO (NIO.2) 是 JDK 7 引入的**异步非阻塞 IO**
- 两种异步方式：
  - **Future**: `channel.write(buffer, 0)` 返回 Future，`get()` 阻塞获取结果
  - **CompletionHandler**: 注册回调，`completed()` 和 `failed()` 方法
- 核心类：`AsynchronousFileChannel`

**面试高频题**:
- Future 方式 vs CompletionHandler？ → Future 的 `get()` 会阻塞；CompletionHandler 真正异步
- AIO 底层实现？ → Windows 用 IOCP（真正异步），Linux 用 epoll 模拟
- 为什么 Netty 不用 AIO？ → Linux AIO 不是真正内核级异步

---

### 9. AIONetworkDemo.java

**主题**: AIO 异步网络编程 + BIO/NIO/AIO 完整对比

**核心知识点**:
- AIO 网络三大核心类：
  - `AsynchronousServerSocketChannel` → 异步服务端
  - `AsynchronousSocketChannel` → 异步客户端
  - `AsynchronousChannelGroup` → 线程池管理
- 回调链式处理：accept → read → write → read（循环）
- **Reactor vs Proactor**：
  - Reactor（NIO）：IO 就绪通知，应用自己完成 IO
  - Proactor（AIO）：应用发起异步 IO，内核完成后回调通知

**面试高频题**:
- 同步/异步 vs 阻塞/非阻塞？
  - 同步/异步 → 关注**消息通知机制**
  - 阻塞/非阻塞 → 关注**等待时线程状态**
- BIO/NIO/AIO 分别适合什么场景？
  - BIO → 连接少数据大（如数据库连接）
  - NIO → 高并发（如 HTTP 服务器、IM）
  - AIO → 文件异步、Windows 平台

---

## IO 按交互对象分类：内存 / 磁盘 / 网络

> 这是贯穿 BIO / NIO / AIO 的底层分类维度，面试时有助于系统性地组织回答。

### 全景对比表

```
                    内存              磁盘                网络
                ┌──────────────┬──────────────────┬────────────────────┐
  字节流 (BIO)  │ ByteArray    │ File             │ Socket             │
  字符流 (BIO)  │ String       │ File             │ ✗（需桥接流包装）   │
                │ CharArray    │ Reader/Writer    │                    │
                ├──────────────┼──────────────────┼────────────────────┤
  NIO          │ Buffer       │ FileChannel      │ SocketChannel      │
                │ (直接操作)    │ (仍阻塞)         │ + Selector(非阻塞) │
                ├──────────────┼──────────────────┼────────────────────┤
  AIO          │ Buffer       │ Async            │ Async              │
                │              │ FileChannel      │ SocketChannel      │
                └──────────────┴──────────────────┴────────────────────┘
```

### 字节流 vs 字符流的对称结构

```
             字节流 (byte)                    字符流 (char)
          ┌──────────────────────┐       ┌──────────────────────┐
  内存    │ ByteArrayInputStream  │       │ StringReader          │
          │ ByteArrayOutputStream │       │ StringWriter          │
          │                      │       │ CharArrayReader       │
          │                      │       │ CharArrayWriter       │
          ├──────────────────────┤       ├──────────────────────┤
  磁盘    │ FileInputStream       │       │ FileReader            │
          │ FileOutputStream      │       │ FileWriter            │
          ├──────────────────────┤       ├──────────────────────┤
  网络    │ Socket.getInputStream │       │ 没有直接的字符流！      │
          │ Socket.getOutputStream│       │ 需要桥接流包装          │
          ├──────────────────────┤       ├──────────────────────┤
  装饰器  │ FilterInputStream     │       │ FilterReader          │
  基类    │ FilterOutputStream    │       │ FilterWriter          │
          ├──────────────────────┤       ├──────────────────────┤
  缓冲    │ BufferedInputStream   │       │ BufferedReader        │
  装饰    │ BufferedOutputStream  │       │ BufferedWriter        │
          └──────────────────────┘       └──────────────────────┘
```

### 关键洞察

**1. 字符流没有原生网络流**

网络协议传输的是字节，不是字符。字符需要编码（UTF-8、GBK 等）才能变成字节传输，所以网络层永远是字节流的领地，字符流只能在上层通过桥接流包装：

```java
// 网络字符读写必须通过桥接流
BufferedReader reader = new BufferedReader(
    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
BufferedWriter writer = new BufferedWriter(
    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
```

```
网络传输的真实链路:
发送方:  String → char[] → 编码(UTF-8) → byte[] → Socket → 网络
接收方:  网络 → Socket → byte[] → 解码(UTF-8) → char[] → String
            字符流的领域            字节流的领域
         ←─────────────→  ←───────────────────────→
```

**2. NIO 取消了内存交互的 Channel**

BIO 有 `ByteArrayInputStream`/`ByteArrayOutputStream` 用于内存中读写字节。NIO 里 `Buffer` 本身就是内存中的数据容器，直接操作 Buffer 即可，不需要再套一层 Channel：

```java
// BIO: 需要一个"内存流"来在内存中读写
ByteArrayInputStream bais = new ByteArrayInputStream(data);

// NIO: Buffer 本身就是内存操作，不需要 Channel 中间层
ByteBuffer buffer = ByteBuffer.wrap(data);
```

**3. NIO 的 FileChannel 仍然是阻塞的（面试陷阱）**

FileChannel 不能设置为非阻塞模式。NIO 对文件 IO 的优势不在于非阻塞，而在于：
- Buffer 的灵活读写（flip/compact 等）
- 内存映射（MappedByteBuffer）
- 零拷贝（transferTo/transferFrom）
- Scatter/Gather

NIO 真正革命性改变的是**网络交互**——通过 Selector 多路复用实现一个线程管理多个连接。

**4. NIO 没有字符流的概念**

NIO 的 Channel 只处理字节（ByteBuffer），需要字符操作时要用 `Charset` 手动编解码：

```java
// NIO 中处理字符的方式
CharBuffer charBuffer = StandardCharsets.UTF_8.decode(byteBuffer);  // 手动解码
ByteBuffer encoded = StandardCharsets.UTF_8.encode(charBuffer);     // 手动编码
```

这也是 Netty 等框架提供自己的编解码器（Codec）的原因——NIO 原生太底层，需要在上层补齐字符处理的便利性。

**5. 设计哲学的变化**

- **BIO**：在 API 层封装了字节流和字符流两套体系，对开发者友好
- **NIO**：只提供字节级操作，编解码由开发者自己控制，更底层更灵活
- **框架层（Netty）**：在 NIO 之上重新封装编解码，兼顾性能和易用性

> **总结**：内存/磁盘/网络是 IO 的本质分类，与 BIO/NIO/AIO 无关。BIO/NIO/AIO 的区别在于**用什么方式去做这三类交互**，而不是交互对象本身变了。

---

## 推荐学习顺序

```
1. ByteStreamDemo       → 先掌握字节流基础
2. CharStreamDemo       → 对比理解字符流 + 编码问题
3. DecoratorPatternDemo → 理解 IO 设计思想
4. NIOBufferDemo        → NIO 三大核心之一
5. NIOChannelDemo       → NIO 三大核心之二
6. NIOSelectorDemo      → NIO 三大核心之三（最重要）
7. ZeroCopyDemo         → 性能优化，面试高频
8. AIOFileDemo          → AIO 入门
9. AIONetworkDemo       → AIO 网络 + 三大模型总结对比
```

## 面试核心考点速查

| 考点 | 文件 | 一句话回答 |
|------|------|-----------|
| 字节流 vs 字符流 | 1, 2 | byte(8bit) vs char(16bit)，所有文件 vs 纯文本 |
| IO 为什么用装饰器 | 3 | 避免继承导致类爆炸，灵活组合功能 |
| 如何区分基类和装饰类 | 3 | 看构造函数：接收数据源的是基类，接收同类型对象的是装饰类 |
| 装饰器 vs 代理模式 | 3 | 结构相同，意图不同：增强功能 vs 控制访问 |
| Buffer flip() 做了什么 | 4 | limit=position, position=0，写模式切读模式 |
| 直接缓冲区 vs 堆缓冲区 | 4 | 堆外内存 IO 高效但分配慢，堆内存分配快受 GC 管 |
| Channel vs Stream | 5 | 双向 vs 单向，Channel 必须配合 Buffer |
| Selector 原理 | 6 | 一个线程管理多个 Channel，底层 epoll |
| 零拷贝是什么 | 7 | 减少 CPU 拷贝次数，sendfile/mmap 实现 |
| Kafka 为什么快 | 7 | 顺序写 + Page Cache + 零拷贝 + 批量 |
| BIO/NIO/AIO 区别 | 6, 9 | 同步阻塞 / 同步非阻塞 / 异步非阻塞 |
| Netty 为什么不用 AIO | 9 | Linux AIO 用 epoll 模拟，非真正内核异步 |
| 字符流有网络流吗 | 2 | 没有，网络传字节，字符流需通过桥接流包装 |
| NIO 有字符流吗 | 4, 5 | 没有，Channel 只处理 ByteBuffer，需 Charset 手动编解码 |
| FileChannel 能非阻塞吗 | 5 | 不能，NIO 非阻塞仅限网络 Channel + Selector |
