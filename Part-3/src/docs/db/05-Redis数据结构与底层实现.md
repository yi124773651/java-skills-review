# Redis 数据结构与底层实现

> 面试核心：五大数据类型、底层数据结构、编码方式转换、对象系统。

---

## 一、Redis 数据类型与底层结构全景

```
┌──────────────┬──────────────────────────────────────┐
│  数据类型     │          底层数据结构                  │
├──────────────┼──────────────────────────────────────┤
│  String      │  int / embstr(SDS) / raw(SDS)        │
│  List        │  listpack(7.0+) / quicklist          │
│  Hash        │  listpack / hashtable                │
│  Set         │  intset / hashtable                  │
│  Sorted Set  │  listpack / skiplist + hashtable     │
├──────────────┼──────────────────────────────────────┤
│  Stream      │  Radix Tree + listpack               │
│  Bitmap      │  String (位操作)                      │
│  HyperLogLog │  String (稀疏/稠密编码)               │
│  GEO         │  Sorted Set (GeoHash 编码)           │
└──────────────┴──────────────────────────────────────┘
```

---

## 二、底层数据结构详解

### 2.1 SDS (Simple Dynamic String)

Redis 不直接使用 C 语言的字符串，而是自己实现了 SDS：

```c
struct sdshdr {
    int len;      // 已使用的字节数
    int alloc;    // 分配的总字节数（不含头和 \0）
    char flags;   // 类型标记（sdshdr5/8/16/32/64）
    char buf[];   // 实际存储数据的字节数组
};
```

**SDS 相比 C 字符串的优势**：

| 特性 | C 字符串 | SDS |
|------|---------|-----|
| 获取长度 | O(N) 遍历 | O(1) 直接读 len |
| 缓冲区溢出 | 可能溢出 | 自动扩容 |
| 二进制安全 | 不安全（\0 截断） | 安全（用 len 判断结束） |
| 内存分配 | 每次修改都分配 | 空间预分配 + 惰性释放 |

**空间预分配策略**：
- len < 1MB：分配 2 × len + 1 的空间
- len >= 1MB：分配 len + 1MB + 1 的空间

### 2.2 双向链表 (LinkedList)

```
┌──────┐    ┌──────┐    ┌──────┐    ┌──────┐
│ head │───→│ node │───→│ node │───→│ tail │
│      │←───│      │←───│      │←───│      │
└──────┘    └──────┘    └──────┘    └──────┘
```

特点：双向、无环、带头尾指针、O(1) 获取长度。

> Redis 3.2 之后 List 底层不再直接使用链表，改用 **quicklist**。

### 2.3 压缩列表 (ziplist) → listpack (7.0+)

ziplist 是一种紧凑的连续内存结构，用于节省内存：

```
┌────────┬────────┬────────┬────────┬────────┬────────┐
│ zlbytes│ zltail │ zllen  │ entry1 │ entry2 │ zlend  │
└────────┴────────┴────────┴────────┴────────┴────────┘
```

**ziplist 的问题 — 连锁更新**：
- 每个 entry 中的 `prevlen` 记录前一个 entry 的长度
- 当前一个 entry 长度变化（< 254B → >= 254B），`prevlen` 从 1 字节变为 5 字节
- 可能引起后续所有 entry 的连锁扩展，最坏 O(N²)

**listpack** (Redis 7.0) 解决了这个问题：
- 去掉了 `prevlen`，每个 entry 只记录自己的长度
- 无连锁更新问题

### 2.4 哈希表 (hashtable)

```
┌──────────────────┐
│    dict           │
│  ┌──────────┐    │
│  │ht[0]     │────│──→ [bucket0] → entry → entry
│  │          │    │    [bucket1] → entry
│  │          │    │    [bucket2] → NULL
│  └──────────┘    │    ...
│  ┌──────────┐    │
│  │ht[1]     │────│──→ (rehash 时使用)
│  └──────────┘    │
│  rehashidx: -1   │
└──────────────────┘
```

**渐进式 rehash**（高频考点）：
1. 分配新哈希表 ht[1]（大小通常为 ht[0] 的两倍）
2. 每次 CRUD 操作时，将 ht[0] 中 rehashidx 位置的所有键值对迁移到 ht[1]
3. rehashidx++，直到 ht[0] 所有数据迁移完成
4. 用 ht[1] 替换 ht[0]

> 好处：避免一次性 rehash 导致服务阻塞（Redis 是单线程的）

**rehash 期间**：
- 新增操作只在 ht[1] 进行
- 查找/删除/更新在 ht[0] 和 ht[1] 中都查

### 2.5 跳表 (SkipList)

```
Level 4: head ──────────────────────────────────→ 50 ─────→ NULL
Level 3: head ──────────→ 20 ──────────────────→ 50 ─────→ NULL
Level 2: head ──→ 10 ──→ 20 ──────────→ 40 ──→ 50 ─────→ NULL
Level 1: head ──→ 10 ──→ 20 ──→ 30 ──→ 40 ──→ 50 ──→ 60 → NULL
```

**跳表特点**：
- 平均 O(logN) 查找、插入、删除
- 空间复杂度 O(N)
- 层级通过**随机函数**决定（每层概率 p=0.25，最高 64 层）
- 有序性天然支持范围查询

**面试常问：为什么 ZSet 用跳表不用红黑树/B+Tree？**
1. 跳表实现比红黑树**简单**得多，调试维护方便
2. 范围查询跳表只需从起点顺序遍历，红黑树需要中序遍历更复杂
3. 跳表通过调整概率 p 可灵活控制时间/空间平衡
4. 作者 antirez 原话："跳表更容易理解和实现"

### 2.6 整数集合 (intset)

```c
typedef struct intset {
    uint32_t encoding;  // 编码方式：int16/int32/int64
    uint32_t length;    // 元素个数
    int8_t contents[];  // 有序整数数组
};
```

**整数集合升级**：
- 当插入的整数类型大于当前编码时，自动升级（如 int16 → int32）
- 升级是不可逆的（不支持降级）
- 目的：节省内存

### 2.7 quicklist (Redis 3.2+)

List 的底层实现：**双向链表 + ziplist/listpack 的组合**。

```
quicklist:
┌──────┐   ┌──────┐   ┌──────┐
│ node │──→│ node │──→│ node │
│ziplist│←──│ziplist│←──│ziplist│
└──────┘   └──────┘   └──────┘
```

每个节点是一个 ziplist（7.0 后是 listpack），兼顾了链表的灵活性和 ziplist 的内存效率。

---

## 三、五大数据类型详解

### 3.1 String

```
编码方式：
- int:    整数值，直接存储在 ptr 字段中
- embstr: 短字符串(≤44字节)，RedisObject 和 SDS 连续分配
- raw:    长字符串(>44字节)，RedisObject 和 SDS 分开分配
```

**常用命令**：

| 命令 | 功能 | 时间复杂度 |
|------|------|-----------|
| `SET key value [EX seconds]` | 设置值 | O(1) |
| `GET key` | 获取值 | O(1) |
| `INCR key` | 原子自增 | O(1) |
| `SETNX key value` | 不存在时才设置（分布式锁基础） | O(1) |
| `MGET key1 key2 ...` | 批量获取 | O(N) |

**应用场景**：缓存、计数器、分布式锁、Session 共享。

### 3.2 List

```
编码方式（7.0+）：
- listpack: 元素少且小时
- quicklist: 默认
```

| 命令 | 功能 |
|------|------|
| `LPUSH / RPUSH` | 左/右端插入 |
| `LPOP / RPOP` | 左/右端弹出 |
| `LRANGE key start stop` | 获取范围元素 |
| `BRPOP key timeout` | 阻塞弹出 |

**应用场景**：消息队列、最新动态列表、时间线。

### 3.3 Hash

```
编码方式：
- listpack: 键值对少且短（field数 ≤ hash-max-listpack-entries, 且值 ≤ hash-max-listpack-value）
- hashtable: 超过阈值后转换
```

| 命令 | 功能 |
|------|------|
| `HSET key field value` | 设置字段 |
| `HGET key field` | 获取字段 |
| `HMSET / HMGET` | 批量设置/获取 |
| `HINCRBY key field increment` | 字段原子自增 |

**应用场景**：存储对象（如用户信息）、购物车。

### 3.4 Set

```
编码方式：
- intset:    全部为整数且元素数 ≤ set-max-intset-entries (默认 512)
- hashtable: 其他情况
```

| 命令 | 功能 |
|------|------|
| `SADD / SREM` | 添加/删除成员 |
| `SISMEMBER` | 判断成员是否存在 |
| `SINTER / SUNION / SDIFF` | 交集/并集/差集 |
| `SRANDMEMBER key count` | 随机获取成员 |

**应用场景**：标签、共同好友、抽奖。

### 3.5 Sorted Set (ZSet)

```
编码方式：
- listpack:  元素少且短
- skiplist + hashtable: 超过阈值后转换
  - skiplist: 支持范围查询和排序
  - hashtable: O(1) 获取指定成员的 score
```

| 命令 | 功能 |
|------|------|
| `ZADD key score member` | 添加成员 |
| `ZRANGE key start stop [WITHSCORES]` | 按 score 升序获取范围 |
| `ZRANGEBYSCORE key min max` | 按 score 范围获取 |
| `ZRANK key member` | 获取排名 |
| `ZINCRBY key increment member` | 增加 score |

**应用场景**：排行榜、延迟队列、带权重的队列。

> **面试要点**：ZSet 同时使用 skiplist 和 hashtable，是为了同时满足 O(logN) 范围查询和 O(1) 精确查找。

---

## 四、Redis 对象系统 (RedisObject)

```c
typedef struct redisObject {
    unsigned type:4;      // 数据类型（STRING/LIST/HASH/SET/ZSET）
    unsigned encoding:4;  // 编码方式
    unsigned lru:24;      // LRU 时间戳 / LFU 计数器
    int refcount;         // 引用计数（用于内存管理）
    void *ptr;            // 指向底层数据结构的指针
} robj;
```

### 编码转换条件

| 类型 | 初始编码 | 转换条件 | 目标编码 |
|------|---------|---------|---------|
| String | int | 非整数 / 长度 > 20 位 | embstr / raw |
| String | embstr | 任何修改操作 | raw |
| List | listpack | 元素数 > 128 或单个值 > 64B | quicklist |
| Hash | listpack | 字段数 > 128 或值长度 > 64B | hashtable |
| Set | intset | 非整数 或 元素数 > 512 | hashtable |
| ZSet | listpack | 元素数 > 128 或值长度 > 64B | skiplist |

> 以上阈值可通过配置修改（如 `hash-max-listpack-entries`）。

### 内存共享

Redis 在启动时预创建 **0~9999** 共 10000 个整数对象。当需要这些整数时直接引用，不重新分配内存。

---

## 五、面试真题

### Q1：Redis 有哪些数据类型？分别的底层实现是什么？

按照上面的全景表回答，重点说明 String(SDS)、List(quicklist)、Hash(hashtable)、Set(intset/hashtable)、ZSet(skiplist+hashtable)。

### Q2：为什么 Redis 用跳表不用红黑树？

见 2.5 节分析，重点从实现复杂度、范围查询效率、灵活性三个角度回答。

### Q3：Redis 的 Hash 什么时候从 ziplist 转为 hashtable？

当 Hash 中的字段数量超过 `hash-max-listpack-entries`（默认 128）或者任一字段/值的长度超过 `hash-max-listpack-value`（默认 64 字节）时转换。

### Q4：SDS 和 C 字符串有什么区别？

按照 2.1 节的对比表回答，强调 O(1) 获取长度、二进制安全、空间预分配。

---

## 六、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [Redis 持久化](06-Redis持久化机制.md) | 数据结构存储在内存中，需要持久化保障数据安全 |
| → [Redis 应用场景](08-Redis应用场景与常见问题.md) | 不同数据类型的典型应用场景 |
| → [MySQL 索引](02-MySQL索引原理.md) | B+Tree vs SkipList 的对比常在面试中出现 |
| → [Java HashMap](../../docs/README.md) | Redis hashtable 的渐进式 rehash vs Java HashMap 的一次性 rehash |
