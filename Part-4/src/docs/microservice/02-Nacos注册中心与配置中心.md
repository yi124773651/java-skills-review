# Nacos 注册中心与配置中心

> Java 后端面试复习指南 — Nacos 篇，全面覆盖服务注册/发现原理、AP/CP 模式切换、临时/持久实例区别、配置热更新机制、集群架构、Nacos vs Eureka vs ZooKeeper vs Consul 对比，配合代码实战与高频面试题。

---

## 一、Nacos 概述

### 1.1 什么是 Nacos

**Nacos** 的名字来源于 **Na**ming + **Co**nfiguration + **S**ervice，是阿里巴巴开源的一款集**服务注册中心**与**配置中心**于一体的中间件。它是 Spring Cloud Alibaba 技术栈的核心组件之一，在国内微服务生态中占据主导地位。

```
Nacos 定位：
┌────────────────────────────────────────────────┐
│                    Nacos                        │
│                                                │
│   ┌──────────────────┐  ┌──────────────────┐   │
│   │    注册中心       │  │    配置中心       │   │
│   │  Naming Service  │  │  Config Service  │   │
│   │                  │  │                  │   │
│   │ · 服务注册       │  │ · 配置管理       │   │
│   │ · 服务发现       │  │ · 配置热更新     │   │
│   │ · 健康检查       │  │ · 多环境隔离     │   │
│   │ · 负载均衡       │  │ · 灰度发布       │   │
│   └──────────────────┘  └──────────────────┘   │
│                                                │
│   统一管控台（Console）   开放 API（OpenAPI）    │
└────────────────────────────────────────────────┘
```

### 1.2 核心能力

| 能力 | 说明 |
|------|------|
| **服务注册与发现** | 服务提供者启动时注册到 Nacos，消费者从 Nacos 获取服务列表 |
| **配置管理** | 集中管理所有微服务的配置，支持热更新，无需重启 |
| **健康检查** | 自动检测服务健康状态，异常实例自动剔除 |
| **DNS 服务** | 支持基于 DNS 协议的服务发现（较少使用） |
| **元数据管理** | 服务实例可携带自定义元数据，用于灰度路由、标签路由等 |

### 1.3 为什么选择 Nacos

- **功能完整**：注册中心 + 配置中心一站式解决，不需要额外引入 Spring Cloud Config + Bus
- **AP/CP 可切换**：根据业务场景灵活选择一致性模型
- **中文社区活跃**：阿里开源，国内文档、案例丰富
- **性能出色**：Nacos 2.x 引入 gRPC 长连接，注册发现性能大幅提升
- **生态融合**：与 Dubbo、Spring Cloud、Sentinel、Seata 等深度集成

---

## 二、注册中心原理

### 2.1 服务注册

服务实例在启动时，会向 Nacos Server 发送注册请求，将自身的实例信息注册上去。

**注册信息包含：**

| 字段 | 说明 | 示例 |
|------|------|------|
| `serviceName` | 服务名称 | `order-service` |
| `ip` | 实例 IP | `192.168.1.100` |
| `port` | 实例端口 | `8080` |
| `weight` | 权重（影响负载均衡） | `1.0` |
| `healthy` | 健康状态 | `true` |
| `enabled` | 是否启用 | `true` |
| `ephemeral` | 是否为临时实例 | `true` |
| `metadata` | 自定义元数据 | `{"version":"v2","region":"east"}` |
| `clusterName` | 集群名称 | `DEFAULT` |
| `groupName` | 分组名称 | `DEFAULT_GROUP` |
| `namespaceld` | 命名空间 | `public` |

**注册流程：**

```
服务提供者启动
      │
      ▼
┌─────────────┐     HTTP/gRPC      ┌──────────────┐
│  Provider   │ ──────────────────→ │  Nacos Server │
│  实例启动    │   POST /nacos/v1/  │              │
│             │   ns/instance      │  注册表存储   │
└─────────────┘                    │  (内存 + 磁盘)│
                                   └──────────────┘
```

### 2.2 临时实例 vs 持久实例

这是 Nacos 与 Eureka 等注册中心的重要区别——Nacos 支持两种类型的实例。

| 维度 | 临时实例（Ephemeral） | 持久实例（Persistent） |
|------|----------------------|----------------------|
| **注册方式** | 客户端主动注册 | 客户端或 API 注册 |
| **存活检测** | 客户端主动发送心跳 | 服务端主动探测（TCP/HTTP） |
| **不健康处理** | 超时后自动剔除 | 仅标记为不健康，不剔除 |
| **一致性协议** | AP 模式（Distro 协议） | CP 模式（Raft 协议） |
| **适用场景** | 微服务实例（弹性伸缩） | 数据库、缓存等基础设施 |
| **默认值** | `ephemeral=true`（默认） | 需显式设置 `ephemeral=false` |

**面试关键点：** 为什么要区分临时实例和持久实例？

> 微服务实例经常上下线（弹性扩缩容），适合用临时实例，实例下线后自动从注册表剔除。而数据库、Redis 等基础服务不会频繁上下线，即使暂时不可达也不应该从注册表中删除，适合用持久实例，由服务端持续探测其状态。

### 2.3 心跳机制

**临时实例的心跳机制：**

```
Client                          Nacos Server
  │                                  │
  │──── 心跳（每 5s）──────────────→ │  收到心跳，更新实例状态
  │                                  │
  │──── 心跳（每 5s）──────────────→ │
  │                                  │
  │     (网络故障，心跳中断)           │
  │                                  │
  │   15s 未收到心跳 ←─────────────  │  标记为不健康（healthy=false）
  │                                  │
  │   30s 未收到心跳 ←─────────────  │  从注册表剔除该实例
  │                                  │
```

| 时间阈值 | 行为 | 对应参数 |
|----------|------|---------|
| **5 秒** | 客户端发送一次心跳 | `heartBeatInterval` |
| **15 秒** | 未收到心跳，标记为不健康 | `heartBeatTimeout` |
| **30 秒** | 未收到心跳，从注册表删除 | `ipDeleteTimeout` |

**持久实例的探测机制：**

Nacos Server 会主动向持久实例发起健康检查：

- **TCP 探测**：尝试建立 TCP 连接，连接成功即认为健康
- **HTTP 探测**：发送 HTTP 请求，返回 200 即认为健康
- 探测失败仅标记为不健康，**不会剔除实例**

### 2.4 服务发现

服务消费者从 Nacos 获取服务提供者列表的过程称为服务发现。Nacos 采用 **Push + Pull 结合** 的混合模式。

```
                    Nacos Server
                    ┌──────────┐
         ┌──────── │ 服务注册表 │ ────────┐
         │         └──────────┘          │
    Push │    (实例变化时主动推送)        │ Pull
  (UDP)  │                               │ (定时拉取)
         ▼                               ▼
    ┌──────────┐                   ┌──────────┐
    │ Consumer │                   │ Consumer │
    │ 本地缓存  │ ←───── 兜底 ─────│ 定时任务  │
    └──────────┘                   └──────────┘
```

**发现机制详解：**

| 机制 | 说明 | 目的 |
|------|------|------|
| **订阅推送（Push）** | 客户端订阅服务，当实例列表变更时 Nacos 主动推送（Nacos 1.x 用 UDP，2.x 用 gRPC） | 实时性 |
| **定时拉取（Pull）** | 客户端定时从 Nacos 拉取最新服务列表（默认间隔 6 秒） | 补偿推送丢失 |
| **本地缓存** | 客户端在内存中缓存服务列表，Nacos 不可用时降级使用缓存 | 容灾 |
| **故障转移文件** | 客户端将服务列表持久化到本地磁盘 `~/.nacos/naming/` | 重启后恢复 |

**面试关键点：** 为什么要 Push + Pull 结合？

> 单纯 Push 可能因为网络问题导致推送丢失；单纯 Pull 的实时性不够（有延迟窗口）。两者结合既保证实时性又保证可靠性。本地缓存和故障转移文件进一步增强了可用性——即使 Nacos Server 整个宕机，客户端仍能用缓存的服务列表继续工作。

### 2.5 健康检查与保护阈值

#### 保护阈值（Protect Threshold）

保护阈值是 Nacos 防止服务雪崩的重要机制。

**原理：** 当一个服务的健康实例比例低于保护阈值时，Nacos 会将不健康的实例也返回给消费者，避免所有流量涌向少量健康实例导致它们也被压垮。

```
场景：order-service 有 10 个实例，保护阈值 = 0.4

正常状态：10 个健康实例
  → 正常返回 10 个健康实例

异常状态：只剩 3 个健康实例（30% < 40% 保护阈值）
  → 触发保护！返回全部 10 个实例（含 7 个不健康的）
  → 宁可部分请求失败，也不让 3 个健康实例被压垮

恢复状态：健康实例恢复到 5 个（50% > 40%）
  → 取消保护，只返回 5 个健康实例
```

**保护阈值 vs Eureka 自我保护：**

| 维度 | Nacos 保护阈值 | Eureka 自我保护 |
|------|---------------|----------------|
| **触发条件** | 健康实例比例 < 阈值 | 心跳续约比例 < 85% |
| **行为** | 返回所有实例（含不健康的） | 不剔除任何过期实例 |
| **粒度** | 服务级别（每个服务单独配置） | 全局级别 |
| **目的** | 防止健康实例被压垮 | 防止网络分区误剔除 |

### 2.6 AP 与 CP 模式

Nacos 的一大创新是同时支持 AP 和 CP 两种一致性模型。

```
┌──────────────────────────────────────────────────┐
│                   Nacos Server                    │
│                                                  │
│   临时实例注册表            持久实例注册表          │
│   ┌───────────────┐        ┌───────────────┐     │
│   │  AP 模式       │        │  CP 模式       │     │
│   │  Distro 协议   │        │  Raft 协议     │     │
│   │               │        │               │     │
│   │  · 最终一致性  │        │  · 强一致性    │     │
│   │  · 高可用优先  │        │  · 一致性优先  │     │
│   │  · 每个节点都  │        │  · Leader 写入 │     │
│   │    可接受写入  │        │  · 过半提交    │     │
│   └───────────────┘        └───────────────┘     │
└──────────────────────────────────────────────────┘
```

#### Distro 协议（AP 模式）

Distro 是 Nacos 自研的 AP 分布式协议，特点：

1. **每个节点都是平等的**，都可以接受客户端的注册和查询请求
2. 节点接收到写请求后，先写入本地，然后**异步复制到其他节点**
3. 在节点间数据不一致时，仍然可以对外提供服务（高可用）
4. 最终所有节点的数据会趋于一致（最终一致性）
5. 新节点加入集群时，会从其他节点**全量拉取数据**

#### Raft 协议（CP 模式）

Nacos 使用 Raft 协议来管理持久实例的数据一致性：

1. 集群中选举一个 **Leader 节点**，所有写操作必须经过 Leader
2. Leader 将数据变更复制到 **过半数的 Follower** 后才确认提交
3. Leader 故障时，Follower 通过选举产生新 Leader
4. 在选举期间，集群**无法提供写服务**（牺牲可用性保证一致性）

#### 三大注册中心 CAP 模型对比

| 注册中心 | CAP 模型 | 一致性协议 | 说明 |
|----------|---------|-----------|------|
| **Eureka** | AP | 无（Peer-to-Peer 复制） | 纯 AP，牺牲一致性换可用性 |
| **ZooKeeper** | CP | ZAB 协议 | 纯 CP，Leader 选举期间不可用 |
| **Consul** | CP | Raft 协议 | 默认 CP，支持配置成 stale 模式近似 AP |
| **Nacos** | AP + CP | Distro + Raft | 临时实例 AP，持久实例 CP，灵活切换 |

**面试关键点：** Nacos 是 AP 还是 CP？

> Nacos 不是简单的 AP 或 CP，而是**混合模型**。对于临时实例（微服务），使用 AP 模式（Distro 协议），优先保证可用性；对于持久实例（基础设施服务），使用 CP 模式（Raft 协议），优先保证一致性。实例类型由 `ephemeral` 字段决定，默认为临时实例（AP）。这是 Nacos 相比 Eureka 和 ZooKeeper 的优势所在。

---

## 三、配置中心原理

### 3.1 配置管理模型

Nacos 使用三级层次结构来组织配置：

```
┌─────────────────────────────────────────────────┐
│                  Namespace（命名空间）             │
│    用途：环境隔离（dev / test / prod）              │
│                                                 │
│    ┌───────────────────────────────────────┐     │
│    │            Group（分组）               │     │
│    │   用途：项目/业务隔离                    │     │
│    │                                       │     │
│    │   ┌─────────────────────────────┐     │     │
│    │   │       Data ID（配置集）      │     │     │
│    │   │  用途：具体某个配置文件        │     │     │
│    │   │  格式：${prefix}-${profile}  │     │     │
│    │   │        .${file-extension}   │     │     │
│    │   └─────────────────────────────┘     │     │
│    └───────────────────────────────────────┘     │
└─────────────────────────────────────────────────┘
```

**各层含义与最佳实践：**

| 层级 | 说明 | 示例 | 最佳实践 |
|------|------|------|---------|
| **Namespace** | 命名空间，最外层隔离 | `dev`, `test`, `prod` | 按环境隔离 |
| **Group** | 分组，Namespace 内的逻辑分组 | `DEFAULT_GROUP`, `TRADE_GROUP` | 按项目或业务线分组 |
| **Data ID** | 配置集标识，对应一个具体配置文件 | `order-service-dev.yaml` | `${服务名}-${环境}.${格式}` |

**Data ID 命名规则：**

```
Data ID = ${spring.application.name}-${spring.profiles.active}.${file-extension}

示例：
  spring.application.name = order-service
  spring.profiles.active  = dev
  file-extension          = yaml

  → Data ID = order-service-dev.yaml
```

**多环境隔离方案：**

| 方案 | 做法 | 适用场景 |
|------|------|---------|
| **Namespace 隔离** | 每个环境一个 Namespace | 推荐！环境间完全隔离 |
| **Group 隔离** | 同一 Namespace 下不同 Group | 同环境不同项目 |
| **Data ID 隔离** | 通过 profile 后缀区分 | 简单场景 |

### 3.2 配置热更新（长轮询机制）

Nacos 配置中心的核心特性是**配置热更新**——修改配置后无需重启服务即可生效。其底层基于**长轮询（Long Polling）**机制实现。

#### 长轮询原理

```
Client                              Nacos Server
  │                                      │
  │ ①  发起长轮询请求                      │
  │  POST /listener                      │
  │  body: dataId + group + md5          │
  │ ────────────────────────────────────→ │
  │                                      │
  │       ② 服务端比较 MD5                 │
  │          如果 MD5 一致（配置未变）       │
  │          → hold 住请求，不立即返回      │
  │                                      │
  │       ... 等待中（最长 29.5s）...       │
  │                                      │
  │       ③-A 配置变更了！                 │
  │          → 立即返回变更的 dataId        │
  │ ←──────────────────────────────────── │
  │                                      │
  │ ④  客户端收到变更通知                   │
  │     GET /configs?dataId=xxx          │
  │ ────────────────────────────────────→ │
  │                                      │
  │ ⑤  返回最新配置内容                     │
  │ ←──────────────────────────────────── │
  │                                      │
  │ ⑥  重新发起长轮询（回到步骤 ①）         │
  │ ────────────────────────────────────→ │
  │                                      │

  ③-B 超时（29.5s 内配置无变化）
  │ ←── 返回空结果 ─────────────────────── │
  │     客户端重新发起长轮询（回到步骤 ①）   │
```

**长轮询的关键细节：**

| 要点 | 说明 |
|------|------|
| **超时时间** | 客户端设置 30s，服务端提前 500ms（29.5s）返回，避免客户端超时 |
| **MD5 校验** | 客户端携带配置的 MD5 值，服务端比较 MD5 来判断配置是否变更 |
| **分批监听** | 客户端将监听的配置分成多个批次，每批最多 3000 个配置 |
| **变更通知** | 配置变更时，服务端只返回变更的 Data ID，客户端再主动拉取具体配置内容 |

**面试关键点：** 为什么用长轮询而不是长连接推送？

> Nacos 1.x 使用长轮询是因为它基于 HTTP 协议实现，HTTP 是短连接协议，不适合做持续推送。长轮询是 HTTP 下实现"准实时"通知的经典方案，兼容性好、实现简单。Nacos 2.x 已经引入 gRPC 长连接，配置变更通知改为真正的服务端推送，实时性更好。

#### Spring Boot 中的配置热更新

**方式一：@RefreshScope + @Value**

```java
@RestController
@RefreshScope  // 关键注解！标记该 Bean 需要在配置变更时刷新
public class OrderController {

    @Value("${order.max-amount:10000}")
    private Integer maxAmount;  // 配置变更后，该字段会自动更新

    @GetMapping("/max-amount")
    public Integer getMaxAmount() {
        return maxAmount;
    }
}
```

**原理：** `@RefreshScope` 使 Bean 变为懒加载的代理对象。当配置变更时，Spring Cloud 销毁旧 Bean 实例，下次调用时创建新 Bean 并注入最新配置值。

**方式二：@ConfigurationProperties（推荐）**

```java
@Data
@Component
@ConfigurationProperties(prefix = "order")
public class OrderProperties {

    private Integer maxAmount = 10000;
    private Integer timeout = 3000;
    private Boolean enableDiscount = true;
}
```

```java
@RestController
public class OrderController {

    @Autowired
    private OrderProperties orderProperties;  // 自动感知配置变更

    @GetMapping("/config")
    public OrderProperties getConfig() {
        return orderProperties;
    }
}
```

**原理：** `@ConfigurationProperties` 注解的 Bean 天然支持 Nacos 配置热更新，无需额外加 `@RefreshScope`。当配置变更时，Spring Cloud 会自动重新绑定属性值。

**两种方式对比：**

| 维度 | @RefreshScope + @Value | @ConfigurationProperties |
|------|----------------------|-------------------------|
| **是否需要额外注解** | 需要 `@RefreshScope` | 不需要，天然支持 |
| **刷新机制** | 销毁并重建整个 Bean | 仅重新绑定属性值 |
| **性能影响** | Bean 重建有一定开销 | 属性重绑定，开销小 |
| **推荐度** | 适合简单场景 | **推荐**，类型安全 |

### 3.3 灰度发布

Nacos 支持配置的灰度发布（Beta 发布），可以将配置变更先推送到部分实例验证，再全量发布。

**灰度发布流程：**

```
第一步：Beta 发布
  → 在 Nacos 控制台发布 Beta 配置
  → 指定灰度 IP 列表（如 192.168.1.100, 192.168.1.101）
  → 只有指定 IP 的实例会收到新配置

第二步：验证
  → 观察灰度实例的运行状态
  → 确认配置变更无问题

第三步：全量发布
  → 将 Beta 配置正式发布
  → 所有实例收到新配置
```

**灰度发布的限制：**
- 目前仅支持按 IP 指定灰度范围
- 不支持按百分比灰度
- 生产环境中通常配合 Gateway 的灰度路由一起使用

---

## 四、Nacos 集群架构

### 4.1 集群部署方案

生产环境中 Nacos 必须以集群模式部署，确保高可用。

```
                    ┌─────────┐
                    │  Nginx  │  (VIP / SLB)
                    │ 负载均衡 │
                    └────┬────┘
                         │
           ┌─────────────┼─────────────┐
           │             │             │
    ┌──────▼─────┐ ┌─────▼──────┐ ┌────▼───────┐
    │  Nacos-1   │ │  Nacos-2   │ │  Nacos-3   │
    │ 192.168.1.1│ │ 192.168.1.2│ │ 192.168.1.3│
    │  :8848     │ │  :8848     │ │  :8848     │
    └──────┬─────┘ └─────┬──────┘ └────┬───────┘
           │             │             │
           └─────────────┼─────────────┘
                         │
                    ┌────▼────┐
                    │  MySQL  │  (主从/集群)
                    │ 外置存储 │
                    └─────────┘
```

### 4.2 集群关键配置

| 配置项 | 说明 | 建议 |
|--------|------|------|
| **节点数量** | 最少 3 个节点 | 推荐奇数节点（3/5/7），便于 Raft 选举 |
| **数据存储** | 单机用内嵌 Derby，集群用外置 MySQL | 集群模式**必须**使用 MySQL |
| **cluster.conf** | 配置集群成员列表 | 所有节点的 IP:Port |
| **前置负载均衡** | Nginx/SLB 做请求分发 | 客户端连接 VIP，而非直连某个节点 |

### 4.3 数据存储

| 模式 | 存储方式 | 适用场景 |
|------|---------|---------|
| **单机模式** | 内嵌 Derby 数据库 | 开发测试 |
| **集群模式** | 外置 MySQL 数据库 | 生产环境 |

**为什么集群必须用 MySQL？**

> 内嵌 Derby 是每个节点独立的嵌入式数据库，节点间无法共享数据。集群模式下所有节点需要共享同一个数据源（MySQL），确保配置数据的一致性。注册数据（服务实例信息）存在内存中，通过 Distro/Raft 协议在节点间同步；而配置数据通过 MySQL 共享。

### 4.4 节点间数据同步

```
数据类型         同步方式            协议
────────────    ─────────────      ──────────
临时实例数据  →  异步复制（AP）    →  Distro 协议
持久实例数据  →  Leader 复制（CP） →  Raft 协议
配置数据      →  MySQL 共享存储    →  数据库层面同步
```

**Distro 协议同步流程：**

1. 每个 Nacos 节点负责一部分服务的注册数据（按 Hash 分片）
2. 节点收到不属于自己负责的注册请求时，转发到对应的负责节点
3. 负责节点处理后，**异步**将数据同步到其他节点
4. 新节点加入时，从其他节点**全量拉取**数据

---

## 五、Nacos vs Eureka vs ZooKeeper vs Consul

### 5.1 全面对比表

| 维度 | Nacos | Eureka | ZooKeeper | Consul |
|------|-------|--------|-----------|--------|
| **开发方** | 阿里巴巴 | Netflix | Apache | HashiCorp |
| **CAP 模型** | AP + CP（可切换） | AP | CP | CP（可配近似 AP） |
| **一致性协议** | Distro + Raft | Peer-to-Peer 复制 | ZAB 协议 | Raft 协议 |
| **健康检查** | 客户端心跳 + 服务端探测 | 客户端心跳 | 会话保持（Session） | Agent 探测（TCP/HTTP/Script） |
| **配置管理** | 内置，功能完整 | 不支持 | 可实现（不推荐） | 内置 KV 存储 |
| **雪崩保护** | 保护阈值 | 自我保护机制 | 无 | 无 |
| **实例类型** | 临时 + 持久 | 仅临时 | 仅持久（临时节点） | 仅临时 |
| **访问协议** | HTTP/gRPC/DNS | HTTP | TCP（私有协议） | HTTP/DNS |
| **Spring Cloud 集成** | Spring Cloud Alibaba | Spring Cloud Netflix | Spring Cloud Zookeeper | Spring Cloud Consul |
| **管理控制台** | 内置 Web UI | 内置简易 UI | 无（需第三方） | 内置 Web UI |
| **社区活跃度** | 非常活跃（国内） | 已停止维护（2.x） | 活跃 | 活跃（海外） |
| **多数据中心** | 支持（通过 Namespace） | 不支持 | 不支持 | 原生支持 |
| **性能** | 高（gRPC 长连接） | 中 | 高 | 中 |
| **推荐场景** | 国内微服务首选 | 遗留系统维护 | Hadoop/Kafka 生态 | 海外多数据中心 |

### 5.2 选型建议

```
场景判断：

国内 Java 微服务 + Spring Cloud Alibaba？
  → Nacos（首选，一站式方案）

已有 Spring Cloud Netflix 技术栈？
  → 考虑迁移到 Nacos（Eureka 已停止维护）

需要强一致性 + 已有 ZooKeeper 基础设施？
  → ZooKeeper（但不推荐同时做注册中心和配置中心）

海外业务 + 多数据中心 + K8s 生态？
  → Consul（多数据中心原生支持）
```

---

## 六、Spring Cloud 集成实战

### 6.1 依赖引入

```xml
<!-- pom.xml -->
<dependencyManagement>
    <dependencies>
        <!-- Spring Cloud Alibaba BOM -->
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-alibaba-dependencies</artifactId>
            <version>2022.0.0.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <!-- Nacos 注册中心 -->
    <dependency>
        <groupId>com.alibaba.cloud</groupId>
        <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
    </dependency>

    <!-- Nacos 配置中心 -->
    <dependency>
        <groupId>com.alibaba.cloud</groupId>
        <artifactId>spring-cloud-starter-alibaba-nacos-config</artifactId>
    </dependency>

    <!-- Spring Cloud 2021+ 需要额外引入 bootstrap 依赖 -->
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-bootstrap</artifactId>
    </dependency>
</dependencies>
```

### 6.2 核心配置（bootstrap.yml）

**为什么用 bootstrap.yml 而不是 application.yml？**

> `bootstrap.yml` 的加载优先级高于 `application.yml`。配置中心的连接信息必须在应用上下文初始化之前就加载好，否则应用无法从 Nacos 拉取配置。因此 Nacos 配置中心的连接信息必须放在 `bootstrap.yml` 中。

```yaml
# bootstrap.yml
spring:
  application:
    name: order-service  # 服务名称，同时作为 Data ID 的前缀

  profiles:
    active: dev  # 当前环境

  cloud:
    nacos:
      # ---------- 注册中心配置 ----------
      discovery:
        server-addr: 192.168.1.10:8848  # Nacos 地址
        namespace: dev-namespace-id      # 命名空间 ID
        group: DEFAULT_GROUP             # 分组
        cluster-name: BJ                 # 集群名称（同机房优先）
        weight: 1                        # 实例权重
        ephemeral: true                  # 临时实例（默认 true）
        metadata:                        # 自定义元数据
          version: v2
          region: beijing

      # ---------- 配置中心配置 ----------
      config:
        server-addr: 192.168.1.10:8848
        namespace: dev-namespace-id
        group: DEFAULT_GROUP
        file-extension: yaml             # 配置文件格式
        prefix: order-service            # Data ID 前缀（默认为 spring.application.name）
        refresh-enabled: true            # 开启自动刷新（默认 true）

        # 共享配置（多服务共用的配置）
        shared-configs:
          - data-id: common-db.yaml
            group: SHARED_GROUP
            refresh: true
          - data-id: common-redis.yaml
            group: SHARED_GROUP
            refresh: true

        # 扩展配置
        extension-configs:
          - data-id: custom-config.yaml
            group: DEFAULT_GROUP
            refresh: true
```

### 6.3 服务注册使用

```java
// 启动类 — Spring Boot 2.x+ 自动注册，无需额外注解
@SpringBootApplication
public class OrderServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
```

```java
// 服务消费者 — 使用 DiscoveryClient 手动获取服务实例
@Service
public class OrderService {

    @Autowired
    private DiscoveryClient discoveryClient;

    public List<ServiceInstance> getProductInstances() {
        // 根据服务名获取所有健康实例
        return discoveryClient.getInstances("product-service");
    }
}
```

```java
// 服务消费者 — 使用 OpenFeign 声明式调用（推荐）
@FeignClient(name = "product-service")
public interface ProductClient {

    @GetMapping("/api/products/{id}")
    Product getProduct(@PathVariable("id") Long id);
}
```

```java
// 服务消费者 — 使用 RestTemplate + @LoadBalanced
@Configuration
public class RestConfig {

    @Bean
    @LoadBalanced  // 开启客户端负载均衡
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}

@Service
public class OrderService {

    @Autowired
    private RestTemplate restTemplate;

    public Product getProduct(Long id) {
        // 使用服务名替代 IP:Port
        return restTemplate.getForObject(
            "http://product-service/api/products/" + id,
            Product.class
        );
    }
}
```

### 6.4 配置中心使用

**Nacos 控制台创建配置：**

```
Data ID:    order-service-dev.yaml
Group:      DEFAULT_GROUP
配置格式:    YAML
配置内容:
  order:
    max-amount: 50000
    timeout: 3000
    enable-discount: true
    discount-rate: 0.85
```

**代码中读取配置：**

```java
// 方式一：@ConfigurationProperties（推荐）
@Data
@Component
@ConfigurationProperties(prefix = "order")
public class OrderProperties {
    private Integer maxAmount;
    private Integer timeout;
    private Boolean enableDiscount;
    private Double discountRate;
}

// 方式二：@Value + @RefreshScope
@RestController
@RefreshScope
public class OrderController {

    @Value("${order.max-amount}")
    private Integer maxAmount;

    @Value("${order.discount-rate}")
    private Double discountRate;
}
```

### 6.5 多环境配置管理

**Nacos 配置加载优先级（从高到低）：**

```
优先级从高到低：
1. order-service-dev.yaml     （带 profile 的配置，精确匹配环境）
2. order-service.yaml          （不带 profile 的配置，所有环境共享）
3. extension-configs           （扩展配置）
4. shared-configs              （共享配置）

高优先级覆盖低优先级的同名配置
```

**典型的多环境配置策略：**

```yaml
# order-service.yaml（所有环境共享的基础配置）
server:
  port: 8080
management:
  endpoints:
    web:
      exposure:
        include: health,info

# order-service-dev.yaml（开发环境特有配置）
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/order_dev
    username: dev_user
logging:
  level:
    root: DEBUG

# order-service-prod.yaml（生产环境特有配置）
spring:
  datasource:
    url: jdbc:mysql://mysql-master:3306/order_prod
    username: prod_user
logging:
  level:
    root: WARN
```

---

## 七、Nacos 2.x 新特性

### 7.1 gRPC 长连接替代 HTTP 短连接

Nacos 2.x 是一次重大架构升级，核心变化是用 **gRPC 长连接**替代了 1.x 的 **HTTP 短连接**。

```
Nacos 1.x 通信模型：
┌────────┐   HTTP 短连接（反复建连）   ┌──────────┐
│ Client │ ←========================→ │  Server  │
└────────┘   心跳: HTTP POST           └──────────┘
             发现: HTTP GET
             配置: HTTP Long Polling

Nacos 2.x 通信模型：
┌────────┐   gRPC 长连接（持久连接）   ┌──────────┐
│ Client │ ←─────────────────────────→│  Server  │
└────────┘   双向流，复用一个连接       └──────────┘
             心跳: 连接本身即心跳
             发现: 服务端推送
             配置: 服务端推送
```

### 7.2 关键改进

| 维度 | Nacos 1.x | Nacos 2.x |
|------|-----------|-----------|
| **通信协议** | HTTP 短连接 | gRPC 长连接 + HTTP（兼容） |
| **心跳方式** | 客户端定时 HTTP 心跳 | gRPC 连接保活（Connection Alive） |
| **配置监听** | Long Polling（长轮询） | gRPC 双向流推送 |
| **服务变更通知** | UDP 推送（不可靠） | gRPC 推送（可靠） |
| **连接管理** | 无状态，每次请求新建连接 | 有状态，连接与客户端绑定 |
| **性能** | 基线 | 注册性能提升 **2-3 倍**，查询性能提升 **2-3 倍** |
| **资源消耗** | 频繁建连，消耗大 | 长连接复用，资源节省 |
| **端口** | 8848（HTTP） | 8848（HTTP） + 9848（gRPC Client） + 9849（gRPC Server） |

### 7.3 连接管理模型

Nacos 2.x 引入了**连接（Connection）**的概念：

- 每个客户端与 Server 建立一个 gRPC 长连接
- Server 通过连接感知客户端存活状态（替代心跳机制）
- 连接断开 = 客户端下线 → 自动注销服务实例
- 连接重建时，客户端自动重新注册和订阅

**好处：**
- 不再需要客户端定时发送心跳包，减少网络开销
- 连接断开能**立即感知**，不需要等待 15s/30s 的超时时间
- 配置变更通过 gRPC 流式推送，延迟更低（毫秒级 vs 秒级）

### 7.4 向后兼容

Nacos 2.x Server 同时支持 1.x 和 2.x 的客户端：
- 1.x 客户端仍然使用 HTTP 短连接通信
- 2.x 客户端优先使用 gRPC 长连接
- 建议逐步将客户端升级到 2.x 以获得性能提升

---

## 八、面试高频问题

### Q1：Nacos 是 AP 还是 CP？

**参考回答：**

Nacos 同时支持 AP 和 CP 两种模式。对于**临时实例**（`ephemeral=true`，默认），采用 AP 模式，使用 Nacos 自研的 Distro 协议，优先保证可用性和分区容错性；对于**持久实例**（`ephemeral=false`），采用 CP 模式，使用 Raft 协议，优先保证数据强一致性。微服务场景下大多使用临时实例，即 AP 模式。

---

### Q2：Nacos 和 Eureka 的区别？为什么选 Nacos？

**参考回答：**

主要区别有五点：

1. **CAP 模型**：Eureka 是纯 AP，Nacos 同时支持 AP 和 CP
2. **配置中心**：Nacos 内置配置中心，Eureka 不支持
3. **实例类型**：Nacos 区分临时实例和持久实例，Eureka 仅有临时实例
4. **健康检查**：Nacos 支持客户端心跳和服务端主动探测两种方式，Eureka 仅靠客户端心跳
5. **社区维护**：Eureka 2.x 已停止开发，Nacos 仍在活跃迭代

选 Nacos 的核心原因：功能更全（注册中心+配置中心一体化）、AP/CP 可选、社区活跃、与 Spring Cloud Alibaba 生态无缝集成。

---

### Q3：Nacos 的配置热更新原理是什么？

**参考回答：**

Nacos 1.x 使用**长轮询（Long Polling）**机制：客户端发起 HTTP 请求到 Nacos Server，携带配置的 MD5 值。如果配置未变化，Server 会 hold 住请求最长 29.5 秒；在此期间如果配置发生变更，Server 立即响应返回变更的 Data ID，客户端再发起请求拉取最新配置内容。

Nacos 2.x 改用 **gRPC 长连接**，Server 在配置变更时直接通过 gRPC 流推送给客户端，延迟更低。

在 Spring Cloud 中，配合 `@ConfigurationProperties` 或 `@RefreshScope + @Value` 注解，可以实现 Bean 属性的自动刷新。

---

### Q4：Nacos 临时实例和持久实例有什么区别？

**参考回答：**

| 维度 | 临时实例 | 持久实例 |
|------|---------|---------|
| 注册方式 | 客户端注册，服务下线自动注销 | API 注册，需要手动注销 |
| 健康检查 | 客户端发心跳（5s/15s/30s） | Server 主动探测 |
| 不健康时 | 超时剔除 | 仅标记不健康，不剔除 |
| 一致性 | AP（Distro 协议） | CP（Raft 协议） |
| 场景 | 微服务实例 | 数据库、Redis 等基础服务 |

---

### Q5：Nacos 集群如何部署？数据怎么同步？

**参考回答：**

Nacos 集群至少 3 个节点（推荐奇数），前面挂 Nginx 或 SLB 做负载均衡。存储方面，单机用内嵌 Derby，集群必须使用外置 MySQL 存储配置数据。

数据同步分三类：
- **临时实例数据**：通过 Distro 协议异步复制（AP），每个节点负责一部分数据，写入后异步同步到其他节点
- **持久实例数据**：通过 Raft 协议强一致复制（CP），只有 Leader 节点处理写请求，写入需过半节点确认
- **配置数据**：所有节点共享同一个 MySQL 数据库，不需要节点间同步

---

### Q6：Nacos 的保护阈值是什么？和 Eureka 的自我保护有什么区别？

**参考回答：**

保护阈值是 Nacos 防止服务雪崩的机制。当一个服务的健康实例比例低于保护阈值时，Nacos 会将不健康的实例也返回给消费者，避免所有流量压在少量健康实例上导致级联故障。

与 Eureka 自我保护的区别：Eureka 自我保护是全局级别的，当整体心跳续约比例低于 85% 时触发，所有过期实例都不会被剔除；Nacos 保护阈值是服务级别的，粒度更细，而且它不是不剔除实例，而是将不健康实例也返回，让流量分散。

---

### Q7：Nacos 2.x 相比 1.x 有哪些改进？

**参考回答：**

最核心的改进是用 **gRPC 长连接**替代了 HTTP 短连接。具体包括：

1. **性能提升**：注册和查询性能提升 2-3 倍
2. **实时性增强**：服务变更和配置变更通过 gRPC 推送，延迟从秒级降为毫秒级
3. **心跳简化**：不再需要客户端定时心跳，连接本身就代表存活状态，断连即感知下线
4. **资源节省**：长连接复用替代频繁建连，减少 TCP 连接开销
5. **向后兼容**：2.x Server 同时支持 1.x 和 2.x 客户端

---

### Q8：Nacos 配置中心的 Namespace、Group、Data ID 怎么设计？

**参考回答：**

推荐设计方案：

- **Namespace**：按环境隔离，如 `dev`、`test`、`staging`、`prod`，各环境互不影响
- **Group**：按项目或业务线隔离，如 `TRADE_GROUP`、`USER_GROUP`，同一环境下不同项目的配置不互相干扰
- **Data ID**：对应具体的配置文件，命名规则为 `${服务名}-${profile}.${格式}`，如 `order-service-dev.yaml`

配置加载优先级从高到低：带 profile 的配置 > 不带 profile 的基础配置 > 扩展配置 > 共享配置。可以将多服务通用的配置（如数据库连接池、Redis 配置）抽取为共享配置，通过 `shared-configs` 引用。

---

## 九、知识速记卡片

```
┌──────────────────────────────────────────────────────┐
│                  Nacos 核心知识速记                     │
├──────────────────────────────────────────────────────┤
│                                                      │
│  注册中心：                                           │
│  · 临时实例 = AP（Distro） = 客户端心跳 = 自动剔除    │
│  · 持久实例 = CP（Raft）   = 服务端探测 = 仅标不健康   │
│  · 心跳三阈值：5s 发送 / 15s 不健康 / 30s 剔除        │
│  · 发现机制：Push + Pull + 本地缓存 + 磁盘文件        │
│  · 保护阈值：健康比例低于阈值 → 返回所有实例           │
│                                                      │
│  配置中心：                                           │
│  · 三级模型：Namespace → Group → Data ID              │
│  · 热更新：1.x 长轮询(29.5s) / 2.x gRPC 推送        │
│  · 优先级：profile > 基础 > extension > shared        │
│  · 刷新方式：@ConfigurationProperties（推荐）          │
│             @RefreshScope + @Value                   │
│                                                      │
│  集群：                                               │
│  · ≥3 节点，推荐奇数                                  │
│  · 配置存储：MySQL（集群必须）                         │
│  · 注册数据：内存 + Distro/Raft 协议同步              │
│                                                      │
│  2.x 升级：                                           │
│  · gRPC 长连接替代 HTTP 短连接                        │
│  · 连接即心跳，断连即下线                              │
│  · 性能提升 2-3 倍                                    │
│                                                      │
│  对比记忆：                                           │
│  · Eureka = 纯 AP + 无配置中心 + 已停维               │
│  · ZooKeeper = 纯 CP + ZAB + 无专用配置中心           │
│  · Consul = CP + Raft + 多数据中心 + 海外主流          │
│  · Nacos = AP+CP + Distro+Raft + 国内首选             │
│                                                      │
└──────────────────────────────────────────────────────┘
```

---

## 十、参考资料

- [Nacos 官方文档](https://nacos.io/zh-cn/docs/what-is-nacos.html)
- [Spring Cloud Alibaba 官方文档](https://sca.aliyun.com/)
- [Nacos 架构设计](https://nacos.io/zh-cn/docs/architecture.html)
- [Nacos 2.0 升级文档](https://nacos.io/zh-cn/docs/2.0.0-upgrading.html)
