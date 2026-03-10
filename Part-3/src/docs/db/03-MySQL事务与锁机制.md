# MySQL 事务与锁机制

> 面试高频：ACID、四种隔离级别、MVCC 实现原理、行锁 / 间隙锁 / 临键锁、死锁分析。

---

## 一、事务的 ACID 特性

| 特性 | 全称 | 含义 | 实现手段 |
|------|------|------|---------|
| **A** | Atomicity（原子性） | 事务中的操作要么全部完成，要么全部回滚 | **undo log** |
| **C** | Consistency（一致性） | 事务前后数据满足完整性约束 | 由 A + I + D 共同保证 |
| **I** | Isolation（隔离性） | 并发事务之间互不干扰 | **MVCC + 锁** |
| **D** | Durability（持久性） | 事务提交后数据不丢失 | **redo log** |

> **面试技巧**：不要只背 ACID 的定义，要说出每个特性的**实现机制**。

---

## 二、并发事务问题

| 问题 | 描述 | 示例 |
|------|------|------|
| **脏读** | 读到其他事务**未提交**的数据 | 事务 A 修改数据但未提交，事务 B 读到修改后的值，A 回滚后 B 的数据就是脏的 |
| **不可重复读** | 同一事务内两次读取**同一行**结果不同 | 事务 A 两次读取 id=1 的 name，中间事务 B 修改了 name 并提交 |
| **幻读** | 同一事务内两次查询，**行数**不同 | 事务 A 两次 COUNT(*)，中间事务 B 插入了新行并提交 |

**不可重复读 vs 幻读**：
- 不可重复读关注的是**同一行数据被修改**（UPDATE）
- 幻读关注的是**数据行数变化**（INSERT / DELETE）

---

## 三、四种隔离级别

| 隔离级别 | 脏读 | 不可重复读 | 幻读 | 性能 |
|----------|:----:|:--------:|:----:|------|
| **READ UNCOMMITTED**（读未提交） | ✅ | ✅ | ✅ | 最高 |
| **READ COMMITTED**（读已提交） | ❌ | ✅ | ✅ | 高 |
| **REPEATABLE READ**（可重复读）| ❌ | ❌ | ⚠️ 大部分解决 | 中 |
| **SERIALIZABLE**（串行化） | ❌ | ❌ | ❌ | 最低 |

- MySQL InnoDB **默认隔离级别**：`REPEATABLE READ`
- Oracle / SQL Server **默认隔离级别**：`READ COMMITTED`
- InnoDB 在 RR 级别下通过 **MVCC + Next-Key Lock** 在很大程度上解决了幻读

> ✅ = 可能发生   ❌ = 不会发生

```sql
-- 查看当前隔离级别
SELECT @@transaction_isolation;

-- 设置隔离级别
SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
```

---

## 四、MVCC 多版本并发控制（核心考点）

### 4.1 MVCC 是什么？

MVCC (Multi-Version Concurrency Control) 使得**读操作不加锁**，通过维护数据的多个版本来实现并发事务的隔离性。

核心思想：读操作读取某个**快照版本**的数据，写操作创建新版本。

### 4.2 实现机制

MVCC 依赖三个核心组件：

#### 隐藏列

InnoDB 为每行数据添加的隐藏列：

| 隐藏列 | 大小 | 作用 |
|--------|------|------|
| `DB_TRX_ID` | 6B | 最近修改该行的事务 ID |
| `DB_ROLL_PTR` | 7B | 回滚指针，指向 undo log 中该行的上一个版本 |
| `DB_ROW_ID` | 6B | 隐藏自增 ID（没有主键时使用） |

#### undo log 版本链

```
当前数据行:
┌──────────────────────────────────────┐
│ name='李四' │ trx_id=300 │ roll_ptr ──┐
└──────────────────────────────────────┘ │
                                         ↓
                               ┌──────────────────────────────────┐
                               │ name='张三' │ trx_id=200 │ roll_ptr ──┐
                               └──────────────────────────────────┘    │
                                                                       ↓
                                                            ┌──────────────────────────────┐
                                                            │ name='王五' │ trx_id=100 │ NULL │
                                                            └──────────────────────────────┘
```

每次修改都会在 undo log 中保留旧版本，通过 roll_ptr 串成**版本链**。

#### ReadView（读视图）

ReadView 包含四个关键字段：

| 字段 | 含义 |
|------|------|
| `m_ids` | 创建 ReadView 时当前所有**活跃（未提交）**事务的 ID 列表 |
| `min_trx_id` | m_ids 中的最小值 |
| `max_trx_id` | 系统应分配给下一个事务的 ID（当前最大事务 ID + 1） |
| `creator_trx_id` | 创建该 ReadView 的事务 ID |

#### 可见性判断规则

对于版本链中的某一行（trx_id）：

```
1. trx_id == creator_trx_id      → ✅ 自己修改的，可见
2. trx_id < min_trx_id           → ✅ 事务已在 ReadView 创建前提交，可见
3. trx_id >= max_trx_id          → ❌ 事务在 ReadView 创建后才开始，不可见
4. min_trx_id <= trx_id < max_trx_id:
   - trx_id NOT IN m_ids         → ✅ 事务已提交，可见
   - trx_id IN m_ids             → ❌ 事务未提交，不可见
```

如果当前版本不可见，则顺着版本链往前找，直到找到一个可见的版本。

### 4.3 RC vs RR 的 ReadView 区别

| 隔离级别 | ReadView 创建时机 | 效果 |
|----------|-------------------|------|
| **RC** (读已提交) | 每次 SELECT 都创建新的 ReadView | 每次读都能看到最新已提交的数据 → 不可重复读 |
| **RR** (可重复读) | 事务第一次 SELECT 时创建，之后复用 | 整个事务看到的都是同一个快照 → 可重复读 |

> **面试一句话**：RC 和 RR 的本质区别就是 ReadView 的创建时机不同。

### 4.4 MVCC 能完全解决幻读吗？

**不能完全解决**。MVCC 解决的是**快照读**的幻读，但对**当前读**无法解决：

```sql
-- 事务 A (RR 级别)
BEGIN;
SELECT * FROM user WHERE age > 20;   -- 快照读，返回 2 行

-- 事务 B 插入一行 age=25 并提交

SELECT * FROM user WHERE age > 20;   -- 快照读，仍返回 2 行 ✅ 无幻读

UPDATE user SET name='test' WHERE age > 20;  -- 当前读！会更新 3 行（包括 B 插入的）
SELECT * FROM user WHERE age > 20;   -- 这次返回 3 行 ❌ 幻读出现了
```

要完全解决幻读，需要配合 **Next-Key Lock**（参见下方锁机制部分）。

---

## 五、锁机制

### 5.1 锁的分类全景

```
MySQL 锁
├── 按粒度
│   ├── 全局锁（FTWRL）
│   ├── 表级锁
│   │   ├── 表锁（LOCK TABLES）
│   │   ├── 元数据锁（MDL）
│   │   └── 意向锁（IS / IX）
│   └── 行级锁（InnoDB 特有）
│       ├── 记录锁（Record Lock）
│       ├── 间隙锁（Gap Lock）
│       └── 临键锁（Next-Key Lock）
│
├── 按模式
│   ├── 共享锁（S Lock / 读锁）
│   └── 排他锁（X Lock / 写锁）
│
└── 按意图
    ├── 乐观锁（版本号 / CAS）
    └── 悲观锁（SELECT ... FOR UPDATE）
```

### 5.2 行级锁详解（InnoDB 核心）

| 锁类型 | 锁定范围 | 作用 |
|--------|---------|------|
| **Record Lock（记录锁）** | 锁定索引中的一条记录 | 防止其他事务修改或删除该行 |
| **Gap Lock（间隙锁）** | 锁定索引记录之间的间隙（不包含记录本身） | 防止其他事务在间隙中插入新行 → 解决幻读 |
| **Next-Key Lock（临键锁）** | Record Lock + Gap Lock（左开右闭区间） | InnoDB 默认行锁类型，解决幻读 |

```
假设索引中有记录：10, 20, 30

Record Lock: 锁定 10 / 20 / 30 中的某一个
Gap Lock:    锁定 (10,20) / (20,30) 等间隙
Next-Key Lock: 锁定 (10,20] / (20,30] 等左开右闭区间
```

### 5.3 加锁规则（RR 级别下）

两个核心原则：
1. 加锁的基本单位是 **Next-Key Lock**
2. 查询过程中访问到的索引都会加锁

**等值查询加锁优化**：
- 命中唯一索引：Next-Key Lock 退化为 **Record Lock**（只锁记录）
- 未命中记录：Next-Key Lock 退化为 **Gap Lock**（只锁间隙）
- 命中非唯一索引：Next-Key Lock + 间隙锁（锁住等值和前后间隙）

**范围查询**：
- 在范围内的索引记录上加 Next-Key Lock

### 5.4 意向锁 (Intention Lock)

| 意向锁 | 含义 | 兼容性 |
|--------|------|--------|
| **IS**（意向共享锁） | 事务打算给行加 S 锁 | 与表级 S 锁兼容，与表级 X 锁互斥 |
| **IX**（意向排他锁） | 事务打算给行加 X 锁 | 与表级 S/X 锁都互斥 |

意向锁的目的：快速判断表中是否有行被锁定，避免逐行检查。

---

## 六、死锁

### 6.1 死锁产生的条件

1. **互斥**：资源同一时刻只能被一个事务持有
2. **占有并等待**：持有资源的同时等待其他资源
3. **不可剥夺**：已获取的资源不能被强行释放
4. **循环等待**：事务之间形成环形等待链

### 6.2 死锁示例

```sql
-- 事务 A                        -- 事务 B
BEGIN;                           BEGIN;
UPDATE t SET v=1 WHERE id=1;     UPDATE t SET v=2 WHERE id=2;
-- 持有 id=1 的 X 锁              -- 持有 id=2 的 X 锁

UPDATE t SET v=1 WHERE id=2;     UPDATE t SET v=2 WHERE id=1;
-- 等待 id=2 的 X 锁 ← 阻塞       -- 等待 id=1 的 X 锁 ← 死锁！
```

### 6.3 InnoDB 的死锁处理

1. **等待超时**：`innodb_lock_wait_timeout` 默认 50 秒
2. **死锁检测**：`innodb_deadlock_detect` 默认开启
   - 检测到死锁后，回滚持有锁最少的事务（代价最小）

### 6.4 避免死锁的方法

1. 按**固定顺序**访问资源（比如按 id 升序）
2. 事务尽量**短小**，减少锁持有时间
3. 合理使用索引，避免行锁升级为表锁
4. 使用 `SELECT ... FOR UPDATE` 时只锁需要的行

```sql
-- 查看最近的死锁信息
SHOW ENGINE INNODB STATUS;
```

---

## 七、乐观锁 vs 悲观锁

| 对比项 | 乐观锁 | 悲观锁 |
|--------|--------|--------|
| **实现方式** | 版本号/时间戳（应用层） | SELECT ... FOR UPDATE / LOCK IN SHARE MODE |
| **加锁时机** | 提交时检查冲突 | 读取时就加锁 |
| **适用场景** | 读多写少，冲突概率低 | 写多冲突频繁 |
| **性能** | 无锁竞争开销 | 有锁等待开销 |

```sql
-- 乐观锁实现
UPDATE product SET stock = stock - 1, version = version + 1
WHERE id = 1 AND version = 3;
-- 如果 affected_rows = 0，说明数据已被修改，需要重试

-- 悲观锁实现
BEGIN;
SELECT * FROM product WHERE id = 1 FOR UPDATE;  -- 加排他锁
UPDATE product SET stock = stock - 1 WHERE id = 1;
COMMIT;
```

---

## 八、面试真题

### Q1：MySQL 默认隔离级别是什么？为什么不用 RC？

**回答要点**：
- 默认是 RR（可重复读）
- 历史原因：MySQL 早期的 Statement 格式 binlog 在 RC 下主从复制不安全
- RR 配合 Next-Key Lock 可以解决大部分幻读问题
- 但很多互联网公司实际会改为 RC（如阿里），因为 RC 并发性能更好，且使用 Row 格式 binlog 不存在复制问题

### Q2：MVCC 是怎么实现的？

按照第四节的三个组件（隐藏列 + undo log 版本链 + ReadView）回答即可。

### Q3：InnoDB 行锁是加在什么上面的？

**回答**：InnoDB 行锁是加在**索引**上的。如果查询没有使用索引，则会扫描全表，锁会加在聚簇索引的每一行上，**效果等同于表锁**。所以合理建索引对锁性能至关重要。

### Q4：如何解决幻读？

**回答**：
1. 快照读（普通 SELECT）：MVCC 的 ReadView 机制保证同一事务看到一致的快照
2. 当前读（SELECT FOR UPDATE / INSERT / UPDATE / DELETE）：通过 Next-Key Lock 锁住记录和间隙，阻止其他事务插入新行

---

## 九、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [索引原理](02-MySQL索引原理.md) | 行锁加在索引上，无索引退化为表锁 |
| → [性能优化](04-MySQL性能优化与SQL调优.md) | 锁等待是性能瓶颈的重要来源 |
| → [Spring 事务管理](../spring/05-事务管理.md) | Spring 隔离级别配置最终映射到 MySQL 隔离级别 |
| → [Redis 分布式锁](08-Redis应用场景与常见问题.md) | 单机锁 vs 分布式锁的选型 |
