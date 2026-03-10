# MyBatis / MyBatis-Plus 面试核心知识点

> Java 后端面试持久层框架复习指南，覆盖 MyBatis 原理 + MyBatis-Plus 实战。

---

## 目录

### 知识文档

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [MyBatis 核心原理](01-MyBatis核心原理.md) | 架构分层、SQL 执行流程、Mapper 代理原理、#{} vs ${}、结果映射、插件机制 | ★★★★★ |
| 02 | [MyBatis 缓存机制](02-MyBatis缓存机制.md) | 一级缓存（SqlSession）、二级缓存（Mapper）、Spring 整合后的缓存行为 | ★★★★☆ |
| 03 | [MyBatis 动态 SQL](03-MyBatis动态SQL.md) | if/where/set/foreach/choose/trim 标签、OGNL 表达式、SqlNode 原理 | ★★★★☆ |
| 04 | [MyBatis-Plus 核心特性](04-MyBatisPlus核心特性.md) | 注解、BaseMapper、Wrapper 条件构造、分页、自动填充、逻辑删除、乐观锁 | ★★★★★ |
| 05 | [高频面试题汇总](05-高频面试题汇总.md) | MyBatis vs Hibernate、N+1 问题、Spring 整合、分页原理、批量操作 | ★★★★★ |

### 示例代码（可运行）

项目使用 **Spring Boot 3.2 + MyBatis-Plus 3.5 + H2 内存数据库**，开箱即用。

```
Part-3/src/main/
├── java/com/example/mybatis/
│   ├── MybatisDemoApplication.java        ← 启动类（@MapperScan）
│   ├── config/
│   │   └── MybatisPlusConfig.java         ← 分页 + 乐观锁插件配置
│   ├── entity/
│   │   └── User.java                     ← 实体类（全注解演示）
│   ├── handler/
│   │   └── AutoFillHandler.java           ← 自动填充处理器
│   ├── mapper/
│   │   └── UserMapper.java               ← Mapper 接口（BaseMapper + 自定义方法）
│   └── service/
│       ├── UserService.java               ← Service 接口（IService）
│       └── impl/UserServiceImpl.java      ← Service 实现（ServiceImpl）
├── resources/
│   ├── application.yml                    ← 数据源 + MP 配置
│   ├── schema.sql                         ← 建表脚本
│   ├── data.sql                           ← 初始数据
│   └── mapper/UserMapper.xml              ← XML 映射（动态 SQL 示例）

Part-3/src/test/
└── java/com/example/mybatis/
    └── MybatisDemoTest.java               ← 测试类（覆盖所有核心功能）
```

---

## 面试高频 TOP 10

1. **#{} 和 ${} 的区别？**
   → [01-核心原理](01-MyBatis核心原理.md#五-和--的区别必考)

2. **Mapper 接口没有实现类，是如何工作的？**
   → [01-核心原理](01-MyBatis核心原理.md#四mapper-接口的工作原理高频考点)

3. **MyBatis 的一级缓存和二级缓存？**
   → [02-缓存机制](02-MyBatis缓存机制.md)

4. **MyBatis 动态 SQL 有哪些标签？**
   → [03-动态SQL](03-MyBatis动态SQL.md)

5. **MyBatis 的插件（拦截器）原理？**
   → [01-核心原理](01-MyBatis核心原理.md#七插件机制拦截器)

6. **MyBatis-Plus 的 Wrapper 条件构造器怎么用？**
   → [04-MP核心特性](04-MyBatisPlus核心特性.md#四条件构造器-wrapper高频考点)

7. **MyBatis 分页的实现方式？分页插件原理？**
   → [05-面试题](05-高频面试题汇总.md#5-mybatis-是如何进行分页的分页插件的原理)

8. **MyBatis 和 Hibernate 的区别？**
   → [05-面试题](05-高频面试题汇总.md#1-mybatis-和-hibernate-的区别)

9. **如何解决 N+1 查询问题？**
   → [05-面试题](05-高频面试题汇总.md#12-如何解决-n1-查询问题)

10. **MyBatis-Plus 的逻辑删除和乐观锁？**
    → [04-MP核心特性](04-MyBatisPlus核心特性.md#八逻辑删除) + [乐观锁](04-MyBatisPlus核心特性.md#九乐观锁插件)

---

## 知识关联图

```
MyBatis 核心
├── SQL 执行流程
│   ├── MapperProxy（JDK 动态代理） ← 关联 Spring AOP 代理模式
│   ├── Executor → StatementHandler → ParameterHandler → ResultSetHandler
│   └── #{} 预编译 ← 关联 JDBC PreparedStatement
│
├── 缓存机制
│   ├── 一级缓存（SqlSession 级别） ← 关联 Spring @Transactional
│   └── 二级缓存（Mapper 级别）    ← 生产推荐 Redis（Spring Cache）
│
├── 动态 SQL
│   └── OGNL 表达式 → SqlNode 树 → BoundSql
│
└── 插件机制
    └── JDK 动态代理 + 责任链 ← 关联 Spring 设计模式

MyBatis-Plus 增强
├── BaseMapper / IService     ← 通用 CRUD，减少样板代码
├── LambdaQueryWrapper        ← 类型安全的条件构造
├── 分页插件                   ← 拦截 Executor 改写 SQL
├── 自动填充 / 逻辑删除 / 乐观锁 ← 通用企业级需求
└── 代码生成器                 ← 快速生成 entity/mapper/service/controller
```

---

## 运行测试

```bash
# 在 Part-3 目录下执行
mvn test -Dtest=MybatisDemoTest

# 或启动应用后访问 H2 控制台
mvn spring-boot:run
# 浏览器打开 http://localhost:8080/h2-console
# JDBC URL: jdbc:h2:mem:testdb
```

---

## pom.xml 新增依赖

| 依赖 | 说明 |
|------|------|
| `mybatis-plus-spring-boot3-starter` 3.5.5 | MyBatis-Plus（含 MyBatis + MyBatis-Spring） |
| `h2` | H2 内存数据库（测试用） |
| `lombok` | 简化 getter/setter/toString |
