# RocketMQ 核心原理 — 面试复习手册

---

## 一、RocketMQ 整体架构

### 1.1 四大核心组件

| 组件 | 说明 |
|------|------|
| **NameServer** | 轻量级注册中心，负责 Broker 路由信息的管理。各 NameServer 节点之间**互不通信**，每个节点独立持有完整路由数据 |
| **Broker** | 消息存储与转发服务器，接收 Producer 发送的消息并存储到磁盘，同时处理 Consumer 的拉取请求 |
| **Producer** | 消息生产者，与 NameServer 集群中的某一个节点建立长连接，获取 Topic 路由信息后向对应 Broker 发送消息 |
| **Consumer** | 消息消费者，与 NameServer 建立长连接获取路由信息，再与 Broker 建立长连接进行消息拉取和消费 |

**补充概念：**

| 概念 | 说明 |
|------|------|
| **Topic** | 消息的逻辑分类，一个 Topic 可以分布在多个 Broker 上 |
| **MessageQueue** | Topic 的物理分区，类似 Kafka 的 Partition，是并行消费和负载均衡的基本单元 |
| **Tag** | 消息的二级分类标签，同一 Topic 下可通过 Tag 进行消息过滤 |
| **Consumer Group** | 消费者组，组内消费者共同消费同一个 Topic，同一条消息只会被组内一个消费者消费（集群模式） |
| **Producer Group** | 生产者组，同一组内的生产者发送同一类消息，主要用于事务消息的回查 |

### 1.2 NameServer 与 ZooKeeper 对比

RocketMQ **早期版本**（2.x）曾依赖 ZooKeeper 作为注册中心，但从 3.x 版本开始自研了 NameServer 来替代。

| 对比维度 | NameServer | ZooKeeper |
|----------|-----------|-----------|
| **复杂度** | 代码极简，约几千行，几乎无外部依赖 | 功能完备但实现复杂，运维成本高 |
| **一致性模型** | AP（最终一致性），各节点独立，互不通信 | CP（强一致性），基于 ZAB 协议 |
| **可用性** | 任意一个 NameServer 存活即可服务 | 需要半数以上节点存活才能提供服务 |
| **数据同步** | 不同步，Broker 向每个 NameServer 主动上报 | Leader-Follower 数据同步 |
| **性能** | 极高，内存操作为主，无选举开销 | 写入需过半确认，选举期间不可用 |
| **脑裂风险** | 无脑裂问题（本身无一致性要求） | 有脑裂风险，需通过选举机制避免 |
| **功能范围** | 仅做路由管理，职责单一 | 通用协调服务（锁、配置、选举等） |

> **面试要点**：RocketMQ 选择自研 NameServer 而不用 ZK 的核心原因：(1) MQ 场景下路由信息不需要强一致性，只需最终一致即可；(2) ZK 在节点增多时写入性能下降，且选举期间不可用；(3) NameServer 极其轻量，部署运维成本远低于 ZK。

### 1.3 Broker 主从架构

#### Master/Slave 模式（传统模式）

- 一个 Master 可以对应多个 Slave，通过 `brokerId` 区分：`brokerId=0` 为 Master，其余为 Slave
- Slave 从 Master 拉取 CommitLog 数据进行同步
- **同步复制**（SYNC_MASTER）：Master 等待 Slave 写入成功后才返回写入成功给 Producer，数据安全但性能稍低
- **异步复制**（ASYNC_MASTER）：Master 写入成功立即返回，Slave 异步复制，性能高但有丢数据风险
- **缺陷**：Master 宕机后不能自动切换，Slave 只能提供读服务（消费），不能接收写入（生产）

#### Dledger 模式（4.5+ 版本）

- 基于 **Raft 协议**实现的自动选主机制
- Dledger 替代了原有的 CommitLog 存储，使用 Raft 日志作为消息存储
- 集群至少需要 **3 个节点**，通过 Raft 选举产生 Leader
- Leader 负责读写，Follower 同步数据。Leader 宕机后自动触发选举，**秒级完成主从切换**
- 数据写入需要**过半节点确认**才返回成功，保证数据不丢

```
Dledger 选举流程（简化）：
1. 初始状态所有节点为 Candidate
2. 各节点随机等待一段时间后发起投票请求（RequestVote）
3. 收到过半选票的节点成为 Leader
4. Leader 周期性发送心跳维持地位
5. 若 Follower 超时未收到心跳，重新发起选举
```

#### 5.x Controller 模式

- RocketMQ 5.x 引入了 Controller 组件，支持在**不更换存储层**的前提下实现自动主从切换
- 兼容原有的 CommitLog 存储，相比 Dledger 模式侵入性更小
- Controller 可以独立部署，也可以嵌入 NameServer

### 1.4 架构图（文本描述）

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          NameServer Cluster                                 │
│                                                                             │
│   ┌─────────────┐    ┌─────────────┐    ┌─────────────┐                    │
│   │ NameServer-1│    │ NameServer-2│    │ NameServer-3│                    │
│   │(独立，互不   │    │(独立，互不   │    │(独立，互不   │                    │
│   │  通信)       │    │  通信)       │    │  通信)       │                    │
│   └──────┬──────┘    └──────┬──────┘    └──────┬──────┘                    │
└──────────┼──────────────────┼──────────────────┼───────────────────────────┘
           │   心跳上报(30s)   │                  │
           ▼                  ▼                  ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                           Broker Cluster                                    │
│                                                                             │
│  ┌───────────────────┐       ┌───────────────────┐                         │
│  │  Broker Group-A   │       │  Broker Group-B   │                         │
│  │                   │       │                   │                         │
│  │  ┌──────────────┐ │       │  ┌──────────────┐ │                         │
│  │  │ Master(id=0) │ │       │  │ Master(id=0) │ │                         │
│  │  │ CommitLog    │ │       │  │ CommitLog    │ │                         │
│  │  │ ConsumeQueue │ │       │  │ ConsumeQueue │ │                         │
│  │  └──────┬───────┘ │       │  └──────┬───────┘ │                         │
│  │         │同步/异步  │       │         │同步/异步  │                         │
│  │  ┌──────▼───────┐ │       │  ┌──────▼───────┐ │                         │
│  │  │ Slave(id=1)  │ │       │  │ Slave(id=1)  │ │                         │
│  │  └──────────────┘ │       │  └──────────────┘ │                         │
│  └───────────────────┘       └───────────────────┘                         │
└──────────────────────┬──────────────────┬──────────────────────────────────┘
                       │                  │
          ┌────────────┴──────┐    ┌──────┴────────────┐
          │                   │    │                   │
   ┌──────▼──────┐   ┌───────▼──┐ │  ┌──────────────┐ │
   │ Producer    │   │ Producer │ │  │ Consumer     │ │
   │ Group-A     │   │ Group-B  │ │  │ Group-A      │ │
   │ (事务消息    │   │          │ │  │  Consumer-1  │ │
   │  回查用)     │   │          │ │  │  Consumer-2  │ │
   └─────────────┘   └──────────┘ │  │  Consumer-3  │ │
                                   │  └──────────────┘ │
                                   └───────────────────┘
```

> **面试要点**：Broker 每隔 **30 秒**向所有 NameServer 发送心跳包，NameServer 每隔 **10 秒**扫描一次 Broker 表，若某个 Broker **120 秒**内未发送心跳，则将其从路由表中移除。Producer/Consumer 每隔 **30 秒**从 NameServer 拉取最新路由信息。

---

## 二、消息存储机制

### 2.1 存储架构总览

RocketMQ 的消息存储是其性能和可靠性的基石。核心由三个文件组成：

```
${ROCKETMQ_HOME}/store/
├── commitlog/           # 消息物理存储文件
│   ├── 00000000000000000000
│   ├── 00000000001073741824
│   └── ...
├── consumequeue/        # 逻辑消费队列
│   └── TopicA/
│       ├── 0/           # queue 0
│       ├── 1/           # queue 1
│       └── ...
├── index/               # 消息索引文件
│   ├── 20240101080000000
│   └── ...
├── config/              # 运行时配置
└── checkpoint            # 刷盘检查点
```

### 2.2 CommitLog（消息物理存储）

- **所有 Topic 的消息混合存储**在同一个 CommitLog 文件中，这是 RocketMQ 与 Kafka 最大的存储区别
- 每个 CommitLog 文件固定大小 **1GB**（1073741824 字节），文件名为起始偏移量，用 0 左填充至 20 位
- 消息**严格顺序追加写入**（Append Only），写满一个文件后创建新文件
- 每条消息的存储格式包含：消息总长度、魔数、CRC 校验、queueId、物理偏移量、消息体、Topic、属性等

**为什么所有 Topic 混合写一个文件？**

```
Kafka 的做法：每个 Partition 一个独立文件
  - 优点：消费时可顺序读取
  - 缺点：Topic/Partition 数量增多时，写入变成随机 I/O（多个文件分散写入）

RocketMQ 的做法：所有消息写入同一个 CommitLog
  - 优点：写入始终是顺序 I/O，吞吐量稳定，不受 Topic 数量影响
  - 缺点：消费时需要通过 ConsumeQueue 二次索引定位，读取可能是随机 I/O
  - 利用 PageCache 和预读机制缓解读取性能问题
```

> **面试要点**：这是 RocketMQ 和 Kafka 在存储设计上的核心差异。Kafka 在 Topic/Partition 少量时读写都是顺序 I/O，性能极高；但 Topic 多了之后写入变为随机 I/O。RocketMQ 通过 CommitLog 统一写入，保证了在**多 Topic 场景**下写入性能不退化。

### 2.3 ConsumeQueue（逻辑消费队列）

- 每个 Topic 的每个 MessageQueue 对应一个 ConsumeQueue 文件
- ConsumeQueue 是 CommitLog 的**索引文件**，存储了消息在 CommitLog 中的物理偏移量
- 每条索引记录固定 **20 字节**：

```
┌────────────────────────────────────────────────────┐
│  CommitLog Offset (8B) │ MsgSize (4B) │ TagHash (8B) │
└────────────────────────────────────────────────────┘
```

- 每个 ConsumeQueue 文件存储 **30 万**条索引记录，文件大小约 5.72MB
- Consumer 消费时先查 ConsumeQueue 获取物理偏移量，再到 CommitLog 中读取完整消息

**消费流程：**

```
Consumer 拉取消息:
  1. 根据 Topic + QueueId + ConsumerOffset 定位到 ConsumeQueue 中的位置
  2. 从 ConsumeQueue 读取一批索引条目（20B × N）
  3. 根据索引条目中的 CommitLog Offset 到 CommitLog 中读取完整消息
  4. 消费成功后更新 ConsumerOffset
```

### 2.4 IndexFile（消息索引文件）

- 提供通过 **Message Key** 或**时间范围**快速查询消息的能力
- 底层使用**哈希索引**结构，类似 HashMap：

```
IndexFile 结构：
┌─────────────────────────────────────────────┐
│ IndexHeader (40B)                            │
│   - beginTimestamp / endTimestamp            │
│   - beginPhyOffset / endPhyOffset           │
│   - hashSlotCount / indexCount              │
├─────────────────────────────────────────────┤
│ Hash Slot Table (500万 × 4B = 20MB)         │
│   - 每个 slot 存储最新 index 条目的序号       │
├─────────────────────────────────────────────┤
│ Index Linked List (2000万 × 20B ≈ 381MB)    │
│   - keyHash(4B) + phyOffset(8B)            │
│   + timeDiff(4B) + prevIndex(4B)            │
└─────────────────────────────────────────────┘
```

- 单个 IndexFile 约 **400MB**，最多存储 **2000 万**条索引
- 哈希冲突通过链表法解决（`prevIndex` 指向前一个相同 slot 的索引条目）
- 典型使用场景：通过 `MessageKey` 查询消息（如订单号关联消息）

### 2.5 刷盘策略

| 刷盘方式 | 说明 | 优缺点 |
|----------|------|--------|
| **同步刷盘**（SYNC_FLUSH） | 消息写入 PageCache 后，立即调用 `fsync` 刷入磁盘，成功后才返回写入成功 | 数据安全性高，但吞吐量较低 |
| **异步刷盘**（ASYNC_FLUSH） | 消息写入 PageCache 后立即返回成功，由后台线程定期刷盘 | 吞吐量高，但宕机时可能丢失少量消息 |

```
同步刷盘流程：
Producer --消息--> Broker --写入--> PageCache --fsync--> 磁盘 --ACK--> Producer

异步刷盘流程：
Producer --消息--> Broker --写入--> PageCache --ACK--> Producer
                                       │
                                  后台线程定期 fsync
                                       │
                                       ▼
                                     磁盘
```

**生产环境推荐配置：**
- 对数据安全性要求极高：同步刷盘 + 同步复制（SYNC_FLUSH + SYNC_MASTER）
- 一般业务场景：异步刷盘 + 同步复制（ASYNC_FLUSH + SYNC_MASTER）— 即使 Master 宕机，Slave 上有完整数据
- 高吞吐低延迟场景：异步刷盘 + 异步复制（ASYNC_FLUSH + ASYNC_MASTER）

### 2.6 mmap 内存映射（零拷贝）

RocketMQ 使用 **mmap**（Memory Mapped File）技术来提升文件读写性能：

```
传统 I/O 读取流程（4 次拷贝）：
  磁盘 → 内核缓冲区 → 用户缓冲区 → Socket 缓冲区 → 网卡

mmap 读取流程（3 次拷贝）：
  磁盘 → 内核缓冲区（映射到用户空间） → Socket 缓冲区 → 网卡
  （省去了内核缓冲区到用户缓冲区的拷贝）
```

- Java 中通过 `FileChannel.map()` 方法获取 `MappedByteBuffer`，即 mmap 的 Java 封装
- RocketMQ 的 `MappedFile` 类封装了对 mmap 的使用，每个 CommitLog/ConsumeQueue 文件都对应一个 MappedFile
- **文件预热**（warmMappedFile）：新建 MappedFile 时，预先写入假数据并调用 `mlock` 锁定内存，避免缺页中断
- **mmap 的限制**：单次映射文件大小受限（通常不超过 1.5~2GB），这也是 CommitLog 文件大小设为 1GB 的原因之一

> **面试要点**：RocketMQ 使用 mmap 做零拷贝，而 Kafka 使用 `sendfile`（Java 中为 `FileChannel.transferTo()`）做零拷贝。mmap 适合小块数据的随机读写，sendfile 适合大文件的顺序传输。这与两者的存储设计是匹配的。

---

## 三、消息发送

### 3.1 三种发送方式

| 发送方式 | 说明 | 返回值 | 可靠性 | 性能 |
|----------|------|--------|--------|------|
| **同步发送** | Producer 发送后阻塞等待 Broker 返回 ACK | `SendResult` | 最高 | 最低 |
| **异步发送** | Producer 发送后立即返回，通过回调获取结果 | `void`（回调获取结果） | 高 | 高 |
| **单向发送** | Producer 只负责发送，不等待也不回调 | `void` | 最低 | 最高 |

```java
// 同步发送
SendResult result = producer.send(msg);

// 异步发送
producer.send(msg, new SendCallback() {
    @Override
    public void onSuccess(SendResult result) { /* 发送成功 */ }
    @Override
    public void onException(Throwable e) { /* 发送失败 */ }
});

// 单向发送（如日志收集场景）
producer.sendOneway(msg);
```

**适用场景：**
- 同步发送：重要业务消息（如订单创建、支付通知）
- 异步发送：对响应时间敏感但需要可靠性的场景（如用户注册后发送邮件）
- 单向发送：对可靠性要求不高的场景（如日志采集、指标上报）

### 3.2 发送流程

```
Producer 发送消息完整流程：

1. Producer 启动时从 NameServer 获取 Topic 路由信息（定时 30s 更新）
2. 根据 Topic 找到所有可用的 MessageQueue 列表
3. 通过负载均衡策略选择一个 MessageQueue
   - 默认：轮询（Round Robin）
   - 可自定义：MessageQueueSelector 接口
4. 根据 MessageQueue 找到对应的 Broker 地址
5. 构建请求（含消息体、Topic、Tag、Key 等）发送到 Broker
6. Broker 收到后写入 CommitLog，构建 ConsumeQueue 索引
7. 根据刷盘策略和复制策略决定何时返回 ACK
8. Producer 收到 ACK 或超时/异常后处理结果
```

### 3.3 重试机制

- 同步发送默认重试 **2 次**（加上第一次共 3 次），异步发送**不重试**（4.x 版本）
- 通过 `retryTimesWhenSendFailed` 配置同步重试次数
- 通过 `retryTimesWhenSendAsyncFailed` 配置异步重试次数
- 重试时会自动**规避上次失败的 Broker**，选择其他 Broker 发送

### 3.4 故障延迟机制（Fault Tolerance）

- 当某个 Broker 发送失败时，RocketMQ 会将其标记为"不可用"，在一段时间内不再向其发送消息
- 通过 `sendLatencyFaultEnable=true` 开启故障延迟机制（默认关闭）
- 延迟时间梯度表：

| 发送耗时 | 不可用时长 |
|----------|-----------|
| >= 15000ms | 600000ms（10分钟） |
| >= 3000ms | 180000ms（3分钟） |
| >= 2000ms | 120000ms（2分钟） |
| >= 1000ms | 60000ms（1分钟） |
| >= 550ms | 30000ms（30秒） |
| >= 100ms | 0ms |
| >= 50ms | 0ms |

> **面试要点**：故障延迟机制是 RocketMQ 实现 Producer 端高可用的关键设计。在 Broker 集群中，即使某个 Broker 出现问题，Producer 也能快速将消息路由到健康的 Broker 上。

---

## 四、消息消费

### 4.1 Push vs Pull（长轮询机制）

**两种消费模型：**

| 模型 | 实现方式 | 说明 |
|------|---------|------|
| **Pull 模式** | `DefaultMQPullConsumer` | 消费者主动拉取，需自行管理 Offset 和拉取频率 |
| **Push 模式** | `DefaultMQPushConsumer` | **本质仍是 Pull**，但通过长轮询机制封装为 Push 体验 |

**长轮询机制详解：**

```
Push 模式的本质 — 长轮询（Long Polling）：

1. Consumer 向 Broker 发送拉取请求
2. 若 Broker 有新消息 → 立即返回消息
3. 若 Broker 暂无新消息 → Hold 住请求，挂起线程（默认挂起 15 秒）
4. 在挂起期间，若有新消息到达 → 立即唤醒并返回
5. 若超时仍无消息 → 返回空结果
6. Consumer 处理完消息后，立即发起下一次拉取请求（循环）

优势：
- 比纯 Push 更可控：Consumer 可以根据自身处理能力控制拉取速率
- 比纯 Pull 更实时：长轮询避免了频繁的空轮询，且新消息能近实时感知
```

### 4.2 集群消费 vs 广播消费

| 对比维度 | 集群消费（CLUSTERING） | 广播消费（BROADCASTING） |
|----------|----------------------|------------------------|
| **消费方式** | 同一 Consumer Group 内消息被均摊消费 | 同一 Consumer Group 内每个 Consumer 都消费全量消息 |
| **Offset 存储** | Broker 端存储（RemoteBrokerOffsetStore） | Consumer 本地存储（LocalFileOffsetStore） |
| **失败重试** | 支持，消息会重新投递 | 不支持，消费失败消息丢弃 |
| **适用场景** | 绝大多数业务场景 | 广播通知、本地缓存更新等 |

### 4.3 消费进度管理

**集群模式下消费进度管理：**

```
1. Consumer 拉取消息 → 本地 OffsetTable 记录 ConsumeOffset
2. 消费成功后更新本地 Offset
3. 定期（默认 5 秒）将 Offset 提交到 Broker 端持久化
4. Broker 将 Offset 存储在 ${HOME}/store/config/consumerOffset.json
```

**Offset 的几种特殊值：**

| Offset 策略 | 说明 |
|-------------|------|
| `CONSUME_FROM_LAST_OFFSET` | 从队列最新位置开始消费（默认） |
| `CONSUME_FROM_FIRST_OFFSET` | 从队列最早的消息开始消费 |
| `CONSUME_FROM_TIMESTAMP` | 从指定时间戳对应的位置开始消费 |

> 注意：以上策略仅在 Consumer Group **首次启动**时生效，后续重启会从 Broker 记录的上次消费位置继续。

### 4.4 Consumer 负载均衡

RocketMQ 的负载均衡在 **Consumer 端**完成（不同于 Kafka 由 Coordinator 协调）：

```
负载均衡流程：
1. Consumer 启动后，定期（默认 20 秒）触发 Rebalance
2. 从 NameServer 获取 Topic 下所有 MessageQueue 列表
3. 从 Broker 获取同一 Consumer Group 下所有 Consumer 列表
4. 对 MessageQueue 列表和 Consumer 列表分别排序
5. 按照分配策略将 MessageQueue 分配给当前 Consumer
```

**内置分配策略：**

| 策略 | 说明 |
|------|------|
| **AllocateMessageQueueAveragely** | 平均分配（默认），尽可能均匀分配 |
| **AllocateMessageQueueAveragelyByCircle** | 轮询分配，逐个交替分配给各 Consumer |
| **AllocateMessageQueueConsistentHash** | 一致性哈希，减少 Rebalance 时的队列迁移 |
| **AllocateMessageQueueByMachineRoom** | 机房就近分配 |
| **AllocateMessageQueueByConfig** | 手动配置分配 |

---

## 五、特色功能

### 5.1 事务消息

RocketMQ 的事务消息采用**半消息 + 本地事务 + 事务回查**的三阶段机制，解决分布式事务的最终一致性问题。

```
事务消息完整流程：

                Producer                    Broker                  Consumer
                   │                          │                        │
          ① 发送半消息(Half Message)            │                        │
                   │ ─────────────────────▶   │                        │
                   │                          │ 存入半消息Topic          │
                   │    ② 返回发送结果         │ (RMQ_SYS_TRANS_HALF_TOPIC)
                   │ ◀─────────────────────   │                        │
                   │                          │                        │
          ③ 执行本地事务                        │                        │
                   │                          │                        │
           ┌───────┴───────┐                  │                        │
           │               │                  │                        │
     本地事务成功    本地事务失败                │                        │
           │               │                  │                        │
  ④ 发送Commit    ④ 发送Rollback              │                        │
           │               │                  │                        │
           ▼               ▼                  │                        │
        Broker 将半消息  Broker 删除半消息      │                        │
        投递到真实Topic   (标记删除)             │                        │
           │                                  │                        │
           │                          ⑤ Consumer 消费消息              │
           │ ─────────────────────────────────────────────────────▶    │
           │                                                          │

        ⑥ 如果 Producer 没有返回 Commit/Rollback（如网络异常）：
           Broker 定期扫描半消息（默认每 60 秒），发起事务回查
           Broker ──回查──▶ Producer（checkLocalTransaction）
           Producer 检查本地事务状态，返回 Commit / Rollback / Unknown
           最多回查 15 次，超过后默认 Rollback
```

```java
// 事务消息代码示例
TransactionMQProducer producer = new TransactionMQProducer("tx_group");
producer.setTransactionListener(new TransactionListener() {
    @Override
    public LocalTransactionState executeLocalTransaction(Message msg, Object arg) {
        // 执行本地事务（如插入订单到数据库）
        try {
            orderService.createOrder(msg);
            return LocalTransactionState.COMMIT_MESSAGE;
        } catch (Exception e) {
            return LocalTransactionState.ROLLBACK_MESSAGE;
        }
    }

    @Override
    public LocalTransactionState checkLocalTransaction(MessageExt msg) {
        // 事务回查：检查本地事务是否成功
        boolean exists = orderService.queryOrder(msg.getKeys());
        return exists ? LocalTransactionState.COMMIT_MESSAGE
                      : LocalTransactionState.UNKNOW;
    }
});

// 发送事务消息
Message msg = new Message("OrderTopic", "order data".getBytes());
TransactionSendResult result = producer.sendMessageInTransaction(msg, null);
```

> **面试要点**：半消息对 Consumer **不可见**，存储在系统内部 Topic `RMQ_SYS_TRANS_HALF_TOPIC` 中。只有 Producer 提交 Commit 后，Broker 才将消息转移到真正的目标 Topic。回查机制保证了即使 Producer 发送 Commit/Rollback 失败，系统也能最终达成一致。

### 5.2 延迟消息

RocketMQ 支持**固定级别**的延迟消息（开源版本不支持任意延时）：

```
延迟级别对应表（共 18 级）：
Level:  1    2    3    4     5     6     7     8
Delay:  1s   5s   10s  30s   1min  2min  3min  4min

Level:  9     10    11    12    13    14     15     16     17     18
Delay:  5min  6min  7min  8min  9min  10min  20min  30min  1h     2h
```

**实现原理：**

```
1. Producer 设置消息的 delayTimeLevel 属性
2. Broker 收到后，不投递到原始 Topic，而是存入系统 Topic：
   SCHEDULE_TOPIC_XXXX（queueId = delayLevel - 1）
3. Broker 有一个 ScheduleMessageService 定时任务
   - 为每个 delayLevel 维护一个定时器
   - 定时扫描对应 ConsumeQueue，检查消息是否到期
4. 到期后将消息从 SCHEDULE_TOPIC_XXXX 取出，恢复原始 Topic 和 queueId
5. 重新投递到原始 Topic，Consumer 即可消费
```

```java
Message msg = new Message("TopicTest", "延迟消息".getBytes());
msg.setDelayTimeLevel(3); // 延迟 10 秒
producer.send(msg);
```

> RocketMQ 5.x 版本开始支持**任意时间**的延迟消息（基于时间轮实现），不再局限于固定级别。

### 5.3 顺序消息

| 类型 | 说明 | 实现方式 | 性能影响 |
|------|------|---------|---------|
| **全局顺序** | 整个 Topic 内所有消息严格有序 | Topic 只设置 **1 个** MessageQueue | 严重降低吞吐量，极少使用 |
| **分区顺序** | 同一业务 Key 的消息有序 | 同一 Key 的消息发送到**同一个** MessageQueue | 吞吐量受影响小，推荐使用 |

**分区顺序实现：**

```java
// 生产者：通过 MessageQueueSelector 将同一订单的消息发送到同一 Queue
String orderId = "ORDER_001";
producer.send(msg, new MessageQueueSelector() {
    @Override
    public MessageQueue select(List<MessageQueue> mqs, Message msg, Object arg) {
        String orderId = (String) arg;
        int index = Math.abs(orderId.hashCode()) % mqs.size();
        return mqs.get(index);
    }
}, orderId);

// 消费者：使用 MessageListenerOrderly 保证单 Queue 内顺序消费
consumer.registerMessageListener(new MessageListenerOrderly() {
    @Override
    public ConsumeOrderlyStatus consumeMessage(List<MessageExt> msgs,
                                                ConsumeOrderlyContext context) {
        // 同一 Queue 的消息会被同一个线程顺序消费
        for (MessageExt msg : msgs) {
            processOrder(msg);
        }
        return ConsumeOrderlyStatus.SUCCESS;
    }
});
```

**顺序消费的关键保证：**
- **发送端**：同一业务 Key 的消息路由到同一 Queue（MessageQueueSelector）
- **存储端**：单个 Queue 内消息天然有序（追加写入）
- **消费端**：使用 `MessageListenerOrderly`，Consumer 对每个 Queue 加锁，保证同一 Queue 单线程消费
- **注意**：消费失败时会**挂起当前 Queue 的消费**（而非重投到重试队列），以保证顺序

### 5.4 消息过滤

#### Tag 过滤（服务端过滤）

```java
// 生产者：设置 Tag
Message msg = new Message("TopicTest", "TagA", "消息内容".getBytes());

// 消费者：订阅指定 Tag
consumer.subscribe("TopicTest", "TagA || TagB");  // 订阅多个 Tag
consumer.subscribe("TopicTest", "*");              // 订阅所有 Tag
```

- Broker 端通过 ConsumeQueue 中的 **TagHash**（8 字节）进行初步过滤
- Consumer 端收到消息后再进行**精确 Tag 字符串匹配**（防止哈希冲突导致误匹配）

#### SQL92 过滤（表达式过滤）

```java
// 生产者：设置用户自定义属性
Message msg = new Message("TopicTest", "TagA", "消息内容".getBytes());
msg.putUserProperty("age", "25");
msg.putUserProperty("region", "hangzhou");

// 消费者：使用 SQL92 语法过滤
consumer.subscribe("TopicTest",
    MessageSelector.bySql("age > 18 AND region = 'hangzhou'"));
```

- 支持的语法：`=`, `>`, `<`, `>=`, `<=`, `BETWEEN`, `IN`, `IS NULL`, `AND`, `OR`, `NOT`
- 需要在 Broker 端开启 `enablePropertyFilter=true`
- SQL92 过滤完全在 **Broker 端**执行，减少网络传输

### 5.5 死信队列与重试机制

**重试机制：**

```
消费失败重试流程：

1. Consumer 消费消息失败（返回 RECONSUME_LATER 或抛出异常）
2. Broker 将消息投递到重试 Topic：%RETRY%{ConsumerGroup}
3. 重试消息按照延迟级别递增投递：

   第1次重试: 10s    第2次: 30s     第3次: 1min    第4次: 2min
   第5次: 3min       第6次: 4min    第7次: 5min    第8次: 6min
   第9次: 7min       第10次: 8min   第11次: 9min   第12次: 10min
   第13次: 20min     第14次: 30min  第15次: 1h     第16次: 2h

4. Consumer 订阅某个 Topic 时，自动订阅其对应的 %RETRY% Topic
5. 超过最大重试次数（默认 16 次）后，进入死信队列
```

**死信队列（DLQ — Dead Letter Queue）：**

```
- 死信 Topic 命名规则：%DLQ%{ConsumerGroup}
- 死信消息特征：
  - 不再被正常消费
  - 有效期同正常消息（默认 72 小时）
  - 需要人工介入处理
- 处理方式：
  1. 在控制台查看死信消息内容
  2. 排查消费失败原因
  3. 修复后通过控制台或 API 重新发送到原 Topic
```

---

## 六、高可用机制

### 6.1 高可用全景

```
RocketMQ 高可用设计（各层级）：

┌──────────┬──────────────────────────────────────────────┐
│   层级    │                   高可用策略                   │
├──────────┼──────────────────────────────────────────────┤
│ NameServer│ 无状态，多节点部署，任一节点可服务               │
├──────────┼──────────────────────────────────────────────┤
│  Broker  │ 主从复制 / Dledger 自动选主 / Controller 模式   │
├──────────┼──────────────────────────────────────────────┤
│ Producer │ 故障延迟机制 + 自动重试 + Broker 选择规避        │
├──────────┼──────────────────────────────────────────────┤
│ Consumer │ Rebalance 机制 + 消费进度持久化 + 重试机制      │
├──────────┼──────────────────────────────────────────────┤
│  消息存储 │ 同步/异步刷盘 + 同步/异步复制                    │
└──────────┴──────────────────────────────────────────────┘
```

### 6.2 主从复制详解

**同步复制（SYNC_MASTER）：**

```
写入流程：
1. Producer 发送消息到 Master
2. Master 将消息写入本地 CommitLog
3. Master 等待 Slave 拉取并写入成功
4. 收到 Slave 确认后，Master 才返回写入成功给 Producer

优点：Master 宕机不丢数据
缺点：延迟较高（需等 Slave 确认）
```

**异步复制（ASYNC_MASTER）：**

```
写入流程：
1. Producer 发送消息到 Master
2. Master 将消息写入本地 CommitLog
3. 立即返回写入成功给 Producer
4. Slave 异步从 Master 拉取新数据

优点：延迟低，吞吐量高
缺点：Master 宕机可能丢失少量未同步的消息
```

### 6.3 Dledger Raft 自动选主

Dledger 是 RocketMQ 4.5+ 版本引入的基于 Raft 协议的自动选主方案：

```
Raft 协议核心机制：

1. 角色：Leader、Follower、Candidate
2. 任期（Term）：每次选举 Term 加 1，防止过期选举
3. 选举流程：
   a. 初始所有节点为 Follower
   b. 超时未收到 Leader 心跳 → 转为 Candidate，Term+1，发起投票
   c. 收到过半投票 → 成为 Leader
   d. 每个 Term 内每个节点只能投一次票（先到先得）
   e. 随机超时时间（150~300ms）避免多节点同时发起选举

4. 日志复制：
   a. Leader 收到消息，追加到本地日志
   b. 并行发送 AppendEntries RPC 给所有 Follower
   c. 收到过半确认后，标记该日志为 Committed
   d. 返回写入成功给 Producer

5. 故障转移：
   a. Follower 检测到 Leader 超时（默认心跳间隔 2 秒，超时 4 秒）
   b. 自动触发选举，秒级完成主从切换
   c. 新 Leader 继续提供读写服务
```

**Dledger 部署要求：**
- 最少 3 个节点（容忍 1 个节点故障）
- 推荐 3 或 5 个节点（2N+1 原则）
- 需配置 `dLegerGroup`、`dLegerPeers`、`dLegerSelfId`

---

## 七、RocketMQ 与 Kafka 对比

| 对比维度 | RocketMQ | Kafka |
|----------|----------|-------|
| **开发语言** | Java | Scala + Java |
| **注册中心** | 自研 NameServer（AP） | ZooKeeper / KRaft（CP） |
| **存储模型** | 所有 Topic 共用 CommitLog + ConsumeQueue 索引 | 每个 Partition 独立 Log Segment |
| **写入性能** | 多 Topic 下稳定（顺序写单文件） | 少 Topic 极高，多 Topic 下退化（随机写多文件） |
| **零拷贝** | mmap（MappedByteBuffer） | sendfile（FileChannel.transferTo） |
| **消息查询** | 支持按 Key/时间查询（IndexFile） | 仅支持按 Offset 查询 |
| **事务消息** | 原生支持（半消息+回查机制） | 仅支持幂等 Producer + 事务写入（无回查） |
| **延迟消息** | 原生支持（固定级别/5.x 支持任意延时） | 不支持（需自行实现） |
| **消息重试** | 原生支持（自动重试+死信队列） | 不支持（需自行实现） |
| **消息过滤** | Broker 端支持 Tag/SQL92 过滤 | 不支持（Consumer 端自行过滤） |
| **消费模式** | Push（长轮询）+ Pull | Pull |
| **顺序消息** | 原生支持（MessageQueueSelector + OrderlyListener） | Partition 内天然有序 |
| **主从切换** | Dledger Raft 自动选主 / Controller 模式 | ISR + Controller 自动选主 |
| **消息回溯** | 支持按时间回溯 | 支持按时间/Offset 回溯 |
| **适用场景** | 业务消息（电商、金融、订单） | 大数据流处理（日志、监控、数据管道） |
| **单机 Topic 数** | 支持 5 万+（写入性能不退化） | 建议不超过几百个（过多性能退化） |
| **社区生态** | Apache 顶级项目，阿里巴巴主导 | Apache 顶级项目，Confluent 主导 |

> **面试要点**：RocketMQ 和 Kafka 的根本区别在于**设计目标不同**。Kafka 为大数据场景而生，追求极致吞吐量；RocketMQ 为业务消息场景而生，提供丰富的业务功能（事务、延迟、重试、过滤）。在**多 Topic、业务功能丰富**的场景选 RocketMQ；在**大数据流处理、日志收集**场景选 Kafka。

---

## 八、面试高频问题

### Q1：RocketMQ 如何保证消息不丢失？

**消息丢失的三个环节及解决方案：**

```
Producer → Broker → Consumer 全链路保证：

1. 生产端不丢：
   - 使用同步发送（send 方法），不用 sendOneway
   - 做好发送失败重试（retryTimesWhenSendFailed）
   - 对发送结果做校验，失败时记录日志或落库补偿

2. 存储端不丢：
   - 同步刷盘（SYNC_FLUSH）：消息写入磁盘后才返回成功
   - 同步复制（SYNC_MASTER）：主从都写入成功后才返回
   - Dledger 模式：过半节点写入成功才返回

3. 消费端不丢：
   - 业务处理成功后再返回 CONSUME_SUCCESS
   - 切勿先提交 Offset 再处理业务（先消费后提交）
   - 利用重试机制兜底：消费失败自动重投重试队列
```

### Q2：RocketMQ 的事务消息原理？和分布式事务有什么关系？

```
核心回答要点：
1. RocketMQ 事务消息解决的是"本地事务与消息发送的原子性"问题
2. 采用半消息机制：先发半消息（对 Consumer 不可见），再执行本地事务
3. 本地事务成功 → Commit 半消息 → Consumer 可消费
   本地事务失败 → Rollback 半消息 → 消息废弃
4. 若 Commit/Rollback 丢失 → Broker 定期回查 Producer 本地事务状态
5. 它实现的是"最终一致性"，不是强一致性
6. 适用场景：订单创建成功后发送物流消息、用户注册后发送积分消息等
```

### Q3：RocketMQ 如何实现顺序消息？有什么注意事项？

```
核心回答要点：
1. 全局顺序：Topic 只有 1 个 Queue → 牺牲并发，极少使用
2. 分区顺序：通过 MessageQueueSelector 将同一业务 Key 路由到同一 Queue
3. 消费端使用 MessageListenerOrderly（不是 MessageListenerConcurrently）
4. 注意事项：
   - 顺序消费失败会挂起当前 Queue，不会跳过（可能造成消费堆积）
   - Broker 宕机或扩缩容时，Queue 数量变化会破坏顺序
   - 顺序消息和高可用之间存在 trade-off
```

### Q4：RocketMQ 和 Kafka 的存储设计有什么区别？各有什么优劣？

```
核心回答要点：
1. Kafka：每个 Partition 对应独立的 Log Segment 文件
   - 优点：消费时顺序读，性能高
   - 缺点：Topic/Partition 多时写入变为随机 I/O

2. RocketMQ：所有 Topic 的消息混合写入 CommitLog + ConsumeQueue 索引
   - 优点：写入始终是顺序 I/O，多 Topic 下性能稳定
   - 缺点：消费时需要二次索引定位，读取可能是随机 I/O

3. 零拷贝：RocketMQ 用 mmap（适合小块随机读写），Kafka 用 sendfile（适合大块顺序传输）
4. 结论：Topic 少用 Kafka 性能更优，Topic 多用 RocketMQ 更稳定
```

### Q5：RocketMQ 的 NameServer 为什么不用 ZooKeeper？

```
核心回答要点：
1. MQ 路由信息不需要强一致性，最终一致即可
   - Broker 每 30 秒上报心跳，即使有短暂不一致也能通过下次心跳恢复
2. ZK 的 CP 特性在 MQ 场景下是过度设计
   - ZK 选举期间不可用，而 NameServer 任一节点可独立服务
3. ZK 在大规模集群下性能瓶颈明显
   - 每次 Broker 上下线触发大量 Watcher 回调和数据同步
4. NameServer 极其轻量
   - 代码量少，部署简单，运维成本低
   - 无状态设计，水平扩展方便
```

### Q6：消费消息积压了怎么办？

```
核心回答要点（分紧急处理和长期优化）：

紧急处理：
1. 快速扩容 Consumer 实例数（不超过 Queue 数量，否则多余的 Consumer 空闲）
2. 如果 Queue 数不够 → 临时创建一个新 Topic，增加 Queue 数
   → 用一个消费者从老 Topic 读消息，转发到新 Topic
   → 新 Topic 部署更多的 Consumer 消费
3. 如果消息可以丢弃（如过期数据） → 直接跳过（调整 Offset）

长期优化：
1. 提高单个 Consumer 的消费速度
   - 增大 consumeThreadMin / consumeThreadMax
   - 增大 pullBatchSize（单次拉取条数）
   - 优化业务逻辑处理耗时
2. 增加 Topic 的 Queue 数量以提高并行度
3. 监控告警：对消费延迟设置告警，提前发现堆积
```

### Q7：RocketMQ 如何实现延迟消息？为什么开源版只支持固定级别？

```
核心回答要点：
1. 实现原理：
   - 消息不直接投递到原 Topic，而是存到 SCHEDULE_TOPIC_XXXX
   - 定时任务按级别扫描，到期后恢复 Topic 并投递
2. 为什么是固定级别：
   - 固定级别可以按 delayLevel 分 Queue，同一 Queue 内到期时间有序
   - 扫描时只需检查 Queue 头部消息是否到期，时间复杂度 O(1)
   - 任意延时需要对所有消息排序，实现复杂且性能开销大
3. RocketMQ 5.x 引入了基于时间轮的任意延时消息
4. 替代方案：自建延迟服务 + Redis/数据库 + 定时轮询
```

### Q8：RocketMQ 的刷盘策略怎么选？同步刷盘和异步刷盘的区别？

```
核心回答要点：
1. 同步刷盘（SYNC_FLUSH）：
   - 消息写入内存后立即 fsync 到磁盘
   - 磁盘写入成功才返回 ACK
   - 数据零丢失，但吞吐量低（受磁盘 IOPS 限制）
   - 适用于金融等对数据安全性要求极高的场景

2. 异步刷盘（ASYNC_FLUSH）：
   - 消息写入 PageCache 后立即返回 ACK
   - 后台线程定期批量刷盘（默认间隔 500ms）
   - 吞吐量高，但宕机时可能丢失 PageCache 中未刷盘的消息
   - 适用于大多数业务场景

3. 生产建议：
   - 通常选择"异步刷盘 + 同步复制"
   - 即使 Master 宕机丢失 PageCache 数据，Slave 上仍有完整副本
   - 兼顾了性能和数据安全
```

---

## 九、核心知识速记表

| 知识点 | 关键数字 / 关键词 |
|--------|------------------|
| Broker 心跳间隔 | 30 秒 |
| NameServer 扫描间隔 | 10 秒 |
| Broker 超时判定 | 120 秒无心跳 |
| Producer/Consumer 路由更新 | 30 秒 |
| CommitLog 单文件大小 | 1GB |
| ConsumeQueue 单条索引大小 | 20 字节（8B offset + 4B size + 8B tagHash） |
| ConsumeQueue 单文件条目数 | 30 万条 |
| IndexFile 单文件大小 | 约 400MB |
| IndexFile 最大索引条目数 | 2000 万条 |
| 默认延迟级别 | 18 级（1s ~ 2h） |
| 消费重试次数 | 默认 16 次 |
| 事务回查次数 | 默认 15 次 |
| 长轮询挂起时间 | 默认 15 秒 |
| Consumer Rebalance 间隔 | 默认 20 秒 |
| Offset 提交间隔 | 默认 5 秒 |
| Dledger 最少节点数 | 3 个 |

---

> **总结**：RocketMQ 是一款**为业务消息场景深度优化**的消息中间件。面试中重点把握：(1) CommitLog 统一存储的设计思想及其与 Kafka 的对比；(2) 事务消息的半消息+回查机制；(3) 高可用方案（主从复制 → Dledger Raft）；(4) 消息不丢失的全链路保障。理解这些核心原理，在面试中即可从容应对。
