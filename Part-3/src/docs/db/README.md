# 数据库面试核心知识点

> Java 后端面试数据库复习指南，覆盖 MySQL、Redis 及常用数据库高频考点。

---

## 目录

### MySQL 专题

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [MySQL 基础与存储引擎](01-MySQL基础与存储引擎.md) | 架构分层、InnoDB 特性、InnoDB vs MyISAM、redo/undo/binlog 日志、两阶段提交 | ★★★★★ |
| 02 | [MySQL 索引原理](02-MySQL索引原理.md) | B+Tree 结构、聚簇索引 vs 二级索引、联合索引与最左前缀、覆盖索引、索引失效场景、EXPLAIN | ★★★★★ |
| 03 | [MySQL 事务与锁机制](03-MySQL事务与锁机制.md) | ACID、四种隔离级别、MVCC 原理（ReadView + undo log 版本链）、行锁/间隙锁/临键锁、死锁 | ★★★★★ |
| 04 | [MySQL 性能优化与 SQL 调优](04-MySQL性能优化与SQL调优.md) | 慢查询定位、EXPLAIN 深入分析、SQL 优化技巧、深分页、分库分表、读写分离 | ★★★★☆ |

### Redis 专题

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 05 | [Redis 数据结构与底层实现](05-Redis数据结构与底层实现.md) | 五大数据类型、SDS、跳表、渐进式 rehash、编码转换、RedisObject | ★★★★★ |
| 06 | [Redis 持久化机制](06-Redis持久化机制.md) | RDB 快照、AOF 日志、AOF 重写、混合持久化、COW 机制 | ★★★★☆ |
| 07 | [Redis 高可用架构](07-Redis高可用架构.md) | 主从复制流程、Sentinel 故障转移、Cluster 哈希槽分片、Gossip 协议 | ★★★★☆ |
| 08 | [Redis 应用场景与常见问题](08-Redis应用场景与常见问题.md) | 缓存穿透/击穿/雪崩、缓存一致性、分布式锁、过期策略、内存淘汰、大 Key 问题 | ★★★★★ |

### 通识与扩展

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 09 | [数据库通识与对比](09-数据库通识与对比.md) | SQL vs NoSQL、CAP/BASE 理论、分布式事务、MySQL vs PG、MongoDB、ES、连接池、选型指南 | ★★★★☆ |

---

## 面试高频 TOP 10

按出现频率排序的最常考问题：

1. **MySQL 索引为什么用 B+Tree？聚簇索引和非聚簇索引的区别？**
   → [02-MySQL索引原理](02-MySQL索引原理.md)

2. **MySQL 事务隔离级别？MVCC 怎么实现的？**
   → [03-MySQL事务与锁机制](03-MySQL事务与锁机制.md)

3. **Redis 缓存穿透、击穿、雪崩的区别和解决方案？**
   → [08-Redis应用场景与常见问题](08-Redis应用场景与常见问题.md)

4. **Redis 分布式锁怎么实现？有什么问题？**
   → [08-Redis应用场景与常见问题](08-Redis应用场景与常见问题.md#三分布式锁高频考点)

5. **MySQL 索引失效的场景？**
   → [02-MySQL索引原理](02-MySQL索引原理.md#七索引失效场景必考)

6. **InnoDB 和 MyISAM 的区别？**
   → [01-MySQL基础与存储引擎](01-MySQL基础与存储引擎.md#三innodb-vs-myisam经典对比题)

7. **Redis 有哪些数据类型？底层实现？**
   → [05-Redis数据结构与底层实现](05-Redis数据结构与底层实现.md)

8. **如何保证缓存和数据库的一致性？**
   → [08-Redis应用场景与常见问题](08-Redis应用场景与常见问题.md#二缓存一致性)

9. **MySQL 慢查询怎么优化？**
   → [04-MySQL性能优化与SQL调优](04-MySQL性能优化与SQL调优.md)

10. **RDB 和 AOF 的区别？**
    → [06-Redis持久化机制](06-Redis持久化机制.md#五rdb-vs-aof-对比经典面试题)

---

## 知识关联图

```
数据库知识体系
│
├── MySQL
│   ├── 架构与存储引擎 ──── InnoDB 核心特性
│   │   ├── redo log / binlog       ←──→ 主从复制
│   │   └── Buffer Pool / COW       ←──→ Redis BGSAVE 原理
│   │
│   ├── 索引原理 ──────────── SQL 调优
│   │   ├── B+Tree / 聚簇索引       ←──→ 对比 Redis SkipList
│   │   ├── 联合索引 / 覆盖索引     ←──→ EXPLAIN 分析
│   │   └── 索引失效场景            ←──→ 慢查询定位
│   │
│   ├── 事务与锁 ──────────── Spring 事务管理
│   │   ├── ACID / 隔离级别         ←──→ @Transactional
│   │   ├── MVCC (ReadView)         ←──→ RC vs RR 区别
│   │   └── 行锁 / 间隙锁 / 死锁   ←──→ 并发性能优化
│   │
│   └── 架构扩展
│       ├── 分库分表 → 分布式事务 → Seata
│       └── 读写分离 → 主从延迟
│
├── Redis
│   ├── 数据结构 ──────── 应用场景
│   │   ├── String / Hash / List     ←──→ 缓存 / 计数器 / 队列
│   │   └── Set / ZSet               ←──→ 社交 / 排行榜
│   │
│   ├── 持久化 ────────── 高可用
│   │   ├── RDB + AOF                ←──→ 主从复制 (RDB 全量同步)
│   │   └── 混合持久化               ←──→ Sentinel / Cluster
│   │
│   └── 应用层问题
│       ├── 穿透 / 击穿 / 雪崩       ←──→ 布隆过滤器 / 互斥锁
│       ├── 缓存一致性               ←──→ MySQL binlog 同步
│       └── 分布式锁                 ←──→ Java 并发 / ZooKeeper
│
└── 通识
    ├── SQL vs NoSQL                 ←──→ 选型决策
    ├── CAP / BASE 理论              ←──→ 分布式系统
    └── 分布式事务                   ←──→ 微服务架构
```

---

## 与 Spring 知识的交叉考点

| 交叉点 | 数据库侧 | Spring 侧 |
|--------|---------|-----------|
| **事务** | MySQL 隔离级别、MVCC | @Transactional、传播行为、失效场景 |
| **缓存** | Redis 数据结构、淘汰策略 | @Cacheable、Spring Cache 抽象 |
| **连接池** | 连接池参数、最大连接数 | HikariCP 自动配置、DataSource |
| **分布式锁** | Redis SETNX + Lua | Redisson 集成、@Lock |
| **数据访问** | SQL 优化、索引设计 | MyBatis / JPA / Spring Data |
| **主从读写分离** | binlog 复制、主从延迟 | AbstractRoutingDataSource |

---

## 学习建议

1. **必须掌握**：MySQL 索引 + 事务 + Redis 缓存问题 + 分布式锁（几乎必考）
2. **深入理解**：MVCC 的 ReadView 机制、B+Tree 高度计算、Redis 跳表原理
3. **结合场景**：不要死记概念，用"如果线上出了 XX 问题怎么排查"的思路去理解
4. **画图能力**：B+Tree、MVCC 版本链、主从复制流程、Cluster 分片 — 能画出来就能讲清楚
5. **关联 Spring**：事务隔离级别 → @Transactional → MySQL MVCC，形成完整链路
