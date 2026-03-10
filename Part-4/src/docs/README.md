# Part-4：分布式系统与微服务

> Java 后端面试复习指南 — 分布式篇，覆盖分布式理论、微服务架构、消息队列、分布式事务、分布式存储、云原生与可观测性。

---

## 模块总览

| 模块 | 目录 | 篇数 | 核心内容 | 面试热度 |
|------|------|------|---------|---------|
| 分布式理论基础 | [theory/](theory/README.md) | 4 | CAP/BASE、Raft/ZAB 算法、ZooKeeper、分布式 ID/锁 | ★★★★☆ |
| 微服务与 Spring Cloud | [microservice/](microservice/README.md) | 6 | 架构设计、Nacos、Feign、Gateway、Dubbo、gRPC | ★★★★★ |
| 消息队列 | [mq/](mq/README.md) | 5 | MQ 选型、Kafka、RocketMQ、消息可靠性/顺序/幂等 | ★★★★★ |
| 分布式事务 | [transaction/](transaction/README.md) | 3 | 2PC/TCC/SAGA、Seata 四种模式、实践方案选型 | ★★★★★ |
| 分布式存储与搜索 | [storage/](storage/README.md) | 5 | 分库分表、ShardingSphere、读写分离、Elasticsearch | ★★★★☆ |
| 云原生与可观测性 | [cloud-native/](cloud-native/README.md) | 5 | Docker、K8s、限流熔断降级、链路追踪、ELK | ★★★★☆ |

**合计：28 篇文档 + 7 个 README**

---

## 与 Part-3 的关系

Part-4 是 Part-3 的延伸，从**单体应用知识**扩展到**分布式系统知识**：

```
Part-3 (单体基础)                    Part-4 (分布式扩展)
─────────────────                    ─────────────────
MySQL 事务 ACID          ──────→     分布式事务 (2PC/TCC/Seata)
MySQL binlog / 主从      ──────→     读写分离 / 数据同步 (Canal)
MySQL 索引 / SQL 优化    ──────→     分库分表 / ShardingSphere
Redis 分布式锁           ──────→     分布式锁横向对比 (Redis/ZK/DB)
Redis Cluster            ──────→     CAP 理论 / 一致性算法
Spring Boot 自动配置     ──────→     Spring Cloud 微服务组件
Spring 事务管理          ──────→     分布式事务与 MQ 最终一致性
Spring MVC               ──────→     Gateway / Feign / RPC
Spring 设计模式          ──────→     微服务架构设计模式
```

---

## 建议学习路线

按面试频率和知识依赖关系，推荐以下学习顺序：

```
第一阶段：高频必考
├── 1. transaction/  — 分布式事务（篇数少、面试必问、与 Part-3 衔接紧密）
├── 2. mq/           — 消息队列（面试必考、与事务常搭配出题）
└── 3. microservice/ — 微服务架构（篇幅最大、Spring Cloud 生态）

第二阶段：理论补充
└── 4. theory/       — 分布式理论（为前三模块补充理论根基）

第三阶段：进阶扩展
├── 5. storage/      — 分布式存储（中高频、与 Part-3 MySQL 互补）
└── 6. cloud-native/ — 云原生与可观测性（偏运维、按岗位深度调整）
```

---

## 全局知识关联图

```
                    ┌─────────────────────────────┐
                    │     theory/ 分布式理论        │
                    │  CAP · BASE · Raft · ZAB     │
                    └──────────┬──────────────────┘
                               │
            ┌──────────────────┼──────────────────┐
            │                  │                   │
            ▼                  ▼                   ▼
┌───────────────────┐ ┌───────────────┐ ┌──────────────────┐
│ microservice/     │ │ mq/           │ │ transaction/     │
│ 微服务架构         │ │ 消息队列       │ │ 分布式事务        │
│ Nacos·Dubbo·GW   │ │ Kafka·RocketMQ│ │ Seata·TCC·SAGA  │
└────────┬──────────┘ └───────┬───────┘ └────────┬─────────┘
         │                    │                   │
         │            ┌──────┴──────┐             │
         │            │ MQ 最终一致  │             │
         │            │    性方案    │─────────────┘
         │            └─────────────┘
         │                    │
         ▼                    ▼
┌───────────────────┐ ┌───────────────────┐
│ cloud-native/     │ │ storage/          │
│ 限流·熔断·降级     │ │ 分库分表·ES       │
│ Docker·K8s·ELK   │ │ 读写分离·Canal    │
└───────────────────┘ └───────────────────┘
         │                    │
         └────────┬───────────┘
                  ▼
        ┌──────────────────┐
        │    Part-3 基础    │
        │ MySQL·Redis·Spring│
        │ MyBatis·Testing  │
        └──────────────────┘
```

---

## 面试高频 TOP 15（跨模块）

| 排名 | 问题 | 所在模块 |
|------|------|---------|
| 1 | Kafka 怎么保证消息不丢失？ | mq/ |
| 2 | 分布式事务有哪些解决方案？ | transaction/ |
| 3 | Seata AT 模式原理？ | transaction/ |
| 4 | 限流算法有哪些？令牌桶 vs 漏桶？ | cloud-native/ |
| 5 | Dubbo 的整体架构和调用流程？ | microservice/ |
| 6 | CAP 定理怎么理解？ | theory/ |
| 7 | 如何保证消息幂等性？ | mq/ |
| 8 | 什么时候需要分库分表？ | storage/ |
| 9 | Nacos 注册中心原理？和 Eureka 的区别？ | microservice/ |
| 10 | RocketMQ 事务消息怎么实现？ | mq/ |
| 11 | 分布式锁的实现方案？Redis vs ZK？ | theory/ |
| 12 | 熔断器三种状态？Sentinel vs Hystrix？ | cloud-native/ |
| 13 | 主从复制延迟怎么解决？ | storage/ |
| 14 | Docker 和虚拟机的区别？ | cloud-native/ |
| 15 | 微服务架构的优缺点？ | microservice/ |
