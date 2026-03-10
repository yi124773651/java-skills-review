# Kafka 核心原理 — 面试复习手册

---

## 一、Kafka 整体架构

### 1.1 核心组件

| 组件 | 说明 |
|------|------|
| **Broker** | Kafka 服务实例，一个 Kafka 集群由多个 Broker 组成，每个 Broker 负责存储部分分区数据 |
| **Topic** | 逻辑上的消息分类，生产者向 Topic 发送消息，消费者从 Topic 消费消息 |
| **Partition** | Topic 的物理分片，是 Kafka 并行处理和水平扩展的基本单元 |
| **Replica** | 分区的副本，分为 Leader Replica 和 Follower Replica，提供数据冗余和高可用 |
| **Producer** | 消息生产者，负责将消息发送到指定 Topic 的指定 Partition |
| **Consumer** | 消息消费者，从 Broker 拉取消息进行消费 |
| **Consumer Group** | 消费者组，组内消费者共同消费一个 Topic，每个 Partition 只能被组内一个 Consumer 消费 |

### 1.2 ZooKeeper 与 KRaft

**ZooKeeper 模式（Kafka 2.x 及之前）：**

- ZooKeeper 负责：
  - Broker 注册与发现（`/brokers/ids`）
  - Controller 选举
  - Topic 与 Partition 元数据管理
  - Consumer Group 的 Offset 存储（老版本，新版本已迁移到 `__consumer_offsets`）
  - ISR 列表维护
- 问题：ZooKeeper 成为性能瓶颈和运维负担，元数据更新延迟较大

**KRaft 模式（Kafka 3.x 起）：**

- Kafka 3.0 引入 KRaft（Kafka Raft）模式，目标是完全去除 ZooKeeper 依赖
- Kafka 3.3 标记 KRaft 为生产可用（Production Ready）
- Kafka 3.5 开始弃用 ZooKeeper 模式
- Kafka 4.0 计划完全移除 ZooKeeper 支持
- KRaft 核心变化：
  - 使用 Raft 协议在 Broker 之间选举 Controller
  - 元数据存储在内部 Topic `__cluster_metadata` 中
  - Controller Quorum 由多个 Broker 组成，自身管理元数据
  - 启动速度更快，分区上限大幅提升（支持百万级分区）

### 1.3 架构图（文本描述）

```
┌──────────────────────────────────────────────────────────────────────┐
│                        Kafka Cluster                                │
│                                                                      │
│  ┌─────────────┐   ┌─────────────┐   ┌─────────────┐               │
│  │  Broker-0   │   │  Broker-1   │   │  Broker-2   │               │
│  │             │   │             │   │             │               │
│  │ Topic-A     │   │ Topic-A     │   │ Topic-A     │               │
│  │  P0(Leader) │   │  P1(Leader) │   │  P2(Leader) │               │
│  │  P1(Follower│   │  P2(Follower│   │  P0(Follower│               │
│  │             │   │             │   │             │               │
│  │ Topic-B     │   │ Topic-B     │   │ Topic-B     │               │
│  │  P0(Follower│   │  P0(Leader) │   │  P1(Leader) │               │
│  └──────┬──────┘   └──────┬──────┘   └──────┬──────┘               │
│         │                 │                 │                        │
│         └────────┬────────┴────────┬────────┘                        │
│                  │   Controller    │                                  │
│                  │  (某个Broker)   │                                  │
│                  └────────┬────────┘                                  │
└───────────────────────────┼──────────────────────────────────────────┘
                            │
              ┌─────────────┼─────────────┐
              │             │             │
     ┌────────▼───┐  ┌─────▼──────┐  ┌──▼───────────┐
     │ Producer-1 │  │ Producer-2 │  │ Consumer     │
     │            │  │            │  │ Group-A      │
     └────────────┘  └────────────┘  │  Consumer-1  │
                                     │  Consumer-2  │
                                     │  Consumer-3  │
                                     └──────────────┘
```

> **面试要点**：Kafka 的核心思想是"分布式提交日志"，Producer 追加写入消息到分区日志末尾，Consumer 通过 Offset 拉取消息。所有读写都发生在 Leader Replica 上，Follower 仅负责同步数据。

---

## 二、Topic 与 Partition

### 2.1 Partition 分区的作用

1. **并行度提升**：每个 Partition 可以独立读写，多个 Partition 可以分布在不同 Broker 上并行处理
2. **负载均衡**：消息均匀分布在各 Partition，避免单节点热点
3. **水平扩展**：增加 Partition 数量即可提升 Topic 的吞吐量
4. **有序性保证**：单个 Partition 内消息严格有序（全局有序需要单 Partition，但会牺牲并行度）

### 2.2 分区策略

Kafka Producer 发送消息时，通过 `Partitioner` 接口决定消息发往哪个分区：

```java
public interface Partitioner extends Configurable, Closeable {
    int partition(String topic, Object key, byte[] keyBytes,
                  Object value, byte[] valueBytes, Cluster cluster);
}
```

**内置分区策略：**

| 策略 | 说明 | 适用场景 |
|------|------|----------|
| **轮询（RoundRobin）** | 消息依次分配到各分区，key 为 null 时的默认策略（Kafka 2.4 之前） | 消息均匀分布，无需保证 key 有序 |
| **按 Key Hash** | 对 key 做 murmur2 哈希后取模，`Utils.toPositive(Utils.murmur2(keyBytes)) % numPartitions` | 同一 key 的消息始终发往同一分区，保证 key 级别有序 |
| **Sticky（粘性分区）** | Kafka 2.4 引入，key 为 null 时，优先填满当前 batch 对应的分区，减少请求次数 | 提升批量发送效率，减少延迟 |
| **自定义分区器** | 实现 `Partitioner` 接口 | 业务自定义路由逻辑 |

**自定义分区器示例：**

```java
public class OrderPartitioner implements Partitioner {
    @Override
    public int partition(String topic, Object key, byte[] keyBytes,
                         Object value, byte[] valueBytes, Cluster cluster) {
        List<PartitionInfo> partitions = cluster.partitionsForTopic(topic);
        int numPartitions = partitions.size();
        // 按订单ID路由，保证同一订单的消息有序
        String orderId = (String) key;
        return Math.abs(orderId.hashCode()) % numPartitions;
    }
}
```

### 2.3 分区数量的选择考量

| 考量因素 | 说明 |
|----------|------|
| 吞吐量需求 | 期望吞吐量 / 单分区吞吐量 = 最小分区数 |
| Consumer 数量 | 分区数 >= 消费者数，否则有消费者空闲 |
| Broker 数量 | 分区分散在各 Broker 上，单 Broker 分区不宜过多（建议 < 4000） |
| 端到端延迟 | 分区越多，端到端延迟可能越高（Rebalance 耗时增加） |
| 文件句柄 | 每个分区对应一组文件（.log/.index/.timeindex），分区过多消耗大量文件句柄 |
| Leader 选举 | Controller 需要为所有分区选举 Leader，分区过多会拖慢故障恢复 |

> **经验值**：单个 Topic 的分区数通常设为 Broker 数量的 1~3 倍，起步可以设小一些（如 6~12），后续按需扩容。**注意：Kafka 分区只能增加不能减少。**

### 2.4 Partition 与 Consumer Group 的关系

```
Topic-A: 6 个分区 (P0, P1, P2, P3, P4, P5)

Consumer Group-1 (3 个消费者):
  Consumer-1 → P0, P1
  Consumer-2 → P2, P3
  Consumer-3 → P4, P5

Consumer Group-2 (6 个消费者):
  Consumer-1 → P0
  Consumer-2 → P1
  Consumer-3 → P2
  Consumer-4 → P3
  Consumer-5 → P4
  Consumer-6 → P5

Consumer Group-3 (8 个消费者):
  Consumer-1 → P0
  Consumer-2 → P1
  ...
  Consumer-6 → P5
  Consumer-7 → 空闲（无分区可分配）
  Consumer-8 → 空闲（无分区可分配）
```

**核心规则**：
- 一个 Partition 在同一个 Consumer Group 内只能被一个 Consumer 消费
- 一个 Consumer 可以消费多个 Partition
- 不同 Consumer Group 之间互不影响，可以各自独立消费同一 Topic 的全量数据
- Consumer 数量 > Partition 数量时，多余的 Consumer 处于空闲状态

---

## 三、副本机制与 ISR

### 3.1 Leader / Follower 副本

- 每个 Partition 有一个 Leader Replica 和零到多个 Follower Replica
- **所有读写请求都由 Leader 处理**（Kafka 2.4 之后支持 Follower 读取，但生产环境不常用）
- Follower 不断从 Leader 拉取（Fetch）消息进行同步
- 副本因子（`replication.factor`）决定副本总数，通常设为 3

### 3.2 ISR（In-Sync Replicas）

**ISR 是与 Leader 保持同步的副本集合，包含 Leader 自身。**

```
所有副本 (AR) = ISR + OSR

AR  (Assigned Replicas)：分区的所有副本
ISR (In-Sync Replicas)：与 Leader 同步的副本集合
OSR (Out-of-Sync Replicas)：与 Leader 不同步的副本集合
```

**ISR 判定条件（Kafka 0.9.0 之后）：**
- Follower 在 `replica.lag.time.max.ms`（默认 30 秒）时间内向 Leader 发送过 Fetch 请求
- 不再使用消息条数（`replica.lag.max.messages`）来判定，因为突发流量容易导致误判

### 3.3 LEO 和 HW

```
                    HW                    LEO
                    ↓                      ↓
┌─────┬─────┬─────┬─────┬─────┬─────┬─────┐
│  0  │  1  │  2  │  3  │  4  │  5  │  6  │  ← Leader
└─────┴─────┴─────┴─────┴─────┴─────┴─────┘
                    ↑
          消费者只能读到这里

┌─────┬─────┬─────┬─────┬─────┐
│  0  │  1  │  2  │  3  │  4  │              ← Follower-1 (LEO=5)
└─────┴─────┴─────┴─────┴─────┘

┌─────┬─────┬─────┐
│  0  │  1  │  2  │                          ← Follower-2 (LEO=3)
└─────┴─────┴─────┘

HW = min(Leader LEO, Follower-1 LEO, Follower-2 LEO) = 3
```

| 概念 | 全称 | 说明 |
|------|------|------|
| **LEO** | Log End Offset | 每个副本的日志末端偏移量，即下一条待写入消息的 Offset |
| **HW** | High Watermark（高水位） | 所有 ISR 副本中最小的 LEO，消费者只能读取 HW 之前的消息 |
| **LSO** | Log Stable Offset | 事务场景下，已提交事务的最大 Offset |

**HW 的作用**：
- 保证消费者只能读到所有 ISR 副本都已同步的消息
- 即使 Leader 宕机，新 Leader 也有该消息，不会出现数据不一致

**HW 的更新机制**：
1. Follower 向 Leader 发送 Fetch 请求，携带自己的 LEO
2. Leader 收到 Fetch 请求后，更新自身记录的该 Follower 的 LEO
3. Leader 重新计算 HW = min(所有 ISR 副本的 LEO)
4. Leader 在 Fetch 响应中携带最新的 HW 返回给 Follower
5. Follower 更新自己的 HW = min(自身 LEO, Leader 返回的 HW)

> **注意**：HW 更新有一个"延迟一轮"的问题，可能导致数据丢失或数据不一致。Kafka 0.11 引入了 **Leader Epoch** 机制来解决此问题。

### 3.4 Leader 选举机制

**Controller 负责 Leader 选举**：

1. 集群中有一个 Broker 被选举为 Controller（通过 ZooKeeper 或 KRaft）
2. 当 Leader 所在 Broker 宕机时，Controller 从该分区的 ISR 列表中选择一个 Follower 作为新 Leader
3. 选举策略：ISR 中第一个存活的副本（按 ISR 列表顺序）
4. 如果 ISR 为空：
   - `unclean.leader.election.enable=true`：允许从 OSR 中选举（可能丢数据）
   - `unclean.leader.election.enable=false`（默认）：分区不可用，等待 ISR 中的副本恢复

**Controller 选举流程（ZooKeeper 模式）**：
- 各 Broker 启动时尝试在 ZooKeeper 的 `/controller` 节点创建临时节点
- 创建成功的 Broker 成为 Controller
- Controller 宕机后，临时节点消失，其他 Broker 竞争新的 Controller

**Controller 选举流程（KRaft 模式）**：
- 使用 Raft 协议进行 Controller 选举
- Controller Quorum 中的节点通过日志复制达成共识
- 选举更快，无需依赖外部系统

### 3.5 副本同步流程

```
时间线：

T1: Producer 发送消息 M1 到 Leader
    Leader: [M1]         LEO=1, HW=0
    Follower-1: []       LEO=0
    Follower-2: []       LEO=0

T2: Follower-1 发送 Fetch(LEO=0)，拉取到 M1
    Leader: [M1]         LEO=1, HW=0 → 因为还有 Follower-2 的 LEO=0
    Follower-1: [M1]     LEO=1
    Follower-2: []       LEO=0

T3: Follower-2 发送 Fetch(LEO=0)，拉取到 M1
    Leader: [M1]         LEO=1, HW=0→1（所有 ISR 的 LEO 都 >= 1）
    Follower-1: [M1]     LEO=1
    Follower-2: [M1]     LEO=1

T4: Consumer 现在可以消费 M1（HW=1）
```

### 3.6 ISR 收缩与扩展

**ISR 收缩（Shrink）**：
- Follower 在 `replica.lag.time.max.ms` 时间内未发送 Fetch 请求
- Leader 将该 Follower 从 ISR 中移除，加入 OSR
- 触发场景：Follower 宕机、Full GC、网络故障、磁盘 I/O 繁忙

**ISR 扩展（Expand）**：
- OSR 中的 Follower 追上 Leader（其 LEO >= Leader 的 HW）
- Leader 将该 Follower 从 OSR 移回 ISR

### 3.7 min.insync.replicas 参数

```properties
# 最少同步副本数，与 acks=all 配合使用
min.insync.replicas=2
```

- 当 `acks=all` 时，Producer 发送消息需要等待所有 ISR 副本确认
- 如果 ISR 中的副本数 < `min.insync.replicas`，Broker 拒绝写入，抛出 `NotEnoughReplicasException`
- **最佳实践**：`replication.factor=3` + `min.insync.replicas=2` + `acks=all`
  - 允许一个副本故障，同时保证数据不丢失

---

## 四、消息存储机制

### 4.1 日志分段存储（LogSegment）

每个 Partition 对应一个目录（如 `topic-0/`），目录下存放多个日志段文件：

```
topic-0/
├── 00000000000000000000.log        # 第一个日志段，起始 Offset = 0
├── 00000000000000000000.index      # 稀疏位移索引
├── 00000000000000000000.timeindex  # 时间戳索引
├── 00000000000000368769.log        # 第二个日志段，起始 Offset = 368769
├── 00000000000000368769.index
├── 00000000000000368769.timeindex
├── 00000000000000737538.log        # 第三个日志段
├── 00000000000000737538.index
├── 00000000000000737538.timeindex
└── leader-epoch-checkpoint
```

- 文件名为该日志段的**起始 Offset**，用 0 左填充到 20 位
- 日志段大小由 `log.segment.bytes`（默认 1GB）或 `log.roll.ms` / `log.roll.hours` 控制
- 当活跃日志段达到大小限制或时间限制时，滚动创建新的日志段

### 4.2 .log + .index + .timeindex 文件

**`.log` 文件**：存储实际的消息数据，消息按顺序追加写入

**`.index` 文件（位移索引）**：
- 稀疏索引，不是每条消息都有索引项
- 每隔 `log.index.interval.bytes`（默认 4KB）的消息写入一个索引项
- 索引项格式：`<相对 Offset, 物理位置>`
- 查找过程：二分查找定位到最近的索引项 → 顺序扫描 .log 文件

**`.timeindex` 文件（时间戳索引）**：
- 稀疏索引，每个索引项格式：`<时间戳, 相对 Offset>`
- 用于按时间戳查找消息（如 `offsetsForTimes()` API）

**消息查找流程示例**（查找 Offset=368773 的消息）：

```
1. 根据文件名二分查找，定位到日志段 00000000000000368769
2. 计算相对 Offset = 368773 - 368769 = 4
3. 在 .index 文件中二分查找，找到 <= 4 的最大索引项 → (3, 位置497)
4. 从 .log 文件的位置 497 开始顺序扫描，找到 Offset=368773 的消息
```

### 4.3 顺序写磁盘（为什么快）

- Kafka 的消息写入是**追加写**（Append-Only），只在文件末尾追加数据
- 顺序写磁盘的速度可达 **600MB/s**，接近内存的随机写速度
- 机械磁盘随机写只有约 **100KB/s**，性能差距 6000 倍
- SSD 上顺序写也明显优于随机写，因为减少了写放大和 GC 开销
- 操作系统对顺序 I/O 有预读优化（Read-Ahead），进一步提升性能

### 4.4 零拷贝（sendfile 系统调用）

**传统数据传输（4 次拷贝 + 4 次上下文切换）：**

```
磁盘 → 内核缓冲区(PageCache) → 用户空间缓冲区 → Socket缓冲区 → 网卡
          (DMA拷贝)              (CPU拷贝)        (CPU拷贝)    (DMA拷贝)
```

**sendfile 零拷贝（2 次拷贝 + 2 次上下文切换）：**

```
磁盘 → 内核缓冲区(PageCache) ────────────────→ 网卡
          (DMA拷贝)           (DMA gather拷贝)
```

- 数据直接从 PageCache 传输到网卡，**不经过用户空间**
- 减少 2 次 CPU 拷贝和 2 次上下文切换
- Java 中通过 `FileChannel.transferTo()` 方法调用底层 `sendfile` 系统调用
- Kafka 消费者拉取消息时使用零拷贝，生产者写入时不使用（因为需要在用户空间做校验和处理）

### 4.5 页缓存（PageCache）

- Kafka 不维护自己的缓存，完全依赖操作系统的 PageCache
- 优势：
  - 避免 JVM GC 的影响（数据在 JVM 堆外）
  - 利用操作系统的内存管理，进程重启后缓存仍然有效
  - 写入 PageCache 即返回，由操作系统异步刷盘（`flush`）
- Kafka 建议给 PageCache 预留足够内存（至少保证活跃日志段能全部缓存在内存中）
- 关键参数：
  - `log.flush.interval.messages`：多少条消息后强制刷盘
  - `log.flush.interval.ms`：多长时间后强制刷盘
  - 生产环境通常不手动配置，交给操作系统管理

### 4.6 消息压缩

| 压缩算法 | 压缩比 | 压缩速度 | 解压速度 | 适用场景 |
|----------|--------|----------|----------|----------|
| **gzip** | 最高 | 慢 | 中等 | 带宽受限，CPU 富余 |
| **snappy** | 中等 | 快 | 快 | 均衡场景 |
| **lz4** | 中等 | 最快 | 最快 | 追求低延迟（推荐） |
| **zstd** | 高 | 较快 | 快 | Kafka 2.1+ 推荐，综合性能最佳 |

**压缩的层次**：
- Producer 端压缩：配置 `compression.type`，整个 batch 压缩后发送
- Broker 端：默认保持 Producer 的压缩格式（`compression.type=producer`）
- Consumer 端解压：Consumer 读取时自动解压

> **注意**：Broker 配置的压缩类型与 Producer 不同时，Broker 需要先解压再重新压缩，消耗大量 CPU。应尽量保持一致。

---

## 五、生产者原理

### 5.1 消息发送流程

```
                         Main 线程                              Sender 线程
┌──────────┐    ┌──────────────┐    ┌────────────┐    ┌──────────────────────┐
│ Producer │───→│ Interceptors │───→│ Serializer │───→│     Partitioner      │
│  .send() │    │  (拦截器链)   │    │  (序列化器) │    │  (分区器,决定分区)   │
└──────────┘    └──────────────┘    └────────────┘    └──────────┬───────────┘
                                                                │
                                                                ▼
                                                    ┌───────────────────┐
                                                    │ RecordAccumulator │
                                                    │   (消息累加器)     │
                                                    │                   │
                                                    │  ┌─────────────┐  │
                                                    │  │ P0: batch1  │  │
                                                    │  │     batch2  │  │
                                                    │  ├─────────────┤  │
                                                    │  │ P1: batch1  │  │
                                                    │  ├─────────────┤  │
                                                    │  │ P2: batch1  │  │
                                                    │  └─────────────┘  │
                                                    └────────┬──────────┘
                                                             │
                                                             ▼
                                                    ┌─────────────────┐
                                                    │  Sender 线程     │
                                                    │  (NetworkClient) │
                                                    │                  │
                                                    │  按 Broker 分组   │
                                                    │  构建 Request     │
                                                    └────────┬─────────┘
                                                             │
                                                             ▼
                                                    ┌──────────────┐
                                                    │   Broker     │
                                                    └──────────────┘
```

**详细流程说明**：

1. **拦截器（Interceptors）**：`ProducerInterceptor.onSend()` 在发送前对消息进行处理（如添加 Header、统计）
2. **序列化器（Serializer）**：将 Key 和 Value 序列化为字节数组
3. **分区器（Partitioner）**：决定消息发往哪个分区
4. **RecordAccumulator**：为每个分区维护一个双端队列（Deque），消息追加到队列尾部的 batch 中
   - `batch.size`（默认 16KB）：单个 batch 的大小
   - `buffer.memory`（默认 32MB）：缓冲区总大小
   - 当缓冲区满时，`send()` 方法阻塞，超过 `max.block.ms` 抛出异常
5. **Sender 线程**：后台运行，将就绪的 batch 按目标 Broker 分组，通过 `NetworkClient` 发送
   - `linger.ms`（默认 0）：等待更多消息填充 batch 的时间
   - `max.in.flight.requests.per.connection`（默认 5）：每个连接允许未确认的请求数

### 5.2 acks 参数详解

| acks 值 | 含义 | 可靠性 | 吞吐量 | 延迟 |
|---------|------|--------|--------|------|
| **0** | Producer 不等待 Broker 确认，发送即忘 | 最低，可能丢消息 | 最高 | 最低 |
| **1** | 等待 Leader 写入成功即返回 | 中等，Leader 宕机可能丢消息 | 中等 | 中等 |
| **all / -1** | 等待所有 ISR 副本写入成功 | 最高，需配合 `min.insync.replicas` | 最低 | 最高 |

**`acks=all` 的数据丢失风险**：
- 如果 ISR 中只有 Leader 一个副本（其他 Follower 已被移出 ISR），`acks=all` 等价于 `acks=1`
- 解决方案：设置 `min.insync.replicas=2`，确保 ISR 至少有 2 个副本才允许写入

### 5.3 重试机制与幂等性

**重试机制**：

```properties
# 重试次数（Kafka 2.1+ 默认为 Integer.MAX_VALUE）
retries=3
# 重试间隔
retry.backoff.ms=100
# 消息发送超时时间（包含重试时间）
delivery.timeout.ms=120000
```

**幂等性 Producer**：

```properties
enable.idempotence=true  # Kafka 3.0+ 默认为 true
```

- 解决的问题：网络抖动导致 Producer 重试，Broker 可能收到重复消息
- 实现原理：
  - Broker 为每个 Producer 分配一个 **Producer ID（PID）**
  - 每条消息携带 **序列号（Sequence Number）**，单调递增
  - Broker 端对 `<PID, Partition, SeqNum>` 做去重
  - 如果收到的 SeqNum = 期望值，写入成功
  - 如果 SeqNum < 期望值，说明是重复消息，返回 `DuplicateSequenceException`（但不写入）
  - 如果 SeqNum > 期望值 + 1，说明有消息丢失，返回 `OutOfOrderSequenceException`

> **注意**：幂等性只能保证**单分区单会话**的 Exactly-Once，Producer 重启后 PID 会变化。跨分区、跨会话需要事务机制。

**幂等性对参数的要求**：
- `acks=all`（强制）
- `max.in.flight.requests.per.connection <= 5`（强制）
- `retries > 0`（强制）

### 5.4 批量发送与 linger.ms

```properties
# batch 大小，默认 16384(16KB)
batch.size=16384
# 等待填充 batch 的时间，默认 0（立即发送）
linger.ms=5
```

- `linger.ms=0`：消息立即发送，延迟最低，但吞吐量可能不高
- `linger.ms > 0`：Sender 线程等待指定毫秒数，让更多消息填充到同一 batch，提升吞吐量
- 实际发送时机：`batch.size` 满了 **或** `linger.ms` 到期，两者取先到的

### 5.5 生产者拦截器

```java
public interface ProducerInterceptor<K, V> extends Configurable, AutoCloseable {
    // 发送前调用，可以修改消息
    ProducerRecord<K, V> onSend(ProducerRecord<K, V> record);

    // 消息被确认或失败时调用
    void onAcknowledgement(RecordMetadata metadata, Exception exception);

    void close();
}
```

**应用场景**：
- 消息审计：统计发送成功/失败数量
- 消息增强：自动添加 Header（如 traceId、时间戳）
- 消息过滤：拦截不合规的消息

---

## 六、消费者原理

### 6.1 消费者组与 Rebalance

**Consumer Group** 是 Kafka 实现消息广播和负载均衡的核心机制：

- **点对点模型**：所有 Consumer 在同一个 Group，每条消息只被一个 Consumer 消费
- **发布订阅模型**：每个 Consumer 在不同的 Group，每条消息被所有 Group 各消费一次

**Rebalance（再平衡）** 是指 Consumer Group 中分区的重新分配过程。

### 6.2 Rebalance 触发条件

| 触发条件 | 说明 |
|----------|------|
| Consumer 加入 Group | 新消费者上线 |
| Consumer 离开 Group | 消费者主动关闭或被判定为死亡（`session.timeout.ms` 超时） |
| Consumer 心跳超时 | 未在 `session.timeout.ms` 内发送心跳 |
| Consumer 处理超时 | 两次 `poll()` 间隔超过 `max.poll.interval.ms` |
| Topic 分区数变化 | 增加分区数 |
| 订阅的 Topic 变化 | 使用正则订阅时，匹配到新的 Topic |

**Rebalance 的问题**：
- **STW（Stop The World）**：Rebalance 期间，所有消费者停止消费
- 影响消费延迟和吞吐量
- 大规模 Consumer Group 的 Rebalance 可能持续数分钟

**避免不必要的 Rebalance**：

```properties
# 心跳间隔，建议设为 session.timeout.ms 的 1/3
heartbeat.interval.ms=3000
# 会话超时，适当增大以避免误判
session.timeout.ms=45000
# 两次 poll 的最大间隔，根据业务处理时间设置
max.poll.interval.ms=300000
# 每次 poll 的最大记录数，减小可以降低处理时间
max.poll.records=500
```

### 6.3 分区分配策略

Kafka 提供了 4 种分区分配策略，通过 `partition.assignment.strategy` 配置：

**1. Range（范围分配，默认）**

```
Topic-A: P0, P1, P2, P3, P4  (5个分区)
Consumer Group: C0, C1, C2    (3个消费者)

按 Partition 数 / Consumer 数 = 5/3 = 1...2

C0 → P0, P1  (多分一个)
C1 → P2, P3  (多分一个)
C2 → P4

问题：如果订阅了多个 Topic，C0 总是多分配，导致数据倾斜
```

**2. RoundRobin（轮询分配）**

```
所有 Topic 的所有 Partition 排序后，轮询分配给各 Consumer

C0 → P0, P3
C1 → P1, P4
C2 → P2

更均匀，但要求 Group 内所有 Consumer 订阅相同的 Topic
```

**3. Sticky（粘性分配，Kafka 0.11+）**

- 目标1：分配尽可能均匀
- 目标2：Rebalance 时，尽可能保留现有分配，减少分区迁移
- 优于 Range 和 RoundRobin，减少 Rebalance 带来的状态重建开销

**4. CooperativeSticky（协作式粘性分配，Kafka 2.4+）**

- 基于 Sticky 策略的增量式 Rebalance（Incremental Cooperative Rebalance）
- 传统 Rebalance：所有分区全部撤销 → 重新分配（Eager Protocol）
- CooperativeSticky：只撤销需要迁移的分区，其他分区继续消费
- **大幅减少 Rebalance 对消费的影响**，是 Kafka 3.1+ 的默认策略

```
传统 Eager Rebalance:
  T1: 所有 Consumer 停止消费，释放所有分区
  T2: 等待所有 Consumer 加入
  T3: 重新分配所有分区
  T4: Consumer 开始消费

Cooperative Rebalance:
  T1: 只有需要迁移的分区的 Consumer 停止消费该分区
  T2: 其他 Consumer 继续正常消费
  T3: 分区迁移完成，新 Consumer 开始消费被迁移的分区
```

### 6.4 Offset 管理

**自动提交**：

```properties
enable.auto.commit=true          # 默认 true
auto.commit.interval.ms=5000     # 默认 5000ms
```

- 后台线程定期提交当前消费位移
- 问题：可能导致重复消费（消费后未提交就崩溃）或消息丢失（提交后处理失败）

**手动提交**：

```java
// 同步提交（阻塞等待，可靠但影响吞吐量）
consumer.commitSync();

// 异步提交（非阻塞，但失败时不会重试）
consumer.commitAsync((offsets, exception) -> {
    if (exception != null) {
        log.error("Commit failed for offsets: {}", offsets, exception);
    }
});

// 提交指定分区的指定 Offset
Map<TopicPartition, OffsetAndMetadata> offsets = new HashMap<>();
offsets.put(new TopicPartition("topic", 0),
            new OffsetAndMetadata(lastOffset + 1));
consumer.commitSync(offsets);
```

**最佳实践**：同步 + 异步组合

```java
try {
    while (true) {
        ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(100));
        // 处理消息...
        consumer.commitAsync(); // 正常情况用异步提交
    }
} catch (Exception e) {
    log.error("Consumer error", e);
} finally {
    try {
        consumer.commitSync(); // 关闭前用同步提交确保最后的 Offset 提交成功
    } finally {
        consumer.close();
    }
}
```

### 6.5 __consumer_offsets 内部 Topic

- Kafka 将消费者的 Offset 存储在内部 Topic `__consumer_offsets` 中
- 该 Topic 默认 50 个分区，3 个副本
- 消息格式：Key = `<group.id, topic, partition>`，Value = `<offset, metadata, timestamp>`
- 定位分区：`Math.abs(groupId.hashCode()) % 50`
- 该 Topic 也支持日志压缩（Log Compaction），只保留每个 Key 的最新值

### 6.6 消费者拦截器

```java
public interface ConsumerInterceptor<K, V> extends Configurable, AutoCloseable {
    // poll() 返回前调用，可以修改消息集合
    ConsumerRecords<K, V> onConsume(ConsumerRecords<K, V> records);

    // Offset 提交后调用
    void onCommit(Map<TopicPartition, OffsetAndMetadata> offsets);

    void close();
}
```

**应用场景**：
- 消息过滤：过滤过期消息（如超过 TTL 的消息）
- 消费监控：统计消费延迟、消费速率
- 消息解密：对加密消息进行解密

---

## 七、Kafka 高吞吐量的原因（总结）

| 技术手段 | 说明 | 性能提升 |
|----------|------|----------|
| **顺序写磁盘** | 消息追加到日志末尾，避免随机 I/O | 磁盘写入速度可达 600MB/s |
| **零拷贝** | sendfile 系统调用，数据不经过用户空间 | 减少 2 次 CPU 拷贝和 2 次上下文切换 |
| **页缓存（PageCache）** | 利用操作系统缓存，写入 PageCache 即返回 | 接近内存读写速度 |
| **批量发送** | 多条消息合并成 batch 发送，减少网络往返 | 降低 RPC 开销 |
| **消息压缩** | batch 级别压缩，减少网络传输量 | 网络带宽节省 50%~80% |
| **分区并行** | 多 Partition 分布在多 Broker，并行读写 | 线性扩展吞吐量 |
| **Pull 模式** | Consumer 主动拉取，控制消费速率 | 避免 Broker 推送压垮 Consumer |
| **稀疏索引** | 日志段配合稀疏索引，快速定位消息 | O(log N) 查找效率 |

**面试口诀（记忆要点）**：

> **"顺零页，批压分，拉索引"**
> - 顺：顺序写
> - 零：零拷贝
> - 页：页缓存
> - 批：批量发送
> - 压：消息压缩
> - 分：分区并行
> - 拉：Pull 模式
> - 索引：稀疏索引快速查找

---

## 八、Kafka 事务

### 8.1 幂等性 Producer（回顾）

```properties
enable.idempotence=true
```

- 保证单分区、单会话内的 Exactly-Once
- 通过 `<PID, SeqNum>` 去重
- 局限：Producer 重启后 PID 变化，无法跨会话保证；无法跨分区保证

### 8.2 事务性 Producer（Exactly-Once 语义）

```properties
# 启用事务必须配置 transactional.id
transactional.id=my-transactional-producer
# 事务超时，默认 60s
transaction.timeout.ms=60000
```

**事务 API 使用示例**：

```java
Properties props = new Properties();
props.put(ProducerConfig.TRANSACTIONAL_ID_CONFIG, "my-tx-producer");
props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

KafkaProducer<String, String> producer = new KafkaProducer<>(props);
producer.initTransactions();  // 初始化事务

try {
    producer.beginTransaction();  // 开启事务

    // 发送多条消息到不同分区/Topic
    producer.send(new ProducerRecord<>("topic-1", "key1", "value1"));
    producer.send(new ProducerRecord<>("topic-2", "key2", "value2"));

    // 提交消费者的 Offset（Consume-Transform-Produce 模式）
    producer.sendOffsetsToTransaction(offsets, consumerGroupMetadata);

    producer.commitTransaction();  // 提交事务
} catch (ProducerFencedException e) {
    // 有其他相同 transactional.id 的 Producer 活跃
    producer.close();
} catch (KafkaException e) {
    producer.abortTransaction();  // 中止事务
}
```

**事务实现原理**：

1. **Transaction Coordinator**：每个事务性 Producer 对应一个 Transaction Coordinator（位于某个 Broker 上）
2. **`__transaction_state`** 内部 Topic：存储事务状态日志
3. **两阶段提交**：
   - Phase 1：Producer 向 Coordinator 发送 EndTransaction 请求
   - Phase 2：Coordinator 向所有涉及的 Partition 写入 Transaction Marker（COMMIT 或 ABORT）
4. **Epoch 机制**：防止僵尸 Producer（旧的 Producer 实例通过 Epoch 被隔离）

**事务流程**：

```
Producer                    Coordinator                 Broker(Partition)
   │                            │                            │
   │── InitProducerIdRequest ──→│                            │
   │←─ 返回 PID + Epoch ────────│                            │
   │                            │                            │
   │── AddPartitionsToTxn ─────→│                            │
   │                            │── 记录 txn 状态 ──→         │
   │                            │                            │
   │── ProduceRequest ──────────│────────────────────────→   │
   │                            │                            │
   │── EndTransaction(COMMIT)──→│                            │
   │                            │── WriteTxnMarker(COMMIT)──→│
   │                            │── 更新 txn 状态为完成 ──→   │
   │←─────── 返回成功 ──────────│                            │
```

### 8.3 read_committed / read_uncommitted

Consumer 端配置 `isolation.level`：

| 值 | 说明 |
|----|------|
| `read_uncommitted`（默认） | 读取所有消息，包括未提交事务的消息 |
| `read_committed` | 只读取已提交事务的消息和非事务消息，跳过已中止事务的消息 |

```properties
# Consumer 配置
isolation.level=read_committed
```

- 使用 `read_committed` 时，Consumer 读取的上限是 **LSO（Log Stable Offset）** 而非 HW
- LSO = 第一个未完成事务的起始 Offset
- 如果有长时间未完成的事务，会阻塞 `read_committed` 消费者读取后续消息

---

## 九、Kafka 集群与运维要点

### 9.1 Broker 扩容

**扩容步骤**：
1. 启动新 Broker，加入集群（配置相同的 `zookeeper.connect` 或 KRaft Controller 地址）
2. 新 Broker 自动注册，但**不会自动分配已有 Topic 的分区**
3. 使用 `kafka-reassign-partitions.sh` 工具手动迁移分区到新 Broker
4. 迁移完成后，副本数据自动同步

```bash
# 生成迁移计划
kafka-reassign-partitions.sh --bootstrap-server localhost:9092 \
  --topics-to-move-json-file topics.json \
  --broker-list "0,1,2,3" \
  --generate

# 执行迁移
kafka-reassign-partitions.sh --bootstrap-server localhost:9092 \
  --reassignment-json-file reassignment.json \
  --execute

# 验证迁移状态
kafka-reassign-partitions.sh --bootstrap-server localhost:9092 \
  --reassignment-json-file reassignment.json \
  --verify
```

### 9.2 分区再平衡

**Preferred Leader Election（首选 Leader 选举）**：
- 每个分区的 AR 列表中的第一个副本为 Preferred Leader
- 随着时间推移和故障恢复，Leader 可能不在 Preferred 节点上，导致负载不均
- 通过 `kafka-leader-election.sh` 触发首选 Leader 选举
- 或配置 `auto.leader.rebalance.enable=true`（默认开启）自动平衡

### 9.3 关键配置参数表

#### Broker 端关键参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `broker.id` | - | Broker 唯一标识，集群内必须唯一 |
| `log.dirs` | `/tmp/kafka-logs` | 日志存储目录，可配置多个目录（逗号分隔）分散 I/O |
| `num.partitions` | 1 | 新建 Topic 的默认分区数 |
| `default.replication.factor` | 1 | 新建 Topic 的默认副本因子 |
| `min.insync.replicas` | 1 | ISR 最少副本数 |
| `unclean.leader.election.enable` | false | 是否允许非 ISR 副本成为 Leader |
| `log.retention.hours` | 168 (7天) | 日志保留时间 |
| `log.retention.bytes` | -1 (无限) | 日志保留大小 |
| `log.segment.bytes` | 1073741824 (1GB) | 日志段大小 |
| `log.cleanup.policy` | delete | 日志清理策略：delete / compact |
| `message.max.bytes` | 1048588 (~1MB) | 单条消息最大字节数 |
| `replica.lag.time.max.ms` | 30000 | Follower 同步超时，超过该时间移出 ISR |
| `num.network.threads` | 3 | 网络请求处理线程数 |
| `num.io.threads` | 8 | 磁盘 I/O 处理线程数 |

#### Producer 端关键参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `acks` | all (Kafka 3.0+) | 确认级别：0/1/all |
| `retries` | Integer.MAX_VALUE (Kafka 2.1+) | 重试次数 |
| `retry.backoff.ms` | 100 | 重试间隔 |
| `batch.size` | 16384 (16KB) | 批量大小 |
| `linger.ms` | 0 | 等待填充 batch 的时间 |
| `buffer.memory` | 33554432 (32MB) | 发送缓冲区大小 |
| `max.block.ms` | 60000 | 缓冲区满时 send() 阻塞的最大时间 |
| `max.in.flight.requests.per.connection` | 5 | 每个连接未确认请求的上限 |
| `compression.type` | none | 压缩类型：none/gzip/snappy/lz4/zstd |
| `enable.idempotence` | true (Kafka 3.0+) | 是否开启幂等性 |
| `transactional.id` | null | 事务 ID |

#### Consumer 端关键参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `group.id` | - | 消费者组 ID |
| `enable.auto.commit` | true | 是否自动提交 Offset |
| `auto.commit.interval.ms` | 5000 | 自动提交间隔 |
| `auto.offset.reset` | latest | 无初始 Offset 时的策略：earliest/latest/none |
| `max.poll.records` | 500 | 单次 poll 最大记录数 |
| `max.poll.interval.ms` | 300000 (5min) | 两次 poll 最大间隔 |
| `session.timeout.ms` | 45000 | 会话超时时间 |
| `heartbeat.interval.ms` | 3000 | 心跳间隔 |
| `fetch.min.bytes` | 1 | 最小拉取字节数 |
| `fetch.max.wait.ms` | 500 | 最大等待时间 |
| `isolation.level` | read_uncommitted | 事务隔离级别 |
| `partition.assignment.strategy` | RangeAssignor, CooperativeStickyAssignor | 分区分配策略 |

---

## 十、面试高频问题

### Q1：Kafka 为什么这么快？

**答**：Kafka 高吞吐量主要得益于以下设计：

1. **顺序写磁盘**：消息以追加方式写入日志文件末尾，避免随机 I/O，磁盘顺序写速度可达 600MB/s
2. **零拷贝**：Consumer 拉取消息时使用 sendfile 系统调用，数据从 PageCache 直接传输到网卡，不经过用户空间，减少 2 次 CPU 拷贝和 2 次上下文切换
3. **页缓存（PageCache）**：依赖操作系统 PageCache 缓存热点数据，写入 PageCache 即返回，避免 JVM GC 影响
4. **批量发送 + 压缩**：Producer 将多条消息合并为 batch 发送，并在 batch 级别做压缩，减少网络往返和传输量
5. **分区并行**：多 Partition 分布在多 Broker，实现水平扩展和并行处理
6. **Pull 模式**：Consumer 主动拉取消息，根据自身能力控制消费速率，避免被推送压垮

---

### Q2：Kafka 如何保证消息不丢失？

**答**：需要从 Producer、Broker、Consumer 三端保证：

**Producer 端**：
- 设置 `acks=all`，等待所有 ISR 副本确认
- 设置 `retries` 为较大值（默认已经是 MAX_VALUE）
- 使用带回调的 `send()` 方法，感知发送失败并处理

**Broker 端**：
- 设置 `replication.factor >= 3`，保证足够的副本冗余
- 设置 `min.insync.replicas >= 2`，确保 ISR 中至少有 2 个副本
- 设置 `unclean.leader.election.enable=false`，禁止非 ISR 副本成为 Leader

**Consumer 端**：
- 设置 `enable.auto.commit=false`，使用手动提交 Offset
- 确保消息处理成功后再提交 Offset
- 做好消费端的幂等处理（因为 Rebalance 可能导致重复消费）

---

### Q3：Kafka 如何保证消息有序性？

**答**：

- **单分区有序**：Kafka 保证单个 Partition 内的消息严格有序
- **全局有序**：将 Topic 设为 1 个 Partition（牺牲并行度和吞吐量）
- **业务有序**：通过设置相同的 Key（如订单ID），让相关消息发往同一分区，保证业务级别有序
- **注意**：如果开启了重试且 `max.in.flight.requests.per.connection > 1`，可能导致消息乱序。开启幂等性后，Kafka 保证即使重试也不会乱序（最多 5 个 in-flight 请求）

---

### Q4：Kafka 的 Rebalance 是什么？有什么问题？如何避免？

**答**：

**Rebalance** 是 Consumer Group 中分区所有权重新分配的过程。

**触发条件**：
- Consumer 加入/离开 Group
- 消费者心跳超时或处理超时
- Topic 分区数变化

**问题**：
- Rebalance 期间所有 Consumer 停止消费（STW）
- Rebalance 耗时与分区数和消费者数成正比，大规模集群可能持续数分钟
- 频繁 Rebalance 严重影响系统稳定性和延迟

**避免方案**：
- 合理设置 `session.timeout.ms`（增大）和 `heartbeat.interval.ms`（设为超时的 1/3）
- 根据业务处理时间设置 `max.poll.interval.ms`，避免处理超时
- 减小 `max.poll.records`，缩短单次处理时间
- 使用 CooperativeSticky 分配策略，实现增量式 Rebalance
- 确保消费者逻辑不会长时间阻塞

---

### Q5：Kafka 的 ISR 机制是什么？LEO 和 HW 有什么作用？

**答**：

**ISR（In-Sync Replicas）** 是与 Leader 保持同步的副本集合。Follower 只要在 `replica.lag.time.max.ms` 时间内向 Leader 发送过 Fetch 请求，就被认为是"同步"的。ISR 动态变化：落后的 Follower 会被移出 ISR（收缩），追上后会被加回 ISR（扩展）。

**LEO（Log End Offset）** 是每个副本日志的末端偏移量，即下一条待写入消息的位置。

**HW（High Watermark）** 是所有 ISR 副本中最小的 LEO。Consumer 只能读取 HW 之前的消息。HW 的作用是保证消费者读到的消息一定在所有 ISR 副本中都存在，即使 Leader 宕机，新 Leader 也拥有这些消息，从而保证数据一致性。

---

### Q6：Kafka 的幂等性和事务有什么区别？

**答**：

| 对比项 | 幂等性 | 事务 |
|--------|--------|------|
| 配置 | `enable.idempotence=true` | `transactional.id=xxx` |
| 范围 | 单分区、单会话 | 跨分区、跨 Topic、跨会话 |
| 机制 | PID + SeqNum 去重 | 两阶段提交 + Transaction Coordinator |
| 语义 | 单分区 Exactly-Once | 全局 Exactly-Once（配合 Consumer 的 `read_committed`） |
| 性能 | 几乎无额外开销 | 有一定性能开销（事务协调和 Marker 写入） |
| 典型场景 | 简单的消息去重 | Consume-Transform-Produce 场景、流处理 |

---

### Q7：Kafka 和 RocketMQ 的主要区别？

**答**：

| 对比项 | Kafka | RocketMQ |
|--------|-------|----------|
| 开发语言 | Scala + Java | Java |
| 消息模型 | Topic + Partition | Topic + Queue |
| 顺序消息 | 分区级有序 | 队列级有序，支持全局有序 |
| 延迟消息 | 不支持（需自行实现） | 原生支持（18个级别） |
| 事务消息 | 支持（Exactly-Once 语义） | 支持（半消息 + 事务回查） |
| 消息回溯 | 按 Offset 或时间戳 | 按时间戳 |
| 死信队列 | 不支持（需自行实现） | 原生支持 |
| 消费模式 | Pull | Push + Pull |
| 吞吐量 | 百万级 TPS | 十万级 TPS |
| 适用场景 | 大数据流处理、日志收集 | 金融级业务消息、电商交易 |

---

### Q8：如何处理 Kafka 消息积压？

**答**：

**排查原因**：
1. 消费者处理速度慢（代码逻辑复杂、外部依赖慢）
2. 消费者数量不足
3. 消费者频繁 Rebalance

**解决方案**：
1. **增加消费者数量**：确保消费者数量 <= 分区数，如有需要先增加分区数
2. **提升单个消费者处理速度**：
   - 优化业务逻辑，减少不必要的 IO 操作
   - 使用多线程消费（注意 Offset 管理）
   - 增大 `max.poll.records`，批量处理消息
3. **临时扩容方案**：
   - 创建一个新的临时 Topic（分区数远大于原 Topic）
   - 消费者从原 Topic 读取消息，不做业务处理，直接转发到临时 Topic
   - 启动大量消费者消费临时 Topic，快速清理积压
4. **跳过策略**：如果消息有时效性，可以跳过过期消息（重置 Offset 到最新位置）
5. **根本解决**：优化消费者处理逻辑、合理评估分区数和消费者数的配比

---

## 附录：核心概念速查表

| 概念 | 全称 / 说明 |
|------|-------------|
| AR | Assigned Replicas，分区的所有副本 |
| ISR | In-Sync Replicas，与 Leader 同步的副本集合 |
| OSR | Out-of-Sync Replicas，与 Leader 不同步的副本集合 |
| LEO | Log End Offset，日志末端偏移量 |
| HW | High Watermark，高水位 |
| LSO | Log Stable Offset，事务模式下已提交事务的最大 Offset |
| PID | Producer ID，幂等性 Producer 的标识 |
| Epoch | 用于隔离僵尸 Producer/Controller 的代次号 |
| KRaft | Kafka Raft，Kafka 去 ZooKeeper 的元数据管理方案 |
| Rebalance | 消费者组分区重新分配 |
| LogSegment | 日志分段，Partition 中的物理存储单元 |
| PageCache | 操作系统页缓存，Kafka 借助其提升读写性能 |
