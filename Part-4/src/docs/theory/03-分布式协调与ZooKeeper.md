# 分布式协调与 ZooKeeper

> Java 后端面试复习指南 — 分布式协调与 ZooKeeper 篇，全面覆盖 ZooKeeper 数据模型、Watcher 机制、ZAB 协议、集群架构、分布式锁、Leader 选举、Session 机制以及与 etcd/Consul 的对比，配合图解、对比表格与高频面试题。

---

## 一、ZooKeeper 概述

### 1.1 什么是 ZooKeeper

ZooKeeper 是 Apache 基金会提供的一个**开源的分布式协调服务**（Distributed Coordination Service）。它本身并不直接提供分布式锁、配置管理等功能，而是提供了一组**简单的原语**（primitive），让开发者基于这些原语构建更高级的分布式协调方案。

```
分布式系统中的协调需求：
┌──────────────────────────────────────────────┐
│            分布式应用集群                      │
│                                              │
│   ┌────────┐  ┌────────┐  ┌────────┐        │
│   │ Node-1 │  │ Node-2 │  │ Node-3 │        │
│   └───┬────┘  └───┬────┘  └───┬────┘        │
│       │           │           │              │
│       └───────────┼───────────┘              │
│                   ▼                          │
│          谁是 Leader？                        │
│          配置是否变更了？                      │
│          锁由谁持有？                         │
│          服务实例有哪些？                      │
│                   │                          │
│                   ▼                          │
│         ┌─────────────────┐                  │
│         │   ZooKeeper     │                  │
│         │  协调服务集群    │                  │
│         └─────────────────┘                  │
└──────────────────────────────────────────────┘
```

ZooKeeper 最初由雅虎研究院开发，后来成为 Hadoop 生态系统的重要组件，广泛应用于 Kafka、HBase、Dubbo、Solr 等分布式系统中。

### 1.2 设计目标

| 设计目标 | 说明 |
|----------|------|
| **简单** | 提供类似文件系统的树形数据模型，API 简洁，降低使用门槛 |
| **高可用** | 集群模式部署，只要超过半数节点存活，服务就可用 |
| **严格有序** | 每个更新操作都有全局唯一的递增事务 ID（zxid），保证操作的全局有序性 |
| **高性能读** | 数据存储在内存中，读性能极高；适合读多写少的场景（官方基准：读写比 10:1 时性能最佳） |

### 1.3 典型应用场景

| 应用场景 | 实现思路 |
|----------|----------|
| **配置管理** | 将配置信息写入 ZNode，客户端监听节点变更，实现配置动态推送 |
| **服务注册与发现** | 服务启动时创建临时节点，消费者监听父节点的子节点变化，感知服务上下线 |
| **分布式锁** | 基于临时节点或临时顺序节点实现互斥访问 |
| **Leader 选举** | 基于临时顺序节点，序号最小的节点当选 Leader |
| **分布式队列** | 基于顺序节点实现 FIFO 队列 |
| **集群管理** | 监控节点存活状态，实现故障检测与自动摘除 |

---

## 二、ZooKeeper 数据模型

### 2.1 ZNode（节点）

ZooKeeper 的数据模型是一个**树形层次结构的命名空间**，类似 Unix 文件系统。树中的每个节点称为 **ZNode**（ZooKeeper Node）。

```
ZooKeeper 数据树：
/
├── /app1
│   ├── /app1/config        (存储配置数据)
│   ├── /app1/leader        (Leader 选举)
│   └── /app1/members
│       ├── /app1/members/node_0000000001  (临时顺序节点)
│       ├── /app1/members/node_0000000002
│       └── /app1/members/node_0000000003
├── /app2
│   └── /app2/locks
│       └── /app2/locks/lock_0000000001    (分布式锁)
└── /zookeeper               (ZK 系统保留节点)
    └── /zookeeper/quota
```

**ZNode 的核心特点：**

- 每个 ZNode 既可以存储数据，也可以拥有子节点（与文件系统不同，目录也能存数据）
- ZNode 存储的数据大小默认上限为 **1MB**（可通过 `jute.maxbuffer` 配置修改，但不推荐）
- 每个 ZNode 通过**完整路径**唯一标识，路径必须以 `/` 开头
- ZNode 路径中不允许使用相对路径（`.` 或 `..`）

### 2.2 四种基本 ZNode 类型

| 节点类型 | 标志 | 说明 |
|----------|------|------|
| **持久节点（Persistent）** | `CREATE` | 客户端断开后节点依然存在，需要主动删除 |
| **临时节点（Ephemeral）** | `CREATE -e` | 客户端 Session 断开后自动删除；**不能拥有子节点** |
| **持久顺序节点（Persistent Sequential）** | `CREATE -s` | 持久节点 + 自动追加递增序号后缀（10 位数字） |
| **临时顺序节点（Ephemeral Sequential）** | `CREATE -e -s` | 临时节点 + 自动追加递增序号后缀 |

```
顺序节点示例：
客户端创建 /locks/lock_  (sequential)
→ /locks/lock_0000000001
→ /locks/lock_0000000002
→ /locks/lock_0000000003
序号由 ZooKeeper 保证单调递增，即使前面的节点被删除，序号也不会复用。
```

### 2.3 扩展节点类型（3.5+/3.6+）

| 节点类型 | 版本 | 说明 |
|----------|------|------|
| **容器节点（Container）** | 3.5.3+ | 当容器节点的所有子节点被删除后，容器节点会在未来某个时间点被自动清除。适用于 Leader 选举、分布式锁等场景 |
| **TTL 节点（TTL Persistent/Sequential）** | 3.6.0+ | 持久节点或持久顺序节点设置 TTL，在指定时间内无修改且无子节点时自动删除。需在配置中开启 `extendedTypesEnabled=true` |

### 2.4 Stat 元数据

每个 ZNode 都关联一个 **Stat** 结构，记录该节点的元数据信息：

| 字段 | 含义 |
|------|------|
| `czxid` | 创建该节点的事务 ID（zxid） |
| `mzxid` | 最后一次修改该节点数据的事务 ID |
| `pzxid` | 最后一次修改子节点列表的事务 ID（仅子节点增删触发，子节点数据变更不触发） |
| `ctime` | 节点创建时间（毫秒时间戳） |
| `mtime` | 节点最后修改时间 |
| `version` | 数据版本号，每次 `setData` 操作 +1，可用于**乐观锁**（CAS 更新） |
| `cversion` | 子节点版本号，子节点列表变更时 +1 |
| `aversion` | ACL 版本号，ACL 变更时 +1 |
| `ephemeralOwner` | 如果是临时节点，存储创建该节点的 Session ID；持久节点该值为 0 |
| `dataLength` | 节点数据的字节长度 |
| `numChildren` | 子节点数量 |

**version 的乐观锁用法：**

```java
// 读取当前数据和版本号
Stat stat = new Stat();
byte[] data = zk.getData("/config", false, stat);

// 基于版本号做 CAS 更新，version 不匹配会抛 BadVersionException
zk.setData("/config", newData, stat.getVersion());
```

---

## 三、Watcher 监听机制

### 3.1 原理

Watcher 是 ZooKeeper 提供的**发布/订阅机制**，客户端可以在读取数据时注册 Watcher，当被监听的 ZNode 发生变化时，ZooKeeper 服务端会向客户端发送通知。

```
Watcher 工作流程：
┌───────────┐                      ┌───────────────┐
│  Client   │                      │  ZooKeeper    │
│           │   1. getData(path,   │  Server       │
│           │      watcher=true)   │               │
│           │ ──────────────────►  │               │
│           │                      │  注册 Watcher  │
│           │   2. 返回数据         │  到 WatchTable │
│           │ ◄──────────────────  │               │
│           │                      │               │
│           │                      │  3. 节点数据   │
│           │                      │     发生变更   │
│           │   4. 触发 Watcher    │               │
│           │      通知事件         │               │
│           │ ◄──────────────────  │               │
│           │                      │  5. 移除该     │
│  5. 回调  │                      │     Watcher   │
│  process()│                      │               │
└───────────┘                      └───────────────┘
```

### 3.2 Watcher 特性

| 特性 | 说明 | 面试要点 |
|------|------|----------|
| **一次性触发** | Watcher 被触发后立即失效，需要重新注册才能继续监听 | 这是原生 API 的最大痛点，容易丢失事件 |
| **轻量级** | 通知只包含事件类型和节点路径，**不包含变更后的数据** | 客户端收到通知后需要再次调用 `getData` 获取最新数据 |
| **顺序性** | 客户端收到的事件通知顺序与事件在 ZK 服务端发生的顺序一致 | 保证了事件的因果有序性 |
| **客户端串行** | 同一个客户端的 Watcher 回调是**串行执行**的 | 回调中不要做耗时操作，否则会阻塞后续事件处理 |

### 3.3 事件类型

| 事件类型 | 触发条件 | 注册方式 |
|----------|----------|----------|
| `NodeCreated` | 节点被创建 | `exists(path, watch)` |
| `NodeDeleted` | 节点被删除 | `exists(path, watch)` / `getData(path, watch)` |
| `NodeDataChanged` | 节点数据发生变更 | `exists(path, watch)` / `getData(path, watch)` |
| `NodeChildrenChanged` | 子节点列表发生变化（增/删子节点） | `getChildren(path, watch)` |
| `None` | 客户端与服务端连接状态变化 | 默认的 Session 级别 Watcher |

**注意区分：**
- `getData` 注册的 Watcher 只关注节点本身的数据变更和删除
- `getChildren` 注册的 Watcher 只关注子节点列表变化，**不关注子节点的数据变化**
- `exists` 注册的 Watcher 可以感知节点的创建、删除和数据变更

### 3.4 Curator 的 Cache 机制

Apache Curator 是 ZooKeeper 的高级客户端框架，它通过 Cache 机制解决了原生 Watcher **一次性触发**的问题，提供了持续监听的能力。

| Cache 类型 | 说明 | 适用场景 |
|------------|------|----------|
| **NodeCache** | 监听单个节点的数据变化，自动重新注册 Watcher | 监听配置节点 |
| **PathChildrenCache** | 监听指定路径下**一级子节点**的增删和数据变化 | 服务发现、集群成员管理 |
| **TreeCache** | 监听指定路径下**整棵子树**所有节点的变化（NodeCache + PathChildrenCache 的合体） | 需要监听多层子节点的复杂场景 |
| **CuratorCache**（5.x+） | 统一替代以上三种 Cache，API 更简洁 | 新项目推荐使用 |

```java
// Curator NodeCache 使用示例
NodeCache nodeCache = new NodeCache(client, "/config");
nodeCache.getListenable().addListener(() -> {
    ChildData data = nodeCache.getCurrentData();
    if (data != null) {
        System.out.println("配置变更: " + new String(data.getData()));
    } else {
        System.out.println("节点被删除");
    }
});
nodeCache.start(true); // true 表示启动时立即拉取数据

// Curator PathChildrenCache 使用示例
PathChildrenCache pathCache = new PathChildrenCache(client, "/services/user-service", true);
pathCache.getListenable().addListener((client, event) -> {
    switch (event.getType()) {
        case CHILD_ADDED:
            System.out.println("服务实例上线: " + event.getData().getPath());
            break;
        case CHILD_REMOVED:
            System.out.println("服务实例下线: " + event.getData().getPath());
            break;
        case CHILD_UPDATED:
            System.out.println("服务实例信息更新: " + event.getData().getPath());
            break;
    }
});
pathCache.start(PathChildrenCache.StartMode.BUILD_INITIAL_CACHE);
```

---

## 四、ZAB 协议

### 4.1 什么是 ZAB

**ZAB（ZooKeeper Atomic Broadcast）** 是 ZooKeeper 专门设计的崩溃可恢复的原子广播协议，用于保证集群中各节点数据的一致性。ZAB 协议不是通用的 Paxos 实现，而是针对 ZooKeeper 的主备模式特别优化的协议。

ZAB 协议包含两个核心阶段：

| 阶段 | 说明 |
|------|------|
| **崩溃恢复（Recovery）** | 当 Leader 崩溃或集群启动时，进行 Leader 选举并同步数据 |
| **消息广播（Broadcast）** | Leader 正常工作时，将写请求以事务 Proposal 的形式广播给所有 Follower |

### 4.2 消息广播流程

```
写请求处理（类似 2PC 的简化版本）：
┌────────┐     ┌────────┐     ┌────────┐     ┌────────┐
│ Client │     │ Leader │     │Follower│     │Follower│
└───┬────┘     └───┬────┘     └───┬────┘     └───┬────┘
    │   写请求      │              │              │
    │──────────────►│              │              │
    │              │  Proposal     │              │
    │              │─────────────►│              │
    │              │──────────────────────────►  │
    │              │              │              │
    │              │     ACK      │              │
    │              │◄─────────────│              │
    │              │◄─────────────────────────── │
    │              │              │              │
    │              │  过半ACK，   │              │
    │              │  发送COMMIT  │              │
    │              │─────────────►│              │
    │              │──────────────────────────►  │
    │   响应成功    │              │              │
    │◄─────────────│              │              │
```

**关键点：**
- Leader 为每个 Proposal 分配一个全局单调递增的 **zxid**（64 位：高 32 位是 epoch，低 32 位是计数器）
- Leader 将 Proposal 发送给所有 Follower，Follower 写入本地事务日志后返回 ACK
- Leader 收到**过半 ACK**（包括自身）后，发送 COMMIT 给所有 Follower
- 与标准 2PC 不同，ZAB 不需要所有节点都 ACK，只需**过半**即可

### 4.3 崩溃恢复与 Leader 选举

当集群启动或 Leader 崩溃时，ZAB 进入崩溃恢复阶段：

**选举算法（FastLeaderElection）：**

1. 每个节点提出自己为 Leader 候选（投票格式：`(myid, zxid)`）
2. 收到其他节点的投票后进行 PK：
   - **先比较 zxid**：zxid 大的优先（数据更新的节点优先）
   - **zxid 相同则比较 myid**：myid 大的优先
3. 若发现更优的候选者，更新自己的投票并广播
4. 当某个节点获得**过半投票**时，当选为 Leader

```
Leader 选举过程示例（3 节点集群）：
Node-1 (myid=1, zxid=100)  →  投票 (1, 100)
Node-2 (myid=2, zxid=101)  →  投票 (2, 101)
Node-3 (myid=3, zxid=101)  →  投票 (3, 101)

第一轮 PK：
  Node-1 收到 (2,101)，zxid 101>100，更新投票为 (2,101)
  Node-1 收到 (3,101)，zxid 相同，myid 3>2，更新投票为 (3,101)
  Node-2 收到 (3,101)，zxid 相同，myid 3>2，更新投票为 (3,101)

结果：Node-3 获得 3/3 票，当选 Leader
```

**选举后的数据同步：**
- 新 Leader 会将自身最新的事务日志同步给所有 Follower
- 保证已经在 Leader 上 COMMIT 的事务一定会被同步（已提交的事务不会丢失）
- 保证只在 Leader 上提出但未过半 ACK 的事务会被丢弃（未提交的事务不会残留）

---

## 五、ZooKeeper 集群架构

### 5.1 角色划分

| 角色 | 处理读请求 | 处理写请求 | 参与投票 | 说明 |
|------|:----------:|:----------:|:--------:|------|
| **Leader** | 是 | 是（直接处理） | 是 | 集群中唯一，负责处理所有写请求并广播 |
| **Follower** | 是 | 转发给 Leader | 是 | 参与 Leader 选举和事务提案投票 |
| **Observer** | 是 | 转发给 Leader | **否** | 不参与投票，仅用于扩展读性能，不影响写性能 |

```
ZooKeeper 集群架构：
                    ┌─────────────┐
           ┌───────│   Leader    │───────┐
           │       │ 处理写请求   │       │
           │       └──────┬──────┘       │
           │              │              │
     ┌─────▼─────┐  ┌────▼─────┐  ┌────▼──────┐
     │ Follower  │  │ Follower │  │ Observer  │
     │ 读+投票   │  │ 读+投票  │  │ 只读      │
     └───────────┘  └──────────┘  └───────────┘
           ▲              ▲              ▲
           │              │              │
     ┌─────┴─────┐  ┌────┴─────┐  ┌────┴──────┐
     │  Client   │  │  Client  │  │  Client   │
     └───────────┘  └──────────┘  └───────────┘
```

### 5.2 集群部署要求

| 要求 | 说明 |
|------|------|
| **推荐奇数节点** | 3 / 5 / 7 个节点，奇数可以用最少的节点满足过半机制 |
| **过半机制** | 集群可用要求：存活节点 > N/2。3 节点容忍 1 个故障，5 节点容忍 2 个故障 |
| **为什么不用偶数** | 4 节点和 3 节点一样只能容忍 1 个故障（4/2+1=3，需 3 个存活），但多了一个节点的成本，写性能还更差 |

**过半机制的数学原理：**

| 集群节点数 | 过半要求 | 最大容忍故障数 |
|:----------:|:--------:|:--------------:|
| 3 | 2 | 1 |
| 5 | 3 | 2 |
| 7 | 4 | 3 |
| 4（不推荐） | 3 | 1（与 3 节点相同） |
| 6（不推荐） | 4 | 2（与 5 节点相同） |

### 5.3 读写流程详解

**读请求处理：**

```
读请求流程（非 sync 读）：
Client → 连接的任意 ZK 节点 → 直接从本地内存读取数据 → 返回

注意：非 sync 读可能读到旧数据（Follower 数据可能落后于 Leader）
     如需强一致性读，使用 sync() + getData() 组合
```

**写请求处理：**

```
写请求流程：
1. Client 将写请求发送给任意 ZK 节点
2. 如果该节点不是 Leader，则转发给 Leader
3. Leader 生成 Proposal（包含 zxid）
4. Leader 将 Proposal 发送给所有 Follower（顺序写入各自的事务日志队列）
5. Follower 将 Proposal 写入本地事务日志，返回 ACK
6. Leader 收到过半 ACK 后，提交事务（先本地提交）
7. Leader 发送 COMMIT 给所有 Follower
8. Follower 收到 COMMIT 后应用事务
9. 返回客户端操作成功
```

---

## 六、ZooKeeper 典型应用

### 6.1 分布式锁

#### 6.1.1 排他锁（Exclusive Lock）

最简单的实现方式：**多个客户端同时尝试创建同一个临时节点**，创建成功的获得锁。

```
排他锁实现（简单版）：
1. 所有客户端尝试创建 /locks/my_lock（临时节点）
2. 创建成功 → 获得锁
3. 创建失败 → 在 /locks/my_lock 上注册 Watcher，等待通知
4. 持锁客户端完成业务后删除节点（或 Session 断开自动删除）
5. Watcher 触发 → 所有等待的客户端再次尝试创建
```

**问题：** 当锁释放时，所有等待的客户端同时被唤醒去竞争，产生**羊群效应（Herd Effect）**，大量创建请求打到 ZK 集群。

#### 6.1.2 公平锁（解决羊群效应）

使用**临时顺序节点**实现公平锁，每个客户端只监听前一个节点，避免羊群效应。

```
公平锁实现流程：
1. 客户端在 /locks/ 下创建临时顺序节点：/locks/lock_0000000001
2. 获取 /locks/ 下所有子节点，排序
3. 如果自己是序号最小的节点 → 获得锁
4. 否则，监听前一个节点（比自己序号小且最近的节点）的删除事件
5. 前一个节点被删除时，Watcher 触发 → 重新检查自己是否是最小节点
6. 释放锁：删除自己创建的节点

示例：
/locks/lock_0000000001  ← 持有锁（最小序号）
/locks/lock_0000000002  ← 监听 lock_0000000001
/locks/lock_0000000003  ← 监听 lock_0000000002
/locks/lock_0000000004  ← 监听 lock_0000000003

lock_0000000001 释放后：
  → 只有 lock_0000000002 被唤醒，获得锁
  → 避免了羊群效应
```

#### 6.1.3 共享锁（读写锁）

```
共享锁（读写锁）实现：
读锁：创建临时顺序节点 /locks/read_0000000001
写锁：创建临时顺序节点 /locks/write_0000000001

加读锁：
  1. 创建 read_ 前缀的临时顺序节点
  2. 获取所有子节点，检查是否有比自己序号小的 write_ 节点
  3. 没有 → 获得读锁
  4. 有 → 监听最近的一个 write_ 节点的删除事件

加写锁：
  1. 创建 write_ 前缀的临时顺序节点
  2. 获取所有子节点，检查自己是否是最小序号
  3. 是 → 获得写锁
  4. 否 → 监听前一个节点（不论读写）的删除事件
```

#### 6.1.4 Curator InterProcessMutex

Curator 框架封装了上述逻辑，提供了开箱即用的分布式锁实现：

```java
// Curator 可重入互斥锁
InterProcessMutex lock = new InterProcessMutex(client, "/locks/order");

try {
    // 尝试获取锁，最多等待 10 秒
    if (lock.acquire(10, TimeUnit.SECONDS)) {
        try {
            // 执行业务逻辑
            doBusinessLogic();
        } finally {
            lock.release();  // 必须在 finally 中释放
        }
    }
} catch (Exception e) {
    e.printStackTrace();
}
```

**InterProcessMutex 实现原理：**
- 内部使用**临时顺序节点**实现公平锁
- 支持**可重入**：同一线程可多次 acquire，通过本地 `ConcurrentMap<Thread, LockData>` 记录重入次数
- 释放时检查重入次数，减到 0 时才真正删除 ZNode

### 6.2 Leader 选举

#### 6.2.1 基本原理

```
Leader 选举实现（临时顺序节点）：
1. 所有参与选举的节点在 /election/ 下创建临时顺序节点
2. 序号最小的节点当选为 Leader
3. 非 Leader 节点监听前一个节点的删除事件
4. 当 Leader 节点宕机（Session 过期）→ 临时节点自动删除
5. 下一个序号的节点被唤醒，检查自己是否为最小 → 当选新 Leader

/election/node_0000000001  ← 当前 Leader
/election/node_0000000002  ← 监听 node_0000000001
/election/node_0000000003  ← 监听 node_0000000002
```

#### 6.2.2 Curator Leader 选举实现

| API | 说明 |
|-----|------|
| **LeaderLatch** | 所有参与者中随机选举一个 Leader，Leader 挂掉后自动重新选举。不会通知 Leader 身份变化 |
| **LeaderSelector** | 被选为 Leader 后执行 `takeLeadership()` 回调，方法返回后自动放弃 Leadership，适合轮流做 Leader 的场景 |

```java
// LeaderLatch 示例
LeaderLatch latch = new LeaderLatch(client, "/election", "participant-1");
latch.addListener(new LeaderLatchListener() {
    @Override
    public void isLeader() {
        System.out.println("我成为了 Leader");
    }
    @Override
    public void notLeader() {
        System.out.println("我失去了 Leader 身份");
    }
});
latch.start();

// LeaderSelector 示例
LeaderSelector selector = new LeaderSelector(client, "/election", new LeaderSelectorListenerAdapter() {
    @Override
    public void takeLeadership(CuratorFramework client) throws Exception {
        System.out.println("我是 Leader，开始执行任务...");
        Thread.sleep(10000);  // 模拟 Leader 工作
        // 方法返回后自动放弃 Leadership
    }
});
selector.autoRequeue();  // 放弃 Leadership 后自动重新排队参与选举
selector.start();
```

### 6.3 服务注册与发现

```
服务注册与发现流程：
┌─────────────┐        ┌─────────────────┐
│  Provider   │        │   ZooKeeper     │
│  服务提供者  │        │                 │
│             │ 注册    │  /services      │
│  启动时     │───────►│    /user-svc    │
│  创建临时   │        │      /inst_001  │ ← 临时节点
│  节点       │        │      /inst_002  │ ← 临时节点
│             │        │    /order-svc   │
│  宕机时     │        │      /inst_001  │
│  自动删除   │        │                 │
└─────────────┘        └───────┬─────────┘
                               │ 监听子节点变化
                       ┌───────▼─────────┐
                       │   Consumer      │
                       │   服务消费者     │
                       │                 │
                       │  获取实例列表    │
                       │  感知上下线      │
                       └─────────────────┘
```

**实现要点：**
1. 服务启动时在 `/services/{service-name}/` 下创建**临时节点**，节点数据存储服务地址、端口等信息
2. 服务消费者启动时调用 `getChildren` 获取所有实例列表，并注册 Watcher
3. 服务提供者宕机 → Session 过期 → 临时节点自动删除 → 触发 Watcher → 消费者感知到服务下线
4. 新实例启动 → 创建新的临时节点 → 触发 Watcher → 消费者感知到服务上线

**Dubbo 中的应用：**
Dubbo 2.x 默认使用 ZooKeeper 作为注册中心，节点路径结构为：
`/dubbo/{serviceName}/providers/{url}` 和 `/dubbo/{serviceName}/consumers/{url}`

### 6.4 分布式配置中心

```
分布式配置中心流程：
1. 将配置写入 ZooKeeper 节点，如 /config/database/url
2. 所有应用节点读取配置并注册 Watcher
3. 运维修改配置 → setData 更新节点数据
4. Watcher 触发 → 所有应用节点感知变更 → 重新读取配置 → 重新注册 Watcher

优点：配置变更实时推送，无需重启应用
缺点：ZooKeeper 不适合存储大量配置数据（1MB 限制），且 Watcher 一次性触发需要反复注册
```

---

## 七、ZooKeeper Session 机制

### 7.1 Session 生命周期

```
Session 状态机：
                  连接成功
CONNECTING ───────────────► CONNECTED
    ▲                           │
    │ 连接断开                   │ 连接断开
    │ (网络抖动)                 │
    └───────────────────────────┘
          自动重连中
                │
                │ 超时未重连成功
                ▼
            EXPIRED (终态)
              │
              │ 临时节点全部删除
              │ Watcher 全部清除
              ▼
         需重新创建 ZooKeeper 客户端
```

### 7.2 核心机制

| 机制 | 说明 |
|------|------|
| **Session 创建** | 客户端连接 ZK 时创建 Session，分配全局唯一的 SessionId |
| **Session 超时** | 由 `sessionTimeout` 参数指定（协商值，受服务端 minSessionTimeout/maxSessionTimeout 约束） |
| **心跳保活** | 客户端在 `sessionTimeout / 3` 时间内发送 PING 请求，如果在 `2/3 * sessionTimeout` 时间内没有收到服务端响应，则尝试重连其他节点 |
| **Session 过期** | 服务端在 `sessionTimeout` 时间内没有收到客户端的任何请求（包括心跳），标记 Session 过期 |
| **临时节点清理** | Session 过期后，该 Session 创建的**所有临时节点**被自动删除 |
| **Session 迁移** | 客户端与某个节点断开后，可以携带 SessionId 重新连接到集群中的其他节点，Session 状态会被恢复（前提是 Session 尚未过期） |

### 7.3 Session 超时参数协商

```java
// 客户端指定期望的 sessionTimeout
ZooKeeper zk = new ZooKeeper("host:2181", 30000, watcher);
// 30000 ms = 30 秒

// 服务端配置约束范围：
// minSessionTimeout = 2 * tickTime（默认 4000ms）
// maxSessionTimeout = 20 * tickTime（默认 40000ms）
// 最终 sessionTimeout = Math.max(min, Math.min(max, clientRequest))
```

---

## 八、ZooKeeper ACL 权限控制

ZooKeeper 通过 ACL（Access Control List）机制控制节点的访问权限。

### 8.1 权限类型（Perms）

| 权限 | 缩写 | 说明 |
|------|:----:|------|
| CREATE | c | 创建子节点 |
| DELETE | d | 删除子节点 |
| READ | r | 读取节点数据和子节点列表 |
| WRITE | w | 修改节点数据 |
| ADMIN | a | 设置节点的 ACL |

### 8.2 认证方案（Scheme）

| Scheme | 说明 |
|--------|------|
| `world` | 所有人，只有一个 id：`anyone` |
| `auth` | 已认证的用户 |
| `digest` | 用户名:密码 认证 |
| `ip` | 基于 IP 地址的认证 |
| `super` | 超级管理员，拥有所有权限 |

---

## 九、ZooKeeper 的问题与局限

### 9.1 性能瓶颈

| 问题 | 说明 |
|------|------|
| **写性能瓶颈** | 所有写请求都必须经过 Leader 处理并广播给过半 Follower，Leader 是写入的单点瓶颈 |
| **不适合大数据存储** | ZNode 数据上限 1MB，整个数据树存储在内存中，不适合存储大量数据 |
| **不适合高频写入** | 每次写入都需要过半 ACK，网络延迟直接影响写入延迟 |

### 9.2 可用性问题

| 问题 | 说明 |
|------|------|
| **Leader 切换期间不可用** | Leader 宕机到新 Leader 选举完成期间（通常数秒到数十秒），整个集群**无法处理写请求** |
| **过半节点故障则不可用** | 3 节点集群挂 2 个就完全不可用 |

### 9.3 使用复杂性

| 问题 | 说明 |
|------|------|
| **Watcher 一次性触发** | 原生 API 需要反复注册 Watcher，稍有不慎就会丢失事件 |
| **客户端复杂性** | 需要处理连接断开、Session 过期、重连等各种异常场景 |
| **运维复杂** | 集群扩缩容需要修改所有节点配置并重启（3.5+ 支持动态重配置） |
| **脑裂风险** | 网络分区时可能出现两个 Leader（过半机制可以防止脑裂导致数据不一致，但分区内不足过半的子集群会不可用） |

### 9.4 不适合的场景

- 不要用 ZooKeeper 做消息队列（性能差，有专门的 MQ）
- 不要存储大量数据（用数据库或分布式存储）
- 不要在高频写入场景使用（考虑 Redis 等方案）
- 不要将 ZooKeeper 暴露在公网（安全风险）

---

## 十、ZooKeeper vs etcd vs Consul

| 维度 | ZooKeeper | etcd | Consul |
|------|-----------|------|--------|
| **开发语言** | Java | Go | Go |
| **一致性协议** | ZAB（类 Paxos） | Raft | Raft |
| **数据模型** | 树形 ZNode | 扁平 KV（v3 支持前缀范围查询） | KV + 服务目录 |
| **Watch 机制** | 一次性触发（需重新注册） | 持续 Watch（基于 gRPC stream） | 长轮询 / Watch（blocking query） |
| **存储限制** | 单节点数据 ≤1MB，全量内存 | 默认 2GB（可配置至 8GB） | 无硬限制 |
| **通信协议** | 自定义 TCP 协议 | gRPC + HTTP/JSON | HTTP/gRPC |
| **多数据中心** | 不支持 | 不支持（需要额外方案） | **原生支持** |
| **服务发现** | 需自行实现 | 需自行实现 | **原生支持**（含健康检查） |
| **健康检查** | 仅 Session 心跳 | 仅 Lease 续约 | **多种检查方式**（HTTP/TCP/Script/gRPC） |
| **ACL/安全** | ACL（digest/ip） | RBAC + TLS | ACL + TLS + Intention |
| **运维复杂度** | 较高（Java 生态，JVM 调优） | 较低（单二进制） | 较低（单二进制 + UI） |
| **性能** | 读优秀，写一般 | 读写均优秀 | 一般（HTTP 开销） |
| **适用场景** | Hadoop/Kafka 生态、Dubbo 注册中心 | Kubernetes 首选、云原生服务发现 | 多数据中心服务网格、微服务注册发现 |
| **社区活跃度** | 成熟稳定但发展缓慢 | 非常活跃（CNCF 毕业项目） | 活跃（HashiCorp） |

**选型建议：**

```
选型决策树：
├── 已有 Hadoop/Kafka/Dubbo 生态 → ZooKeeper
├── Kubernetes 环境 → etcd（K8s 内置）
├── 需要多数据中心 → Consul
├── 需要原生服务发现 + 健康检查 → Consul
├── 云原生 / 新项目 → etcd 或 Consul
└── 需要分布式协调原语（锁/选举） → ZooKeeper（Curator 生态成熟）
```

---

## 十一、面试高频问题

### Q1：ZooKeeper 是什么？有哪些典型应用场景？

**答：** ZooKeeper 是 Apache 提供的开源分布式协调服务，基于 ZAB 协议保证数据一致性。它提供树形数据模型、Watcher 通知机制、临时节点等核心原语。典型应用场景包括：分布式配置管理、服务注册与发现、分布式锁、Leader 选举、集群管理等。在 Java 生态中广泛应用于 Kafka（元数据管理）、Dubbo（注册中心）、HBase（Master 选举）等系统。

### Q2：ZooKeeper 的 Watcher 机制有什么特点？有什么问题？

**答：** ZooKeeper Watcher 的核心特性：（1）**一次性触发**——Watcher 被触发后立即失效，需重新注册；（2）**轻量级**——通知只包含事件类型和路径，不传数据内容；（3）**顺序性**——事件按发生顺序通知。最大的问题是一次性触发容易导致事件丢失，在重新注册的间隙发生的变更无法被感知。解决方案是使用 Curator 的 NodeCache / PathChildrenCache / TreeCache（或 5.x 的 CuratorCache），它们内部自动重新注册 Watcher，实现持续监听。

### Q3：ZooKeeper 如何实现分布式锁？如何避免羊群效应？

**答：** 简单方案是多个客户端抢占创建同一个临时节点，创建成功即获锁。但释放锁时所有等待者被同时唤醒竞争，产生羊群效应。优化方案使用**临时顺序节点**：每个客户端创建自己的顺序节点，序号最小者获锁，其余客户端只监听前一个节点的删除事件。这样锁释放时只唤醒一个等待者，避免了羊群效应。生产中推荐使用 Curator 的 `InterProcessMutex`，它基于临时顺序节点实现，支持可重入。

### Q4：ZooKeeper 的 ZAB 协议和 Raft 协议有什么区别？

**答：** ZAB 和 Raft 都属于**共识协议**，核心思想类似（Leader 选举 + 日志复制 + 过半提交），但有以下区别：

| 维度 | ZAB | Raft |
|------|-----|------|
| 设计目标 | 为 ZooKeeper 量身定制，强调全序广播 | 通用共识算法，强调可理解性 |
| Leader 选举 | 优先选 zxid 最大的节点（数据最新） | 优先选 term 最大 + 日志最长的节点 |
| 日志编号 | zxid = epoch(32bit) + counter(32bit) | term + log index |
| 同步方式 | 新 Leader 会先与 Follower 做数据同步，再开始接受新请求 | Follower 通过 AppendEntries RPC 追赶 |
| 成员变更 | 3.5+ 支持动态重配置 | 原生支持单步成员变更（联合共识） |

### Q5：ZooKeeper 集群为什么推荐奇数节点？

**答：** 因为 ZooKeeper 使用过半机制（Quorum），集群可用要求存活节点 > N/2。对于容错能力相同的情况，奇数节点比偶数节点更节省资源。例如：3 节点容忍 1 个故障（需 2 个存活），4 节点同样只能容忍 1 个故障（需 3 个存活），但多了一个节点的硬件成本，而且写请求的广播开销更大。因此 3 和 4 的容错能力相同，5 和 6 的容错能力相同，推荐选择奇数以获得最佳性价比。

### Q6：ZooKeeper 的临时节点有什么特点？有哪些应用？

**答：** 临时节点的生命周期与客户端 Session 绑定，Session 过期后临时节点自动删除。临时节点**不能拥有子节点**。它的自动删除特性使其成为多种分布式场景的核心原语：（1）**分布式锁**——客户端宕机后锁自动释放，防止死锁；（2）**服务注册**——服务宕机后注册信息自动清除；（3）**Leader 选举**——Leader 宕机后节点自动删除，触发重新选举；（4）**集群成员管理**——节点下线自动感知。

### Q7：ZooKeeper 和 Redis 实现分布式锁各有什么优缺点？

**答：**

| 维度 | ZooKeeper 分布式锁 | Redis 分布式锁 |
|------|-------------------|----------------|
| **实现基础** | 临时顺序节点 + Watcher | SETNX + 过期时间 / Redisson |
| **一致性** | CP 模型，强一致性 | AP 倾向，异步复制可能丢锁 |
| **锁释放** | 客户端宕机 → Session 过期 → 自动释放 | 依赖过期时间，需处理续期（看门狗） |
| **公平性** | 天然支持公平锁（顺序节点） | 默认非公平，需额外实现 |
| **性能** | 较低（涉及 ZAB 广播） | 较高（内存操作） |
| **可靠性** | 更高（过半写入保证持久化） | RedLock 方案存在争议 |
| **适用场景** | 对一致性要求高，性能要求不极端 | 高并发场景，可接受极端情况下的不一致 |

### Q8：ZooKeeper 存在哪些局限性？现在有什么替代方案？

**答：** ZooKeeper 的主要局限：（1）**写性能瓶颈**——所有写请求都经 Leader，无法水平扩展写入能力；（2）**存储限制**——单节点 1MB，全量内存存储；（3）**Leader 切换不可用**——选举期间无法写入；（4）**Watcher 一次性触发**——使用复杂；（5）**运维复杂**——Java 生态，JVM 调优。替代方案：在 Kubernetes 生态中 etcd 是首选（K8s 内置）；需要多数据中心服务发现时选择 Consul；Kafka 3.x+ 已通过 KRaft 协议移除了对 ZooKeeper 的依赖。

---

## 十二、总结脑图

```
ZooKeeper
├── 定位：分布式协调服务
├── 数据模型
│   ├── 树形 ZNode（类似文件系统）
│   ├── 节点类型：持久/临时/顺序/容器/TTL
│   └── Stat 元数据（version/zxid/ephemeralOwner）
├── 核心机制
│   ├── Watcher：一次性触发、轻量、有序
│   ├── ZAB 协议：消息广播 + 崩溃恢复
│   ├── Session：心跳保活、超时自动清理临时节点
│   └── ACL：权限控制（world/digest/ip/auth）
├── 集群架构
│   ├── Leader / Follower / Observer
│   ├── 过半机制（N/2 + 1）
│   └── 推荐奇数节点部署
├── 典型应用
│   ├── 分布式锁（临时顺序节点 + Watcher）
│   ├── Leader 选举（最小序号节点当选）
│   ├── 服务注册发现（临时节点 + Watcher）
│   └── 配置中心（数据节点 + Watcher）
├── 局限性
│   ├── 写性能瓶颈（Leader 单点）
│   ├── 不适合大数据量存储
│   └── Leader 切换期间不可用
└── 替代方案
    ├── etcd（Kubernetes 生态）
    └── Consul（多数据中心服务发现）
```

---

> **复习建议：** 面试中关于 ZooKeeper 的问题通常围绕以下几个核心展开：（1）数据模型与节点类型（特别是临时节点）；（2）Watcher 机制的特性与局限；（3）分布式锁的实现与羊群效应；（4）ZAB 协议的基本流程；（5）与 etcd/Consul/Redis 的对比。建议结合实际使用场景（如 Dubbo 注册中心、Kafka 元数据管理）进行理解，而不是死记硬背。
