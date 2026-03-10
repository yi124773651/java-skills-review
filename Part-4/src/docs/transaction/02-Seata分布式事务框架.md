# Seata 分布式事务框架

> Seata 是目前 Java 微服务领域最主流的分布式事务解决方案，面试中考察频率极高。本文从架构设计到四种事务模式逐一深入，配合流程图、对比表、面试题，帮助快速建立完整知识体系。

---

## 一、Seata 概述

### 1.1 Seata 是什么

**Seata（Simple Extensible Autonomous Transaction Architecture）** 是阿里巴巴开源的分布式事务解决方案，致力于提供高性能和简单易用的分布式事务服务。

- 前身为 **Fescar（Fast & Easy Commit And Rollback）**，2019 年更名为 Seata
- 项目地址：`https://github.com/seata/seata`
- 当前由 Apache 基金会孵化（Apache Seata）

### 1.2 设计理念

| 设计理念 | 说明 |
|----------|------|
| **对业务无侵入** | AT 模式下，业务代码无需编写任何补偿逻辑，只需加 `@GlobalTransactional` 注解 |
| **高性能** | 一阶段本地事务直接提交（不持有数据库锁），通过全局锁 + undo_log 实现回滚 |
| **多模式支持** | 提供 AT、TCC、SAGA、XA 四种模式，适配不同业务场景 |
| **可扩展** | 注册中心、配置中心、存储模式等均可插拔 |

### 1.3 版本演进简述

| 版本节点 | 关键特性 |
|----------|---------|
| Fescar 0.1 (2019.01) | 初始开源版本，仅支持 AT 模式 |
| Seata 0.5 (2019.05) | 更名 Seata，新增 TCC 模式支持 |
| Seata 1.0 (2020.01) | 首个正式 GA 版本，支持 SAGA 模式 |
| Seata 1.4 (2021) | 新增 XA 模式支持，四种模式齐全 |
| Seata 1.5.1+ (2022) | TCC 防悬挂/空回滚/幂等内置解决方案 |
| Seata 2.x (2023+) | 性能优化、Raft 集群模式、进入 Apache 孵化 |

---

## 二、Seata 核心架构

### 2.1 三大核心角色

Seata 的架构由三个核心角色组成：

#### TC — Transaction Coordinator（事务协调者）

- **职责**：维护全局事务和分支事务的状态，驱动全局事务提交或回滚
- **部署方式**：独立部署的 Server 端（seata-server）
- **核心能力**：
  - 接收 TM 的全局事务开启/提交/回滚请求
  - 管理所有分支事务的注册信息
  - 协调各 RM 进行分支提交或回滚
- **类比**：类似于 2PC 中的"协调者"角色

#### TM — Transaction Manager（事务管理器）

- **职责**：定义全局事务的边界，负责开启、提交或回滚全局事务
- **部署方式**：嵌入在业务应用中（Client 端）
- **核心能力**：
  - 向 TC 申请开启全局事务，获取全局事务 ID（XID）
  - 在业务逻辑执行完毕后，向 TC 发起全局提交或回滚
- **触发方式**：通过 `@GlobalTransactional` 注解标注在业务方法上

#### RM — Resource Manager（资源管理器）

- **职责**：管理分支事务处理的资源，向 TC 注册分支事务并上报状态
- **部署方式**：嵌入在业务应用中（Client 端）
- **核心能力**：
  - 拦截业务 SQL，生成 undo_log（AT 模式）
  - 向 TC 注册分支事务
  - 接收 TC 的提交/回滚指令，执行对应操作
- **对应**：每个参与分布式事务的微服务都内嵌一个 RM

### 2.2 三者交互关系

```
                    ┌────────────────────────────────┐
                    │     TC (Transaction Coordinator)│
                    │         seata-server             │
                    │   维护全局/分支事务状态            │
                    │   驱动全局提交或回滚              │
                    └───────┬──────────┬───────────────┘
                            │          │
            ① 开启全局事务   │          │ ③ 注册分支事务
            ⑤ 提交/回滚     │          │ ④ 上报分支状态
                            │          │ ⑥ 分支提交/回滚
                            │          │
                    ┌───────▼──┐  ┌────▼──────────────┐
                    │   TM     │  │       RM           │
                    │ 事务发起方│  │  事务参与方          │
                    │ (订单服务)│  │ (库存/账户/物流服务) │
                    └──────────┘  └────────────────────┘
                         │              ▲
                         │  ② RPC 调用   │
                         │  (携带 XID)   │
                         └──────────────┘
```

**交互流程总结**：

1. **TM** 向 **TC** 申请开启全局事务，TC 生成全局唯一的 **XID**
2. **TM** 发起 RPC 调用下游服务，XID 通过请求头/上下文自动传播
3. 下游服务的 **RM** 向 **TC** 注册分支事务，绑定到同一个 XID
4. **RM** 执行本地业务并上报分支事务状态给 **TC**
5. **TM** 根据业务执行结果，向 **TC** 发起全局提交或全局回滚
6. **TC** 协调所有 **RM** 执行分支提交或分支回滚

### 2.3 全局事务流程

#### @GlobalTransactional 注解

```java
@Service
public class OrderService {

    @Autowired
    private StorageService storageService;  // Feign 远程调用
    @Autowired
    private AccountService accountService;  // Feign 远程调用

    @GlobalTransactional(name = "create-order", timeoutMills = 60000, rollbackFor = Exception.class)
    public void createOrder(OrderDTO orderDTO) {
        // 1. 创建订单（本地事务）
        orderMapper.insert(orderDTO);

        // 2. 扣减库存（远程调用 → 库存服务）
        storageService.deduct(orderDTO.getProductId(), orderDTO.getCount());

        // 3. 扣减账户余额（远程调用 → 账户服务）
        accountService.debit(orderDTO.getUserId(), orderDTO.getMoney());
    }
}
```

> **面试口诀**：`@GlobalTransactional` 加在事务发起方（TM），参与方无需任何注解（AT 模式下）。

#### XID 全局事务 ID 传播机制

XID 是 Seata 全局事务的唯一标识，格式为 `ip:port:transactionId`，传播机制如下：

| 调用方式 | 传播方式 | 实现细节 |
|---------|---------|---------|
| Spring Cloud OpenFeign | HTTP Header | Seata 自动注册 `RequestInterceptor`，将 XID 放入请求头 `TX_XID` |
| Apache Dubbo | RPC Context | 通过 Dubbo Filter 将 XID 放入 `RpcContext.getContext()` |
| Spring Cloud Gateway | Header 透传 | 需要配置 Gateway Filter 手动传播 XID |
| RestTemplate | HTTP Header | 注册 `ClientHttpRequestInterceptor` 自动传播 |

```
订单服务 (TM)                    库存服务 (RM)                   账户服务 (RM)
     │                               │                               │
     │  ① TC 返回 XID: 192.168.1.1:8091:123456789                    │
     │                               │                               │
     │  ② Feign 调用 (Header: TX_XID=192.168.1.1:8091:123456789)     │
     │──────────────────────────────►│                               │
     │                               │  ③ RM 解析 XID，注册分支事务    │
     │                               │                               │
     │  ④ Feign 调用 (Header: TX_XID=192.168.1.1:8091:123456789)     │
     │──────────────────────────────────────────────────────────────►│
     │                               │  ⑤ RM 解析 XID，注册分支事务    │
```

#### 完整流程（时序）

```
TM (订单服务)          TC (seata-server)         RM1 (库存服务)          RM2 (账户服务)
     │                       │                       │                       │
     │ ① GlobalBegin         │                       │                       │
     │──────────────────────►│                       │                       │
     │       XID=xxx         │                       │                       │
     │◄──────────────────────│                       │                       │
     │                       │                       │                       │
     │ ② RPC 调用(携带XID)    │                       │                       │
     │──────────────────────────────────────────────►│                       │
     │                       │ ③ BranchRegister      │                       │
     │                       │◄──────────────────────│                       │
     │                       │   branchId=001        │                       │
     │                       │──────────────────────►│                       │
     │                       │                       │ 执行本地事务 + undo_log │
     │                       │ ④ BranchReport(成功)   │                       │
     │                       │◄──────────────────────│                       │
     │ 调用返回               │                       │                       │
     │◄─────────────────────────────────────────────│                       │
     │                       │                       │                       │
     │ ⑤ RPC 调用(携带XID)    │                       │                       │
     │─────────────────────────────────────────────────────────────────────►│
     │                       │ ⑥ BranchRegister      │                       │
     │                       │◄─────────────────────────────────────────────│
     │                       │   branchId=002        │                       │
     │                       │─────────────────────────────────────────────►│
     │                       │                       │  执行本地事务 + undo_log│
     │                       │ ⑦ BranchReport(成功)   │                       │
     │                       │◄─────────────────────────────────────────────│
     │ 调用返回               │                       │                       │
     │◄────────────────────────────────────────────────────────────────────│
     │                       │                       │                       │
     │ ⑧ GlobalCommit        │                       │                       │
     │──────────────────────►│                       │                       │
     │                       │ ⑨ BranchCommit        │                       │
     │                       │──────────────────────►│                       │
     │                       │──────────────────────────────────────────────►│
     │                       │                       │ 异步删除 undo_log      │
     │  提交成功              │                       │                       │
     │◄──────────────────────│                       │                       │
```

---

## 三、AT 模式（重点）

AT（Automatic Transaction）模式是 Seata 最核心、使用最广泛的模式，也是面试考察频率最高的知识点。

### 3.1 AT 模式原理

AT 模式的核心思想：**一阶段直接提交本地事务，释放数据库连接和锁资源；二阶段通过 undo_log 实现异步提交或反向补偿回滚**。

#### 一阶段：业务执行 + 本地提交

```
拦截 SQL
   │
   ▼
解析 SQL（得到表名、条件、更新字段等）
   │
   ▼
查询前镜像（beforeImage）
   │  ── SELECT * FROM product WHERE id = 1
   │  ── 得到：{id:1, name:"手机", count:100}
   ▼
执行业务 SQL
   │  ── UPDATE product SET count = count - 10 WHERE id = 1
   ▼
查询后镜像（afterImage）
   │  ── SELECT * FROM product WHERE id = 1
   │  ── 得到：{id:1, name:"手机", count:90}
   ▼
生成 undo_log 记录
   │  ── 包含 beforeImage + afterImage + SQL 信息
   ▼
向 TC 注册分支事务，申请全局锁
   │  ── lock_key = "product:1"
   ▼
将 业务 SQL + undo_log INSERT 放入同一个本地事务中提交
   │  ── 保证原子性：业务数据变更与 undo_log 同时成功或同时失败
   ▼
上报分支事务状态给 TC
```

**关键点**：

- 前镜像 + 后镜像：为二阶段回滚提供数据基础
- 业务 SQL 与 undo_log 在**同一个本地事务**中提交，保证原子性
- 一阶段提交后**立即释放本地锁和连接**，不会长时间占用数据库资源

#### 二阶段：提交

当全局事务决定提交时，二阶段的操作非常轻量：

```
TC 通知 RM 进行分支提交
   │
   ▼
异步删除 undo_log 记录
   │  ── 因为数据已经在一阶段正确写入，undo_log 不再需要
   │  ── 采用批量异步删除，性能极高
   ▼
完成
```

> **为什么二阶段提交如此快？** 因为一阶段已经把数据写到了数据库，二阶段只需要清理 undo_log，无需再操作业务数据。

#### 二阶段：回滚

当全局事务决定回滚时：

```
TC 通知 RM 进行分支回滚
   │
   ▼
RM 查找对应的 undo_log
   │
   ▼
数据校验：比较 afterImage 与当前数据库记录
   │
   ├── 一致 → 根据 beforeImage 生成反向 SQL 进行回滚
   │          UPDATE product SET count = 100 WHERE id = 1
   │
   └── 不一致 → 说明数据被其他事务修改（脏写），需要告警人工介入
   │
   ▼
删除 undo_log 记录
   │
   ▼
上报回滚状态给 TC
```

**反向补偿 SQL 生成规则**：

| 原始 SQL 类型 | 反向补偿 SQL |
|-------------|-------------|
| INSERT | DELETE（根据主键删除插入的记录） |
| DELETE | INSERT（根据 beforeImage 重新插入） |
| UPDATE | UPDATE（用 beforeImage 的值覆盖当前值） |

### 3.2 全局锁机制

#### 全局锁的作用：防止脏写

在 AT 模式中，一阶段本地事务直接提交，这意味着**本地数据库锁已被释放**。如果此时另一个全局事务修改了同一条数据，当第一个全局事务需要回滚时就会出现**脏写**问题。

全局锁的引入就是为了解决这个问题。

**全局锁的本质**：TC 维护的一张逻辑锁表，以 `表名:主键值` 为 key，记录哪个全局事务持有该数据行的锁。

```
lock_table (TC 端维护)
┌──────────────┬───────────────┬──────────┬───────────────────┐
│ row_key      │ xid           │ branch_id│ table_name        │
├──────────────┼───────────────┼──────────┼───────────────────┤
│ product:1    │ 192.168.1.1:…│ 001      │ product           │
│ account:100  │ 192.168.1.1:…│ 002      │ account           │
└──────────────┴───────────────┴──────────┴───────────────────┘
```

#### 全局锁 vs 本地锁

| 对比维度 | 全局锁 | 本地锁（数据库锁） |
|---------|--------|-----------------|
| 管理方 | TC（seata-server） | 数据库引擎（如 InnoDB） |
| 粒度 | 行级（表名 + 主键） | 行级 / 表级 |
| 持有时间 | 整个全局事务生命周期 | 仅在本地事务执行期间 |
| 作用 | 防止不同全局事务间的脏写 | 防止同一数据库内并发修改冲突 |
| 释放时机 | 全局事务提交/回滚后释放 | 本地事务 commit/rollback 后释放 |

#### 写隔离

**写隔离实现原理**：

```
全局事务 TX1                         全局事务 TX2
     │                                   │
     │ 一阶段：                            │
     │ 1. 获取本地锁 ✓                     │
     │ 2. 执行业务 SQL                     │
     │ 3. 向 TC 申请全局锁 ✓               │
     │ 4. 提交本地事务，释放本地锁           │
     │                                   │ 一阶段：
     │                                   │ 1. 获取本地锁 ✓
     │                                   │ 2. 执行业务 SQL
     │                                   │ 3. 向 TC 申请全局锁 ✗（被 TX1 持有）
     │                                   │ 4. 重试等待...
     │ 二阶段：全局提交                     │
     │ → TC 释放全局锁                     │
     │                                   │ 3. 向 TC 申请全局锁 ✓（重试成功）
     │                                   │ 4. 提交本地事务
```

**关键点**：

- RM 在一阶段提交前，必须先拿到**全局锁**
- 如果拿不到全局锁，本地事务不会提交，而是**重试等待**（默认重试 30 次，间隔 10ms）
- 重试超时后抛出 `GlobalLockConflictException`，本地事务回滚

#### 读隔离

AT 模式默认的全局隔离级别是 **读未提交（Read Uncommitted）**。

- 一阶段本地事务已经提交，数据库中已经是新值
- 其他**非 Seata 事务**能直接读到未全局提交的数据（脏读）

如果需要**读已提交（Read Committed）** 级别，可以使用 `@GlobalLock + SELECT ... FOR UPDATE`：

```java
@GlobalLock
@Transactional
public Product selectForUpdate(Long id) {
    // SELECT ... FOR UPDATE 会先检查全局锁
    // 如果该行被其他全局事务锁定，则等待
    return productMapper.selectByIdForUpdate(id);
}
```

> **面试要点**：AT 模式默认读未提交，可以通过 `@GlobalLock + SELECT FOR UPDATE` 升级到读已提交，但会有性能损耗。

### 3.3 undo_log 表结构

每个参与 AT 模式的数据库都需要创建 `undo_log` 表：

```sql
CREATE TABLE `undo_log` (
    `branch_id`     BIGINT       NOT NULL COMMENT '分支事务ID',
    `xid`           VARCHAR(128) NOT NULL COMMENT '全局事务ID',
    `context`       VARCHAR(128) NOT NULL COMMENT '上下文（如序列化方式）',
    `rollback_info` LONGBLOB     NOT NULL COMMENT '回滚信息（beforeImage + afterImage）',
    `log_status`    INT(11)      NOT NULL COMMENT '状态：0-正常，1-全局已完成',
    `log_created`   DATETIME(6)  NOT NULL COMMENT '创建时间',
    `log_modified`  DATETIME(6)  NOT NULL COMMENT '修改时间',
    UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`)
) ENGINE = InnoDB COMMENT = 'AT模式 undo_log 表';
```

**rollback_info 字段内容示例**（JSON 格式）：

```json
{
  "branchId": 641789253,
  "sqlType": "UPDATE",
  "undoItems": [
    {
      "afterImage": {
        "rows": [{"fields": [{"name": "id", "value": 1}, {"name": "count", "value": 90}]}],
        "tableMeta": {"tableName": "product"}
      },
      "beforeImage": {
        "rows": [{"fields": [{"name": "id", "value": 1}, {"name": "count", "value": 100}]}],
        "tableMeta": {"tableName": "product"}
      }
    }
  ],
  "xid": "192.168.1.1:8091:641789253"
}
```

### 3.4 AT 模式优缺点

| 维度 | 说明 |
|------|------|
| **优点** | |
| 无侵入性 | 业务代码零改动，只需加 `@GlobalTransactional` 注解 |
| 高性能 | 一阶段直接提交本地事务，不持有数据库锁（仅持有全局锁） |
| 使用简单 | 框架自动生成 undo_log，自动回滚，开发成本极低 |
| **缺点** | |
| 隔离性较弱 | 默认读未提交，存在脏读风险 |
| 全局锁竞争 | 高并发场景下全局锁可能成为瓶颈 |
| 仅支持关系型数据库 | 依赖 SQL 解析和 undo_log，不支持 NoSQL |
| afterImage 校验失败需人工介入 | 出现脏写时无法自动恢复 |

> **面试高频**：AT 模式最大的优势是"对业务无侵入 + 高性能"，最大的局限是"隔离性依赖全局锁，且只支持关系型数据库"。

---

## 四、TCC 模式

### 4.1 TCC 原理

TCC（Try-Confirm-Cancel）是一种侵入式的分布式事务模式，需要业务开发者手动编写三个阶段的逻辑：

```
                   ┌─────────────────────────────────────┐
                   │            TCC 三阶段                │
                   └─────────────────────────────────────┘
                                    │
            ┌───────────────────────┼───────────────────────┐
            │                       │                       │
            ▼                       ▼                       ▼
    ┌───────────────┐     ┌───────────────┐     ┌───────────────┐
    │   Try 阶段     │     │  Confirm 阶段  │     │  Cancel 阶段   │
    │   资源预留      │     │   确认提交     │     │   取消回滚     │
    │               │     │               │     │               │
    │ - 检查资源     │     │ - 使用预留资源  │     │ - 释放预留资源  │
    │ - 冻结/预扣   │     │ - 执行真正业务  │     │ - 恢复原始状态  │
    │ - 记录预留状态 │     │ - 不做检查     │     │ - 不做检查     │
    └───────────────┘     └───────────────┘     └───────────────┘
```

#### 业务代码示例

```java
// 定义 TCC 接口
@LocalTCC
public interface AccountTccAction {

    /**
     * Try 阶段：冻结金额
     */
    @TwoPhaseBusinessAction(name = "debit", commitMethod = "confirm", rollbackMethod = "cancel")
    boolean try_debit(BusinessActionContext context,
                      @BusinessActionContextParameter(paramName = "userId") Long userId,
                      @BusinessActionContextParameter(paramName = "money") BigDecimal money);

    /**
     * Confirm 阶段：扣减冻结金额
     */
    boolean confirm(BusinessActionContext context);

    /**
     * Cancel 阶段：解冻金额
     */
    boolean cancel(BusinessActionContext context);
}

// TCC 实现类
@Component
public class AccountTccActionImpl implements AccountTccAction {

    @Override
    @Transactional
    public boolean try_debit(BusinessActionContext context, Long userId, BigDecimal money) {
        // 检查余额是否充足
        Account account = accountMapper.selectById(userId);
        if (account.getBalance().compareTo(money) < 0) {
            throw new RuntimeException("余额不足");
        }
        // 冻结金额：balance 减少，frozen 增加
        accountMapper.freeze(userId, money);
        return true;
    }

    @Override
    @Transactional
    public boolean confirm(BusinessActionContext context) {
        Long userId = (Long) context.getActionContext("userId");
        BigDecimal money = (BigDecimal) context.getActionContext("money");
        // 确认：扣减冻结金额
        accountMapper.deductFrozen(userId, money);
        return true;
    }

    @Override
    @Transactional
    public boolean cancel(BusinessActionContext context) {
        Long userId = (Long) context.getActionContext("userId");
        BigDecimal money = (BigDecimal) context.getActionContext("money");
        // 取消：解冻金额，恢复 balance
        accountMapper.unfreeze(userId, money);
        return true;
    }
}
```

**账户表设计（支持 TCC）**：

```sql
CREATE TABLE `account` (
    `id`      BIGINT         NOT NULL PRIMARY KEY,
    `user_id` BIGINT         NOT NULL,
    `balance` DECIMAL(10, 2) NOT NULL COMMENT '可用余额',
    `frozen`  DECIMAL(10, 2) NOT NULL DEFAULT 0 COMMENT '冻结金额'
);
-- Try：  balance -= money, frozen += money
-- Confirm: frozen -= money
-- Cancel:  balance += money, frozen -= money
```

### 4.2 Seata TCC 与通用 TCC 的区别

| 对比维度 | 通用 TCC | Seata TCC |
|---------|---------|-----------|
| 框架支持 | 需要自行实现事务协调 | Seata TC 自动协调 Confirm/Cancel |
| 注解驱动 | 无 | `@TwoPhaseBusinessAction` 注解声明 |
| 上下文传递 | 需要自行管理 | `BusinessActionContext` 自动传递 |
| 异常处理 | 需要自行实现空回滚/幂等/防悬挂 | 1.5.1+ 版本内置解决方案 |
| XID 传播 | 需要自行实现 | 与 AT 模式共享 XID 传播机制 |

### 4.3 空回滚、幂等、悬挂的解决

TCC 模式存在三个经典异常场景：

#### 空回滚（Null Rollback）

**问题**：Try 阶段未执行（如超时或网络异常），但 TC 仍然触发了 Cancel 操作。

```
TM              RM
 │  Try 调用     │
 │──────────×   │  ← 网络超时，Try 未到达 RM
 │              │
 │  超时回滚     │
 │  Cancel 调用  │
 │─────────────►│  ← Cancel 执行了，但 Try 从未执行
 │              │     此时 Cancel 不应该做任何回滚操作
```

**解决方案**：Cancel 执行前检查 Try 是否执行过。若 Try 未执行，Cancel 直接返回成功。

#### 幂等（Idempotency）

**问题**：TC 可能因为网络重试等原因，多次调用 Confirm 或 Cancel。

**解决方案**：Confirm 和 Cancel 必须支持幂等，重复调用返回相同结果。

#### 悬挂（Suspend）

**问题**：Cancel 比 Try 先执行。当 Try 请求因网络延迟晚到时，如果 Try 正常执行，会导致资源被永久锁定。

```
TM              RM
 │  Try 调用     │
 │──────────→   │  ← 网络严重延迟
 │              │
 │  超时回滚     │
 │  Cancel 调用  │
 │─────────────►│  ← Cancel 先到达，执行空回滚
 │              │
 │              │  ← 延迟的 Try 终于到达
 │              │     如果此时 Try 正常执行了资源预留
 │              │     那这些预留资源将永远无法释放！（悬挂）
```

**解决方案**：Try 执行前检查 Cancel 是否已经执行过。若 Cancel 已执行，Try 直接返回失败。

#### Seata 1.5.1+ 内置解决方案

Seata 1.5.1+ 通过 `tcc_fence_log` 表自动处理上述三个问题：

```sql
CREATE TABLE `tcc_fence_log` (
    `xid`           VARCHAR(128)  NOT NULL COMMENT '全局事务ID',
    `branch_id`     BIGINT        NOT NULL COMMENT '分支事务ID',
    `action_name`   VARCHAR(64)   NOT NULL COMMENT 'TCC 接口名',
    `status`        TINYINT       NOT NULL COMMENT '状态：tried/committed/rollbacked/suspended',
    `gmt_create`    DATETIME(3)   NOT NULL,
    `gmt_modified`  DATETIME(3)   NOT NULL,
    PRIMARY KEY (`xid`, `branch_id`)
);
```

**工作机制**：

| 场景 | fence_log 状态流转 | 行为 |
|------|-------------------|------|
| 正常流程 | `tried → committed` | Try 写入 tried，Confirm 更新为 committed |
| 正常回滚 | `tried → rollbacked` | Try 写入 tried，Cancel 更新为 rollbacked |
| 空回滚 | `→ suspended` | Cancel 发现无 tried 记录，插入 suspended，直接返回 |
| 悬挂防护 | 发现 suspended | Try 发现已有 suspended 记录，直接返回失败 |
| 幂等 | 检查终态 | Confirm/Cancel 发现已是终态（committed/rollbacked），直接返回成功 |

使用方式（开启 fence）：

```java
@TwoPhaseBusinessAction(name = "debit", commitMethod = "confirm", rollbackMethod = "cancel",
                         useTCCFence = true)  // 开启 TCC Fence
boolean try_debit(BusinessActionContext context, ...);
```

### 4.4 TCC 模式优缺点

| 维度 | 说明 |
|------|------|
| **优点** | |
| 高性能 | Try 阶段不涉及全局锁，性能优于 AT 模式 |
| 强隔离性 | 资源预留机制天然实现了隔离（冻结字段） |
| 不依赖数据库 | 可以操作 NoSQL、甚至非数据库资源（如文件、第三方接口） |
| **缺点** | |
| 业务侵入性强 | 需要开发者手动编写 Try/Confirm/Cancel 三个方法 |
| 开发成本高 | 需要考虑空回滚、幂等、悬挂等异常场景 |
| 数据库设计受限 | 通常需要增加"冻结"字段来支持资源预留 |

---

## 五、SAGA 模式

### 5.1 状态机引擎

Seata SAGA 模式基于**状态机引擎**实现，通过 JSON 文件定义业务流程，每个节点对应一个正向服务和一个补偿服务。

#### JSON 状态机定义示例

```json
{
  "Name": "createOrderSaga",
  "Comment": "创建订单 SAGA 流程",
  "StartState": "CreateOrder",
  "States": {
    "CreateOrder": {
      "Type": "ServiceTask",
      "ServiceName": "orderService",
      "ServiceMethod": "create",
      "CompensateState": "CompensateCreateOrder",
      "Next": "DeductStorage"
    },
    "CompensateCreateOrder": {
      "Type": "ServiceTask",
      "ServiceName": "orderService",
      "ServiceMethod": "compensateCreate"
    },
    "DeductStorage": {
      "Type": "ServiceTask",
      "ServiceName": "storageService",
      "ServiceMethod": "deduct",
      "CompensateState": "CompensateDeductStorage",
      "Next": "DeductAccount"
    },
    "CompensateDeductStorage": {
      "Type": "ServiceTask",
      "ServiceName": "storageService",
      "ServiceMethod": "compensateDeduct"
    },
    "DeductAccount": {
      "Type": "ServiceTask",
      "ServiceName": "accountService",
      "ServiceMethod": "debit",
      "CompensateState": "CompensateDeductAccount",
      "Next": "Succeed"
    },
    "CompensateDeductAccount": {
      "Type": "ServiceTask",
      "ServiceName": "accountService",
      "ServiceMethod": "compensateDebit"
    },
    "Succeed": {
      "Type": "Succeed"
    }
  }
}
```

#### 正向服务和补偿服务

```
正向执行流程：
CreateOrder ──► DeductStorage ──► DeductAccount ──► Succeed ✓

如果 DeductAccount 失败，反向补偿：
CompensateDeductAccount ◄── CompensateDeductStorage ◄── CompensateCreateOrder
```

**状态机引擎的核心能力**：

- **正向重试**：某个节点失败后可以自动重试
- **反向补偿**：按照执行的反序逐一调用补偿服务
- **状态持久化**：执行状态持久化到数据库，支持宕机恢复
- **可视化**：可以在 Seata 控制台查看状态机执行流程图

### 5.2 适用场景

| 适用场景 | 说明 |
|---------|------|
| 长事务 | 业务流程执行时间长（分钟级甚至小时级） |
| 多参与方 | 涉及很多微服务，流程编排复杂 |
| 遗留系统集成 | 参与方可能是老系统，无法改造为 AT 或 TCC |
| 不支持 ACID 的数据库 | 参与方使用 NoSQL 或第三方系统 |

**典型业务场景**：

- 保险理赔流程（报案 → 审核 → 定损 → 理赔 → 通知）
- 旅行预订（订机票 → 订酒店 → 订租车 → 确认行程）
- 金融转账（跨行跨系统的长链路操作）

### 5.3 SAGA 模式优缺点

| 维度 | 说明 |
|------|------|
| **优点** | |
| 适合长事务 | 一阶段直接提交，不持有锁，适合长链路流程 |
| 灵活编排 | JSON 定义流程，支持分支、条件、重试等 |
| 对旧系统友好 | 只需提供正向服务和补偿服务接口即可 |
| **缺点** | |
| 无隔离性 | 没有全局锁和资源预留，中间状态对外可见 |
| 补偿逻辑复杂 | 每个正向服务都需要编写对应的补偿服务 |
| 开发成本高 | 状态机定义 + 补偿逻辑编写 |
| 不保证强一致 | 只能做到最终一致性 |

---

## 六、XA 模式

### 6.1 原理（标准 XA 协议）

XA 模式是 Seata 基于**数据库 XA 协议**实现的分布式事务方案，遵循标准的两阶段提交协议。

```
一阶段：准备（Prepare）
   │
   ▼
各 RM 执行业务 SQL，但不提交本地事务
   │  ── 数据库事务处于 Prepared 状态
   │  ── 数据库锁一直持有
   ▼
向 TC 上报 Prepared 状态

二阶段：提交 / 回滚
   │
   ├── 全局提交 → 各 RM 调用 XA COMMIT
   │
   └── 全局回滚 → 各 RM 调用 XA ROLLBACK
```

**代码使用方式**：

```java
@GlobalTransactional
public void createOrder(OrderDTO orderDTO) {
    // 和 AT 模式完全一样的使用方式
    // Seata 会根据配置自动选择 XA 模式
    orderMapper.insert(orderDTO);
    storageService.deduct(orderDTO.getProductId(), orderDTO.getCount());
    accountService.debit(orderDTO.getUserId(), orderDTO.getMoney());
}
```

```yaml
# 配置启用 XA 模式
seata:
  data-source-proxy-mode: XA  # 默认是 AT
```

### 6.2 XA 模式与 AT 模式的区别

| 对比维度 | AT 模式 | XA 模式 |
|---------|---------|---------|
| **锁持有时间** | 一阶段提交后释放本地锁 | 一阶段到二阶段结束一直持有数据库锁 |
| **一致性** | 最终一致性 | 强一致性 |
| **隔离性** | 依赖全局锁（较弱） | 数据库原生隔离（强） |
| **性能** | 高（本地事务直接提交） | 低（长时间持有数据库锁） |
| **额外表** | 需要 `undo_log` 表 | 不需要额外表 |
| **数据库要求** | 支持 ACID 的关系型数据库 | 支持 XA 协议的数据库 |
| **脏写风险** | 有（需全局锁保护） | 无（数据库锁保护） |
| **SQL 解析** | 需要（生成 undo_log） | 不需要 |

### 6.3 XA 模式优缺点

| 维度 | 说明 |
|------|------|
| **优点** | |
| 强一致性 | 利用数据库 XA 协议，天然保证强一致性 |
| 无侵入 | 业务代码与 AT 模式使用方式完全一致 |
| 无 undo_log | 不需要额外的 undo_log 表，不依赖 SQL 解析 |
| 无脏写风险 | 数据库锁保证了完整的隔离性 |
| **缺点** | |
| 性能差 | 一阶段到二阶段全程持有数据库锁，并发性能低 |
| 数据库要求高 | 需要数据库支持 XA 协议（MySQL 5.7+、Oracle、PostgreSQL） |
| 死锁风险 | 长时间持有锁，容易引发死锁 |
| 不适合高并发 | 锁竞争严重，吞吐量低 |

---

## 七、四种模式对比

### 总览对比表

| 对比维度 | AT 模式 | TCC 模式 | SAGA 模式 | XA 模式 |
|---------|---------|---------|-----------|---------|
| **侵入性** | 无侵入 | 强侵入（Try/Confirm/Cancel） | 中等（需编写补偿服务） | 无侵入 |
| **一致性** | 最终一致性 | 最终一致性 | 最终一致性 | 强一致性 |
| **隔离性** | 全局锁（较弱） | 资源预留（强） | 无（中间状态可见） | 数据库锁（强） |
| **性能** | 高 | 很高 | 高 | 低 |
| **使用复杂度** | 低 | 高 | 中 | 低 |
| **开发成本** | 极低 | 高 | 中 | 极低 |
| **数据库要求** | 关系型数据库 | 无限制 | 无限制 | 支持 XA 协议 |
| **长事务** | 不适合 | 不适合 | 非常适合 | 不适合 |
| **适用场景** | 大多数互联网业务 | 高性能 + 强隔离 | 长链路/遗留系统 | 强一致性场景 |
| **额外表** | undo_log | tcc_fence_log | 状态机实例表 | 无 |

### 选型决策树

```
需要分布式事务？
│
├── 是否需要强一致性？
│   ├── 是 → XA 模式（但要接受性能损耗）
│   └── 否 ↓
│
├── 是否关系型数据库？
│   ├── 否 → TCC 模式 或 SAGA 模式
│   └── 是 ↓
│
├── 是否长事务/多参与方？
│   ├── 是 → SAGA 模式
│   └── 否 ↓
│
├── 是否需要高性能 + 强隔离？
│   ├── 是 → TCC 模式
│   └── 否 → AT 模式（首选，成本最低）
```

> **面试回答模板**：大部分互联网业务首选 AT 模式（无侵入、开发成本低）；对性能和隔离性要求极高的核心场景（如资金）用 TCC 模式；长流程/遗留系统集成用 SAGA 模式；对一致性要求极高且能接受性能损耗的场景用 XA 模式。

---

## 八、Seata 高可用部署

### 8.1 TC Server 集群部署

生产环境必须部署 TC Server 集群，避免单点故障。

```
                   ┌──────────────────┐
                   │  Nacos 注册中心    │
                   │  (集群模式)        │
                   └──────┬───────────┘
                          │
            ┌─────────────┼─────────────┐
            │             │             │
      ┌─────▼────┐  ┌────▼─────┐  ┌────▼─────┐
      │ TC Node1 │  │ TC Node2 │  │ TC Node3 │
      │ :8091    │  │ :8091    │  │ :8091    │
      └─────┬────┘  └────┬─────┘  └────┬─────┘
            │             │             │
            └─────────────┼─────────────┘
                          │
                   ┌──────▼───────────┐
                   │  共享存储          │
                   │ (MySQL / Redis)   │
                   └──────────────────┘
```

### 8.2 注册中心集成（Nacos）

TC Server 注册到 Nacos，Client 端（TM/RM）从 Nacos 发现 TC Server 地址。

**TC Server 配置** (`application.yml`)：

```yaml
seata:
  registry:
    type: nacos
    nacos:
      application: seata-server
      server-addr: 127.0.0.1:8848
      namespace: ""
      group: SEATA_GROUP
      cluster: default
  config:
    type: nacos
    nacos:
      server-addr: 127.0.0.1:8848
      namespace: ""
      group: SEATA_GROUP
```

**Client 端配置** (`application.yml`)：

```yaml
seata:
  registry:
    type: nacos
    nacos:
      application: seata-server
      server-addr: 127.0.0.1:8848
      namespace: ""
      group: SEATA_GROUP
  tx-service-group: my_tx_group
  service:
    vgroup-mapping:
      my_tx_group: default  # 映射到 TC 集群名称
```

### 8.3 存储模式

TC Server 需要持久化全局事务和分支事务的状态信息，支持三种存储模式：

| 存储模式 | 说明 | 适用场景 |
|---------|------|---------|
| **file** | 本地文件存储（默认） | 开发/测试环境，单机部署 |
| **db** | 数据库存储（MySQL） | 生产环境，集群部署（推荐） |
| **redis** | Redis 存储 | 生产环境，追求更高性能 |

**db 模式需要创建的表**：

```sql
-- 全局事务表
CREATE TABLE `global_table` (
    `xid`                       VARCHAR(128)  NOT NULL,
    `transaction_id`            BIGINT,
    `status`                    TINYINT       NOT NULL,
    `application_id`            VARCHAR(32),
    `transaction_service_group` VARCHAR(32),
    `transaction_name`          VARCHAR(128),
    `timeout`                   INT,
    `begin_time`                BIGINT,
    `application_data`          VARCHAR(2000),
    `gmt_create`                DATETIME,
    `gmt_modified`              DATETIME,
    PRIMARY KEY (`xid`)
);

-- 分支事务表
CREATE TABLE `branch_table` (
    `branch_id`         BIGINT        NOT NULL,
    `xid`               VARCHAR(128)  NOT NULL,
    `transaction_id`    BIGINT,
    `resource_group_id` VARCHAR(32),
    `resource_id`       VARCHAR(256),
    `branch_type`       VARCHAR(8),
    `status`            TINYINT,
    `client_id`         VARCHAR(64),
    `application_data`  VARCHAR(2000),
    `gmt_create`        DATETIME(6),
    `gmt_modified`      DATETIME(6),
    PRIMARY KEY (`branch_id`)
);

-- 全局锁表
CREATE TABLE `lock_table` (
    `row_key`        VARCHAR(128) NOT NULL,
    `xid`            VARCHAR(128),
    `transaction_id` BIGINT,
    `branch_id`      BIGINT       NOT NULL,
    `resource_id`    VARCHAR(256),
    `table_name`     VARCHAR(32),
    `pk`             VARCHAR(36),
    `status`         TINYINT      NOT NULL DEFAULT 0,
    `gmt_create`     DATETIME,
    `gmt_modified`   DATETIME,
    PRIMARY KEY (`row_key`)
);
```

**redis 模式配置**：

```yaml
seata:
  store:
    mode: redis
    redis:
      host: 127.0.0.1
      port: 6379
      database: 0
      password: ""
      min-conn: 10
      max-conn: 100
```

---

## 九、Seata 与 Spring Cloud 集成

### 9.1 依赖引入

```xml
<!-- Spring Cloud Alibaba Seata Starter -->
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-cloud-starter-alibaba-seata</artifactId>
</dependency>

<!-- 如需指定 Seata 版本，排除默认版本后单独引入 -->
<dependency>
    <groupId>com.alibaba.cloud</groupId>
    <artifactId>spring-cloud-starter-alibaba-seata</artifactId>
    <exclusions>
        <exclusion>
            <groupId>io.seata</groupId>
            <artifactId>seata-spring-boot-starter</artifactId>
        </exclusion>
    </exclusions>
</dependency>
<dependency>
    <groupId>io.seata</groupId>
    <artifactId>seata-spring-boot-starter</artifactId>
    <version>2.0.0</version>
</dependency>
```

### 9.2 配置要点

```yaml
# application.yml
seata:
  enabled: true
  application-id: ${spring.application.name}
  tx-service-group: my_tx_group               # 事务分组名称
  data-source-proxy-mode: AT                   # AT / XA 模式切换

  # 注册中心配置
  registry:
    type: nacos
    nacos:
      application: seata-server
      server-addr: ${spring.cloud.nacos.server-addr}
      namespace: ${spring.cloud.nacos.namespace:}
      group: SEATA_GROUP

  # 配置中心
  config:
    type: nacos
    nacos:
      server-addr: ${spring.cloud.nacos.server-addr}
      namespace: ${spring.cloud.nacos.namespace:}
      group: SEATA_GROUP

  service:
    vgroup-mapping:
      my_tx_group: default                    # 映射到 TC 集群名

  client:
    rm:
      async-commit-buffer-limit: 10000        # 异步提交缓冲上限
      report-retry-count: 5                   # 上报重试次数
      table-meta-check-enable: false          # 表元数据检查
      lock:
        retry-interval: 10                    # 全局锁重试间隔（ms）
        retry-times: 30                       # 全局锁重试次数
    tm:
      commit-retry-count: 5                   # 全局提交重试次数
      rollback-retry-count: 5                 # 全局回滚重试次数
      default-global-transaction-timeout: 60000  # 全局事务超时（ms）
```

**配置注意事项**：

| 注意项 | 说明 |
|--------|------|
| tx-service-group | 必须与 TC Server 端配置一致 |
| vgroup-mapping | 事务分组到 TC 集群的映射，用于多机房/多集群路由 |
| data-source-proxy-mode | AT 模式需要代理数据源，XA 模式也需要 |
| Seata 版本 | 确保 Client 和 Server 版本一致，避免兼容性问题 |

### 9.3 @GlobalTransactional 使用示例

#### 典型电商下单场景

```java
/**
 * 订单服务 — 全局事务发起方（TM 角色）
 */
@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private StorageFeignClient storageFeignClient;

    @Autowired
    private AccountFeignClient accountFeignClient;

    /**
     * 创建订单：涉及订单服务、库存服务、账户服务三个微服务
     * - 使用 @GlobalTransactional 开启全局事务
     * - 任何一个环节失败，三个服务的数据都会回滚
     */
    @Override
    @GlobalTransactional(name = "create-order", rollbackFor = Exception.class)
    public void createOrder(OrderDTO orderDTO) {
        log.info("========== 开始创建订单 ==========");
        log.info("当前 XID: {}", RootContext.getXID());

        // 1. 创建订单（本地事务）
        Order order = new Order();
        order.setUserId(orderDTO.getUserId());
        order.setProductId(orderDTO.getProductId());
        order.setCount(orderDTO.getCount());
        order.setMoney(orderDTO.getMoney());
        order.setStatus(0); // 初始状态
        orderMapper.insert(order);
        log.info("订单创建成功，orderId={}", order.getId());

        // 2. 扣减库存（远程调用库存服务）
        log.info("调用库存服务扣减库存...");
        storageFeignClient.deduct(orderDTO.getProductId(), orderDTO.getCount());
        log.info("库存扣减成功");

        // 3. 扣减账户余额（远程调用账户服务）
        log.info("调用账户服务扣减余额...");
        accountFeignClient.debit(orderDTO.getUserId(), orderDTO.getMoney());
        log.info("余额扣减成功");

        // 4. 修改订单状态为已完成
        orderMapper.updateStatus(order.getId(), 1);
        log.info("========== 订单创建完成 ==========");
    }
}
```

#### Feign Client（XID 自动传播）

```java
/**
 * 库存服务 Feign 接口
 * Seata 自动注册 Feign 拦截器，在 HTTP Header 中传播 XID
 */
@FeignClient(value = "storage-service")
public interface StorageFeignClient {

    @PostMapping("/storage/deduct")
    void deduct(@RequestParam("productId") Long productId,
                @RequestParam("count") Integer count);
}

/**
 * 库存服务实现（RM 角色）
 * 注意：参与方不需要 @GlobalTransactional 注解
 * Seata 自动代理 DataSource，拦截 SQL 生成 undo_log
 */
@Service
public class StorageServiceImpl implements StorageService {

    @Autowired
    private StorageMapper storageMapper;

    @Override
    @Transactional  // 只需要本地事务注解
    public void deduct(Long productId, Integer count) {
        log.info("当前 XID: {}", RootContext.getXID());  // 可以看到 XID 已传播
        storageMapper.deduct(productId, count);
    }
}
```

---

## 十、面试高频问题

### Q1：Seata 的核心架构是什么？三个角色分别负责什么？

**参考回答**：

Seata 架构由三个核心角色组成：

- **TC（事务协调者）**：独立部署的 seata-server，负责维护全局和分支事务的状态，驱动全局提交或回滚。类似于 2PC 中的协调者。
- **TM（事务管理器）**：嵌入在业务应用中，负责定义全局事务边界。通过 `@GlobalTransactional` 注解开启全局事务，获取 XID，并在业务结束后通知 TC 提交或回滚。
- **RM（资源管理器）**：嵌入在每个参与方中，负责管理分支事务。AT 模式下自动拦截 SQL 生成 undo_log，向 TC 注册分支事务并上报状态。

三者的交互流程是：TM 向 TC 开启全局事务 → XID 随 RPC 传播 → RM 向 TC 注册分支事务 → 业务执行 → TM 通知 TC 提交/回滚 → TC 协调所有 RM。

---

### Q2：AT 模式的两阶段分别做了什么？

**参考回答**：

**一阶段**：拦截业务 SQL → 查询前镜像（beforeImage）→ 执行业务 SQL → 查询后镜像（afterImage）→ 生成 undo_log → 向 TC 注册分支事务并申请全局锁 → 将业务 SQL 和 undo_log 在同一个本地事务中提交 → 立即释放本地数据库锁。

**二阶段提交**：TC 通知各 RM 异步删除 undo_log 即可，非常轻量。因为数据已经在一阶段正确写入了。

**二阶段回滚**：TC 通知各 RM 查找 undo_log → 校验 afterImage 与当前数据是否一致 → 一致则根据 beforeImage 生成反向补偿 SQL 执行回滚 → 删除 undo_log。

AT 模式的核心优势在于一阶段直接提交本地事务、释放数据库锁，通过全局锁 + undo_log 实现低侵入、高性能的分布式事务。

---

### Q3：AT 模式怎么解决脏写问题？

**参考回答**：

AT 模式通过**全局锁**解决脏写问题。全局锁由 TC 维护，以"表名:主键值"为粒度。

在一阶段，RM 执行完业务 SQL 后、提交本地事务前，必须先向 TC 申请全局锁。如果该数据行已经被其他全局事务锁定，当前事务会进行重试等待（默认 30 次，间隔 10ms）。只有拿到全局锁后才能提交本地事务。

全局锁在全局事务提交或回滚后才释放。这样保证了在一个全局事务持有期间，其他全局事务无法修改同一行数据，从而避免脏写。

---

### Q4：AT 模式和 TCC 模式有什么区别？怎么选？

**参考回答**：

| 维度 | AT 模式 | TCC 模式 |
|------|---------|---------|
| 侵入性 | 无侵入，加注解即可 | 强侵入，需手写 Try/Confirm/Cancel |
| 性能 | 高（有全局锁开销） | 更高（无全局锁，资源预留） |
| 隔离性 | 依赖全局锁，较弱 | 资源预留天然隔离，强 |
| 数据库依赖 | 必须是关系型数据库 | 无限制 |
| 开发成本 | 极低 | 高（还需处理空回滚/幂等/悬挂） |

**选型建议**：大部分业务场景优先选 AT 模式（成本低）；对性能和隔离性要求极高的核心业务（如资金相关）选 TCC 模式。

---

### Q5：TCC 的空回滚、幂等、悬挂是什么？怎么解决？

**参考回答**：

- **空回滚**：Try 未执行但 Cancel 被调用。解决：Cancel 前检查 Try 是否执行过，未执行则直接返回。
- **幂等**：Confirm/Cancel 可能被重复调用。解决：记录执行状态，重复调用直接返回成功。
- **悬挂**：Cancel 先于 Try 执行，导致后到的 Try 预留的资源无法释放。解决：Try 执行前检查 Cancel 是否已执行，已执行则拒绝 Try。

Seata 1.5.1+ 通过 `tcc_fence_log` 表内置了这三个问题的解决方案，只需在注解中设置 `useTCCFence = true` 即可自动处理。

---

### Q6：Seata 四种模式分别适用什么场景？

**参考回答**：

- **AT 模式**：最常用，适合大部分互联网业务，开发成本最低，要求关系型数据库
- **TCC 模式**：适合对性能和隔离性要求极高的场景（如资金交易），或操作非关系型数据源
- **SAGA 模式**：适合长事务、多参与方、遗留系统集成（如保险理赔、旅行预订）
- **XA 模式**：适合对数据一致性要求极高的传统企业级场景，能接受性能损耗

实际项目中，大部分团队以 AT 模式为主，TCC 模式作为核心业务补充。

---

### Q7：Seata TC Server 怎么做高可用？

**参考回答**：

TC Server 高可用通过以下方式实现：

1. **集群部署**：部署多个 TC 节点，组成集群
2. **注册中心**：TC 节点注册到 Nacos/Eureka，Client 通过注册中心发现可用的 TC 节点
3. **共享存储**：使用 db 或 redis 模式，所有 TC 节点共享同一份事务状态数据
4. **负载均衡**：Client 端通过事务分组（tx-service-group）和 vgroup-mapping 映射到 TC 集群，支持多机房路由

当某个 TC 节点宕机时，Client 会自动切换到其他健康节点，事务状态不会丢失（因为存储在共享数据库/Redis 中）。

---

### Q8：你们项目中是怎么用 Seata 的？遇到过什么问题？

**参考回答思路**：

结合自己的项目背景回答，关键点包括：

1. **使用场景**：描述具体的分布式事务场景（如下单涉及订单、库存、账户三个服务）
2. **选型理由**：为什么选 AT/TCC 模式（如大部分用 AT 降低开发成本，核心资金链路用 TCC）
3. **部署架构**：TC 集群部署 + Nacos 注册中心 + MySQL/Redis 存储
4. **遇到的问题及解决**：
   - 全局锁超时：调大 `lock.retry-times` 和 `retry-interval`
   - XID 传播丢失：自定义线程池需要手动传播 XID（`RootContext.bind(xid)`）
   - undo_log 膨胀：定期清理历史 undo_log
   - 性能瓶颈：热点数据全局锁竞争 → 优化为异步化或降级为最终一致性方案

---

## 附：核心知识速查表

```
┌─────────────────────────────────────────────────────────────────┐
│                    Seata 知识速查表                               │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  三大角色：TC（协调者/Server）、TM（发起方）、RM（参与方）           │
│                                                                 │
│  四种模式：AT（最常用）、TCC（高性能）、SAGA（长事务）、XA（强一致）   │
│                                                                 │
│  AT 核心：beforeImage → 执行 SQL → afterImage → undo_log         │
│          一阶段直接提交 | 二阶段异步删 / 反向补偿                    │
│          全局锁防脏写 | 默认读未提交                                │
│                                                                 │
│  TCC 核心：Try（预留）→ Confirm（确认）/ Cancel（回滚）             │
│           空回滚 + 幂等 + 悬挂 → tcc_fence_log 解决                │
│                                                                 │
│  高可用：TC 集群 + Nacos 注册 + db/redis 存储                      │
│                                                                 │
│  集成：@GlobalTransactional + XID 自动传播                         │
│       tx-service-group → vgroup-mapping → TC 集群                 │
│                                                                 │
│  面试口诀：                                                       │
│  "AT 无侵入、TCC 高性能、SAGA 长事务、XA 强一致"                    │
│  "一阶段直接提交释放锁，二阶段异步删或反向补偿"                       │
│  "全局锁防脏写，undo_log 保回滚"                                   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

> **关联阅读**：
> - [01-分布式事务理论](01-分布式事务理论.md) — 2PC/3PC/TCC/SAGA 理论基础
> - [03-分布式事务实践方案](03-分布式事务实践方案.md) — MQ 最终一致性、幂等设计、选型指南
> - Part-3 db/03 — MySQL undo log 与 XA 事务
> - Part-3 spring/05 — Spring 事务传播行为与 `@Transactional`
