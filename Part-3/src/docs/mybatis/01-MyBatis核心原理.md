# MyBatis 核心原理

## 一、MyBatis 整体架构

```
┌─────────────────────────────────────────────────┐
│                  接口层                           │
│         SqlSession（面向用户的 API）               │
├─────────────────────────────────────────────────┤
│                  核心处理层                        │
│  ┌─────────────┐ ┌───────────┐ ┌─────────────┐  │
│  │ 配置解析     │ │ SQL 解析   │ │ SQL 执行     │  │
│  │ XMLConfigBuilder│ ParameterHandler│ Executor │  │
│  │ XMLMapperBuilder│ ResultSetHandler│ StatementHandler│
│  └─────────────┘ └───────────┘ └─────────────┘  │
├─────────────────────────────────────────────────┤
│                  基础支撑层                        │
│  事务管理 / 连接池 / 缓存 / 类型转换 / 日志 / 反射  │
└─────────────────────────────────────────────────┘
```

---

## 二、核心组件

| 组件 | 作用 |
|------|------|
| **SqlSessionFactory** | 创建 SqlSession 的工厂（全局唯一，重量级对象） |
| **SqlSession** | 与数据库交互的会话（线程不安全，方法级生命周期） |
| **Executor** | SQL 执行器，负责查询和更新 |
| **MappedStatement** | 一条 SQL 的封装（对应 XML 中一个 `<select>`/`<insert>` 等标签） |
| **StatementHandler** | 操作 JDBC Statement |
| **ParameterHandler** | 参数处理（Java → JDBC） |
| **ResultSetHandler** | 结果集映射（JDBC → Java） |
| **TypeHandler** | Java 类型与 JDBC 类型的转换 |

---

## 三、SQL 执行完整流程

```
Mapper 接口方法调用
    ↓
MapperProxy（JDK 动态代理）
    ↓
MapperMethod#execute()
    ↓
SqlSession#selectList() / insert() / update() / delete()
    ↓
Executor#query() / update()
    ├── SimpleExecutor    —— 每次都创建新 Statement
    ├── ReuseExecutor     —— 复用 Statement
    └── BatchExecutor     —— 批处理
    ↓
StatementHandler#prepare()  →  创建 Statement
    ↓
ParameterHandler#setParameters()  →  设置参数（#{} 替换为 ?）
    ↓
StatementHandler#query()  →  执行 SQL
    ↓
ResultSetHandler#handleResultSets()  →  结果集映射
    ↓
返回 Java 对象
```

---

## 四、Mapper 接口的工作原理（高频考点）

MyBatis 的 Mapper 接口 **没有实现类**，那它是如何工作的？

### 答案：JDK 动态代理

```java
// 1. MyBatis 启动时为每个 Mapper 接口生成 MapperProxyFactory
public class MapperProxyFactory<T> {
    private final Class<T> mapperInterface;

    public T newInstance(SqlSession sqlSession) {
        MapperProxy<T> mapperProxy = new MapperProxy<>(sqlSession, mapperInterface, methodCache);
        // JDK 动态代理创建接口的代理实例
        return (T) Proxy.newProxyInstance(
            mapperInterface.getClassLoader(),
            new Class[]{mapperInterface},
            mapperProxy
        );
    }
}

// 2. MapperProxy 实现 InvocationHandler
public class MapperProxy<T> implements InvocationHandler {
    @Override
    public Object invoke(Object proxy, Method method, Object[] args) {
        // 将方法调用转发给 MapperMethod
        MapperMethod mapperMethod = cachedMapperMethod(method);
        return mapperMethod.execute(sqlSession, args);
    }
}

// 3. MapperMethod 根据 SQL 类型调用 SqlSession 的不同方法
public class MapperMethod {
    public Object execute(SqlSession sqlSession, Object[] args) {
        switch (command.getType()) {
            case SELECT: return sqlSession.selectList(command.getName(), param);
            case INSERT: return sqlSession.insert(command.getName(), param);
            case UPDATE: return sqlSession.update(command.getName(), param);
            case DELETE: return sqlSession.delete(command.getName(), param);
        }
    }
}
```

### 接口方法如何关联 XML 中的 SQL？

```
Mapper 接口全限定名 + 方法名  =  XML 中的 namespace + id

com.example.mapper.UserMapper.selectById
      ↕ 对应
<mapper namespace="com.example.mapper.UserMapper">
    <select id="selectById">...</select>
</mapper>
```

---

## 五、#{} 和 ${} 的区别（必考）

| 特性 | `#{}` | `${}` |
|------|-------|-------|
| 处理方式 | **预编译**（PreparedStatement，用 `?` 占位） | **字符串拼接**（直接替换到 SQL 中） |
| SQL 注入 | 安全（自动转义） | **存在 SQL 注入风险** |
| 性能 | 预编译缓存，可复用执行计划 | 每次生成不同 SQL |
| 使用场景 | 参数值传递（WHERE id = #{id}） | 动态列名/表名（ORDER BY ${column}） |

```xml
<!-- #{} → 预编译 -->
<select id="selectById">
    SELECT * FROM user WHERE id = #{id}
    <!-- 实际 SQL: SELECT * FROM user WHERE id = ? -->
</select>

<!-- ${} → 字符串拼接 -->
<select id="selectByOrder">
    SELECT * FROM user ORDER BY ${column}
    <!-- 实际 SQL: SELECT * FROM user ORDER BY name -->
    <!-- 如果传入 "name; DROP TABLE user" → SQL 注入！ -->
</select>
```

> **原则**：能用 `#{}` 就不用 `${}`，必须用 `${}` 时要手动校验/白名单过滤。

---

## 六、结果集映射

### 自动映射

列名与属性名一致（或开启驼峰命名）时自动映射：

```yaml
# application.yml
mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true  # user_name → userName
```

### resultMap 手动映射

```xml
<resultMap id="userResultMap" type="com.example.entity.User">
    <id column="id" property="id"/>
    <result column="user_name" property="userName"/>
    <result column="email" property="email"/>
</resultMap>

<select id="selectById" resultMap="userResultMap">
    SELECT id, user_name, email FROM user WHERE id = #{id}
</select>
```

### 关联查询映射

```xml
<!-- 一对一：association -->
<resultMap id="orderWithUser" type="Order">
    <id column="order_id" property="id"/>
    <result column="amount" property="amount"/>
    <association property="user" javaType="User">
        <id column="user_id" property="id"/>
        <result column="user_name" property="userName"/>
    </association>
</resultMap>

<!-- 一对多：collection -->
<resultMap id="userWithOrders" type="User">
    <id column="id" property="id"/>
    <result column="user_name" property="userName"/>
    <collection property="orders" ofType="Order">
        <id column="order_id" property="id"/>
        <result column="amount" property="amount"/>
    </collection>
</resultMap>
```

### 嵌套查询 vs 嵌套结果

```xml
<!-- 嵌套查询（N+1 问题！） -->
<association property="user" column="user_id"
             select="com.example.mapper.UserMapper.selectById"/>

<!-- 嵌套结果（JOIN 一次查出，推荐） -->
<association property="user" javaType="User">
    <id column="user_id" property="id"/>
</association>
```

---

## 七、四大核心对象详解（高频考点）

MyBatis 的 SQL 执行依赖四大核心对象，它们在一次 SQL 执行中**依次被创建和调用**：

```
SqlSession
  └─→ Executor                     ← 第1层：SQL 执行调度器
        └─→ StatementHandler        ← 第2层：Statement 创建与执行
              ├─→ ParameterHandler   ← 第3层：参数设置
              └─→ ResultSetHandler   ← 第4层：结果集映射
```

### 1. Executor（执行器）

**职责**：SQL 执行的总调度器，负责一级缓存管理、事务提交/回滚、并决定如何使用 Statement。

| 实现类 | 特点 | 适用场景 |
|--------|------|----------|
| `SimpleExecutor` | **默认**。每次执行都创建新的 Statement，用完立即关闭 | 常规 CRUD |
| `ReuseExecutor` | 以 SQL 为 key 缓存 Statement，相同 SQL 复用同一个 Statement | 同一 SqlSession 内大量相同 SQL |
| `BatchExecutor` | 将多条 SQL 添加到批处理中，统一执行（`addBatch` + `executeBatch`） | 批量插入/更新 |
| `CachingExecutor` | **装饰器模式**，包装以上三种 Executor，增加二级缓存的查询能力 | 开启二级缓存时自动使用 |

```java
// 核心方法
public interface Executor {
    <E> List<E> query(MappedStatement ms, Object parameter,
                      RowBounds rowBounds, ResultHandler resultHandler);
    int update(MappedStatement ms, Object parameter);
    void commit(boolean required);
    void rollback(boolean required);
    void close(boolean forceRollback);
    // 一级缓存相关
    void clearLocalCache();
}
```

> **面试追问**：为什么 MyBatis 默认用 `SimpleExecutor` 而不是 `ReuseExecutor`？
> 答：`ReuseExecutor` 缓存了 Statement 对象会多占内存，且 Spring 集成下每次操作通常获取新的 SqlSession，Statement 复用的收益不大。

### 2. StatementHandler（语句处理器）

**职责**：创建 JDBC Statement 对象、设置参数、执行 SQL 并调用 ResultSetHandler 处理结果。**是四大对象中承上启下的核心**。

| 实现类 | 对应 JDBC 类型 | 说明 |
|--------|----------------|------|
| `SimpleStatementHandler` | `Statement` | 简单 SQL，无参数占位符（对应 `${}` 或静态 SQL） |
| `PreparedStatementHandler` | `PreparedStatement` | **最常用**，预编译 SQL（对应 `#{}`） |
| `CallableStatementHandler` | `CallableStatement` | 调用存储过程 |
| `RoutingStatementHandler` | — | **路由器**，根据 `MappedStatement.statementType` 委派给上面三者之一 |

```java
public interface StatementHandler {
    Statement prepare(Connection connection, Integer transactionTimeout);  // 创建 Statement
    void parameterize(Statement statement);   // 委派给 ParameterHandler 设置参数
    void batch(Statement statement);          // 批处理
    int update(Statement statement);          // 执行增/删/改
    <E> List<E> query(Statement statement, ResultHandler resultHandler);  // 执行查询
    BoundSql getBoundSql();                   // 获取绑定的 SQL（含参数映射）
}
```

> **面试追问**：`RoutingStatementHandler` 用了什么设计模式？
> 答：**策略模式 + 委派模式**。它本身不做任何实际工作，根据 `statementType`（STATEMENT / PREPARED / CALLABLE）将请求委派给具体的 Handler。

### 3. ParameterHandler（参数处理器）

**职责**：将用户传入的 Java 参数设置到 PreparedStatement 的 `?` 占位符上。底层依赖 `TypeHandler` 完成 Java 类型 → JDBC 类型的转换。

```java
public interface ParameterHandler {
    Object getParameterObject();                   // 获取原始参数对象
    void setParameters(PreparedStatement ps);      // 核心：遍历参数映射，逐个调用 TypeHandler 设值
}
```

**参数设置流程**：
```
用户传参 {id=1, name="Tom"}
    ↓
ParameterHandler 遍历 ParameterMapping 列表
    ↓ 对每个参数
TypeHandler#setParameter(ps, index, value, jdbcType)
    ↓
ps.setInt(1, 1)、ps.setString(2, "Tom")
```

> **面试追问**：`#{}` 中可以指定 `jdbcType` 的作用？
> 答：当参数值为 `null` 时，MyBatis 无法推断 JDBC 类型，某些数据库（如 Oracle）会报错。此时需显式指定：`#{value, jdbcType=VARCHAR}`。

### 4. ResultSetHandler（结果集处理器）

**职责**：将 JDBC `ResultSet` 映射为 Java 对象。这是 MyBatis ORM 能力的核心，处理了自动映射、`resultMap`、嵌套关联（`association`/`collection`）等复杂场景。

```java
public interface ResultSetHandler {
    // 核心：处理查询结果集 → Java 对象列表
    <E> List<E> handleResultSets(Statement stmt);
    // 处理存储过程的 OUTPUT 参数
    void handleOutputParameters(CallableStatement cs);
    // 游标处理
    <E> Cursor<E> handleCursorResultSets(Statement stmt);
}
```

**结果映射流程**：
```
ResultSet（JDBC 行数据）
    ↓
根据 resultMap / resultType 确定目标类型
    ↓
创建目标对象（反射 / ObjectFactory）
    ↓
遍历每一列：
    TypeHandler#getResult(rs, columnName)  → Java 类型值
    ↓
    通过反射 setter 或直接字段赋值 → 填充到目标对象
    ↓
如果有 association / collection → 递归嵌套映射
    ↓
返回 List<目标对象>
```

### 四大对象的关系总结

```
┌──────────────────────────────────────────────────────────────┐
│  Executor                                                    │
│  ┌────────────────────────────────────────────────────────┐  │
│  │  StatementHandler                                      │  │
│  │  ┌──────────────────────┐  ┌────────────────────────┐  │  │
│  │  │  ParameterHandler    │  │  ResultSetHandler      │  │  │
│  │  │  Java → JDBC 参数     │  │  JDBC → Java 结果映射   │  │  │
│  │  │  依赖 TypeHandler     │  │  依赖 TypeHandler      │  │  │
│  │  └──────────────────────┘  └────────────────────────┘  │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
                        ↑
                   TypeHandler
              Java 类型 ↔ JDBC 类型
```

---

## 八、插件机制（拦截器）

MyBatis 允许通过**拦截器（Interceptor）**在四大核心对象的方法执行前后进行拦截，底层基于 **JDK 动态代理**实现。

### 插件原理

```java
// 可拦截的四大对象及其方法
Executor          → update, query, commit, rollback, close, flushStatements...
StatementHandler  → prepare, parameterize, batch, update, query...
ParameterHandler  → setParameters, getParameterObject
ResultSetHandler  → handleResultSets, handleOutputParameters
```

**代理链的形成过程**：
```
Configuration#newExecutor()
    → executor = new SimpleExecutor(...)
    → executor = interceptorChain.pluginAll(executor)   // 逐层包装代理

InterceptorChain#pluginAll:
    for (Interceptor interceptor : interceptors) {
        target = interceptor.plugin(target);   // 每个拦截器包一层代理
    }
    // 最终：Proxy3 → Proxy2 → Proxy1 → 原始对象
```

> **面试追问**：多个插件的执行顺序？
> 答：**配置在前的插件后执行**（类似洋葱模型）。假设注册顺序为 A → B → C，则代理包装顺序为 A(B(C(target)))，调用时先进入 A 的 intercept → B 的 intercept → C 的 intercept → 目标方法 → C 返回 → B 返回 → A 返回。

### 拦截器可实现的常见功能

| 功能 | 拦截对象 | 拦截方法 | 实现思路 |
|------|----------|----------|----------|
| **分页查询** | `Executor` | `query` | 改写原始 SQL，追加 `LIMIT`/`OFFSET`（PageHelper、MP 分页插件） |
| **慢 SQL 监控** | `StatementHandler` | `prepare` / `query` | 记录 SQL 执行时间，超过阈值输出告警日志 |
| **SQL 打印/审计** | `StatementHandler` | `prepare` | 获取 BoundSql 打印完整 SQL 及参数，用于开发调试或审计 |
| **数据权限过滤** | `Executor` | `query` | 拦截查询 SQL，自动追加权限条件（如 `AND dept_id IN (...)` ） |
| **乐观锁** | `Executor` | `update` | 更新时自动在 WHERE 添加 `AND version = ?` 并递增 version |
| **自动填充字段** | `Executor` | `update` | 插入/更新时自动填充 `create_time`、`update_time`、`create_by` 等 |
| **逻辑删除** | `Executor` | `query` / `update` | 查询自动追加 `AND deleted = 0`，删除改写为 `UPDATE SET deleted = 1` |
| **多租户隔离** | `Executor` | `query` / `update` | 所有 SQL 自动追加 `AND tenant_id = ?` 条件 |
| **数据加解密** | `ParameterHandler` / `ResultSetHandler` | `setParameters` / `handleResultSets` | 写入前加密敏感字段，读取后解密还原 |
| **结果集脱敏** | `ResultSetHandler` | `handleResultSets` | 对手机号、身份证等字段进行脱敏处理（如 `138****5678`） |

### 自定义插件示例

```java
@Intercepts({
    @Signature(type = StatementHandler.class, method = "prepare",
               args = {Connection.class, Integer.class})
})
public class SlowSqlPlugin implements Interceptor {

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = invocation.proceed(); // 执行原方法
        long cost = System.currentTimeMillis() - start;
        if (cost > 1000) {
            StatementHandler handler = (StatementHandler) invocation.getTarget();
            BoundSql boundSql = handler.getBoundSql();
            log.warn("慢 SQL [{}ms]: {}", cost, boundSql.getSql());
        }
        return result;
    }
}
```

> **典型应用**：PageHelper 分页插件、MyBatis-Plus 分页插件、SQL 性能监控、数据权限过滤。

---

## 九、常见面试题

1. **MyBatis 中 Mapper 接口没有实现类，它是如何工作的？**
   - JDK 动态代理，MapperProxy 拦截方法调用 → MapperMethod → SqlSession

2. **#{} 和 ${} 的区别？**
   - #{} 预编译防注入，${} 字符串拼接有注入风险

3. **MyBatis 的插件（拦截器）原理？能拦截哪些对象？**
   - 基于 JDK 动态代理；可拦截 Executor、StatementHandler、ParameterHandler、ResultSetHandler
   - 每个拦截器对目标对象生成代理，多个插件形成代理链（洋葱模型）

4. **resultMap 和 resultType 的区别？**
   - resultType 自动映射（列名=属性名），resultMap 手动映射（可处理复杂关联关系）

5. **MyBatis 四大核心对象分别是什么？各自的职责？**
   - `Executor`：SQL 执行调度器，管理一级缓存和事务
   - `StatementHandler`：创建和执行 JDBC Statement，承上启下
   - `ParameterHandler`：将 Java 参数设置到 PreparedStatement 的 `?` 占位符
   - `ResultSetHandler`：将 JDBC ResultSet 映射为 Java 对象

6. **Executor 有哪几种实现？默认使用哪种？**
   - SimpleExecutor（默认）、ReuseExecutor、BatchExecutor、CachingExecutor（二级缓存装饰器）

7. **MyBatis 插件能实现哪些实际功能？**
   - 分页（PageHelper/MP）、慢 SQL 监控、数据权限过滤、多租户隔离、乐观锁、自动填充字段、逻辑删除、数据加解密、结果集脱敏等

8. **MyBatis 插件使用了哪些设计模式？**
   - 责任链模式（多个插件形成拦截链）、代理模式（JDK 动态代理包装目标对象）、装饰器模式（CachingExecutor 装饰其他 Executor）
