# 分布式理论基础

> 分布式系统核心理论知识，为微服务架构、消息队列、分布式事务等模块提供理论根基。

---

## 目录

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [分布式系统核心理论](01-分布式系统核心理论.md) | CAP 定理深入、BASE 理论、PACELC 模型、一致性模型（强/弱/最终一致性）、FLP 不可能定理 | ★★★★☆ |
| 02 | [分布式一致性算法](02-分布式一致性算法.md) | Paxos 基本/Multi-Paxos、Raft（选举/日志复制/安全性）、ZAB 协议、Gossip 协议、算法对比 | ★★★★☆ |
| 03 | [分布式协调与 ZooKeeper](03-分布式协调与ZooKeeper.md) | ZK 架构、ZNode 数据模型、Watcher 机制、ZAB 选举流程、会话管理、典型应用场景、ZK vs etcd | ★★★★☆ |
| 04 | [分布式 ID 与分布式锁](04-分布式ID与分布式锁.md) | 雪花算法、Leaf、UUID 方案对比；Redis/ZK/DB 分布式锁横向对比、Redlock 争议、锁续期 | ★★★★★ |

---

## 面试高频 TOP 5

1. **CAP 定理怎么理解？能不能同时满足三个？**
   → [01-分布式系统核心理论](01-分布式系统核心理论.md)

2. **Raft 算法的选举和日志复制流程？**
   → [02-分布式一致性算法](02-分布式一致性算法.md)

3. **ZooKeeper 的 Watcher 机制？ZAB 协议？**
   → [03-分布式协调与ZooKeeper](03-分布式协调与ZooKeeper.md)

4. **分布式 ID 生成方案对比？雪花算法的时钟回拨怎么处理？**
   → [04-分布式ID与分布式锁](04-分布式ID与分布式锁.md)

5. **Redis 分布式锁和 ZooKeeper 分布式锁的区别？**
   → [04-分布式ID与分布式锁](04-分布式ID与分布式锁.md)

---

## 知识关联图

```
分布式理论基础
│
├── CAP / BASE 理论
│   ├── CP 系统 → ZooKeeper、etcd、Consul
│   ├── AP 系统 → Eureka、Nacos (AP 模式)
│   └── BASE → 最终一致性 → 消息队列 / 分布式事务
│
├── 一致性算法
│   ├── Raft   → etcd (K8s 底层)
│   ├── ZAB    → ZooKeeper
│   ├── Paxos  → Google Chubby
│   └── Gossip → Redis Cluster、Consul
│
├── 分布式协调
│   ├── ZooKeeper → Dubbo 注册中心、Kafka 元数据
│   └── etcd      → Kubernetes 状态存储
│
└── 分布式 ID / 锁
    ├── 雪花算法   ←──→ 分库分表主键（storage 模块）
    ├── Redis 锁   ←──→ Part-3 Redis 应用场景
    └── ZK 锁      ←──→ ZooKeeper 临时顺序节点
```

---

## 与其他模块的交叉考点

| 交叉点 | 本模块 | 关联模块 |
|--------|--------|---------|
| **CAP 选型** | CAP/BASE 理论 | microservice/ — Nacos AP/CP 切换 |
| **一致性算法** | Raft/ZAB | cloud-native/ — etcd (K8s) |
| **分布式锁** | Redis/ZK 锁对比 | Part-3 db/08 — Redis SETNX + Lua |
| **分布式 ID** | 雪花算法 | storage/ — 分库分表主键生成 |
| **Gossip 协议** | 协议原理 | Part-3 db/07 — Redis Cluster |

---

## 学习建议

1. **优先掌握**：CAP/BASE 是面试"开门题"，Raft 是最常考的一致性算法
2. **画图理解**：Raft 选举过程、ZK 会话/Watcher 时序图 — 面试中能画出来加分
3. **对比记忆**：ZK vs etcd、Redis 锁 vs ZK 锁、各种分布式 ID 方案 — 对比是面试官最爱问法
4. **与 Part-3 衔接**：Part-3 已涉及 CAP/BASE 概述和 Redis 分布式锁，本模块做深入展开
