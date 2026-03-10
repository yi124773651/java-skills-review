# 测试面试核心知识点

> Java 后端面试测试复习指南，覆盖 JUnit 5、Mockito、Spring Boot Test 及测试工程实践。

---

## 目录

### 基础框架

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 01 | [JUnit 5 核心与断言](01-JUnit5核心与断言.md) | 三模块架构、生命周期注解、断言体系（assertAll/assertThrows）、参数化测试、嵌套测试、扩展模型 | ★★★★☆ |
| 02 | [Mockito 与 Mock 测试](02-Mockito与Mock测试.md) | Mock/Stub/Spy 区别、when-thenReturn、verify、ArgumentCaptor、BDD 风格、@Mock vs @MockBean | ★★★★★ |

### Spring Boot 测试

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 03 | [Spring Boot 测试体系](03-SpringBoot测试体系.md) | @SpringBootTest 启动原理、切片测试（@WebMvcTest/@DataJpaTest）、MockMvc、Testcontainers、上下文缓存 | ★★★★★ |

### 工程实践

| # | 专题 | 核心内容 | 面试热度 |
|---|------|---------|---------|
| 04 | [测试策略与分层测试](04-测试策略与分层测试.md) | 测试金字塔、Controller/Service/Repository 分层测试、TDD、命名规范、测试可维护性 | ★★★★☆ |
| 05 | [测试覆盖率与质量度量](05-测试覆盖率与质量度量.md) | JaCoCo 配置与原理、覆盖率类型、合理的覆盖率目标、变异测试、CI 集成、SonarQube | ★★★☆☆ |

---

## 面试高频 TOP 5

1. **@Mock 和 @MockBean 有什么区别？**
   → [02-Mockito 与 Mock 测试](02-Mockito与Mock测试.md#五与-spring-集成)

2. **@SpringBootTest 和 @WebMvcTest 有什么区别？**
   → [03-Spring Boot 测试体系](03-SpringBoot测试体系.md#三切片测试slice-test)

3. **单元测试和集成测试有什么区别？你们项目怎么做的？**
   → [04-测试策略与分层测试](04-测试策略与分层测试.md#一测试金字塔)

4. **测试覆盖率多少？怎么保证？100% 覆盖率能保证没 Bug 吗？**
   → [05-测试覆盖率与质量度量](05-测试覆盖率与质量度量.md#三覆盖率的正确认知)

5. **JUnit 4 和 JUnit 5 有什么区别？**
   → [01-JUnit 5 核心与断言](01-JUnit5核心与断言.md#九面试真题)

---

## 知识关联图

```
测试知识体系
│
├── 基础框架
│   ├── JUnit 5
│   │   ├── 生命周期注解               ←──→ Spring Test 上下文管理
│   │   ├── 参数化测试                 ←──→ 多场景覆盖
│   │   ├── @ExtendWith 扩展模型       ←──→ SpringExtension / MockitoExtension
│   │   └── @Nested 嵌套测试           ←──→ BDD 思想
│   │
│   └── Mockito
│       ├── @Mock + @InjectMocks       ←──→ 纯单元测试（无 Spring）
│       ├── when/verify/captor         ←──→ Stub 行为 + 验证交互
│       ├── @MockBean / @SpyBean       ←──→ Spring 容器 Bean 替换
│       └── BDD 风格 given/then        ←──→ 提升测试可读性
│
├── Spring Boot 测试
│   ├── @SpringBootTest                ←──→ 完整集成测试
│   ├── @WebMvcTest                    ←──→ Controller 层切片
│   ├── @DataJpaTest                   ←──→ Repository 层切片
│   ├── MockMvc                        ←──→ HTTP 请求模拟
│   ├── Testcontainers                 ←──→ 真实 DB/Redis 容器
│   └── 上下文缓存                      ←──→ 测试性能优化
│
├── 工程实践
│   ├── 测试金字塔                      ←──→ 单元 70% / 集成 20% / E2E 10%
│   ├── 分层测试策略                    ←──→ 每层测试不同的关注点
│   ├── TDD                            ←──→ Red → Green → Refactor
│   ├── 测试命名规范                    ←──→ 方法_场景_结果
│   └── 测试可维护性                    ←──→ FIRST 原则 / 反模式
│
└── 质量度量
    ├── JaCoCo 覆盖率                  ←──→ CI 门禁
    ├── 变异测试 (PIT)                 ←──→ 测试质量的质量
    ├── SonarQube                      ←──→ 代码质量全景
    └── ArchUnit                       ←──→ 架构守护
```

---

## 与其他模块的交叉考点

| 交叉点 | 测试侧 | 其他模块侧 |
|--------|--------|-----------|
| **Spring 事务** | @Transactional 测试自动回滚 | [MySQL 事务](../db/03-MySQL事务与锁机制.md) / [Spring 事务管理](../spring/README.md) |
| **Spring IoC** | @SpringBootTest 容器启动、Bean 注入 | [Spring IoC 容器](../spring/README.md) |
| **缓存** | @DataRedisTest 切片测试 | [Redis 应用场景](../db/08-Redis应用场景与常见问题.md) |
| **MyBatis** | @MybatisTest Mapper 层测试 | [MyBatis](../mybatis/README.md) |
| **REST API** | MockMvc / TestRestTemplate | [Spring MVC](../spring/README.md) |

---

## 测试速查表

### 我应该用哪种测试方式？

```
需要测试什么？
│
├── 单个类的业务逻辑？
│   └── JUnit 5 + Mockito（不需要 Spring）
│       @ExtendWith(MockitoExtension.class)
│
├── Controller 的请求/响应？
│   └── @WebMvcTest + MockMvc
│       @MockBean 模拟 Service
│
├── Repository / Mapper 的 SQL？
│   └── @DataJpaTest / @MybatisTest
│       默认使用 H2 + 自动回滚
│
├── 多个模块的协作？
│   └── @SpringBootTest
│       可选 Testcontainers
│
├── 外部 HTTP 接口调用？
│   └── WireMock
│       Mock 外部服务的响应
│
└── 异步操作？
    └── Awaitility
        轮询等待异步结果
```

### 常用注解速查

| 注解 | 来源 | 用途 |
|------|------|------|
| `@Test` | JUnit 5 | 标记测试方法 |
| `@BeforeEach` / `@AfterEach` | JUnit 5 | 每个测试前后 |
| `@BeforeAll` / `@AfterAll` | JUnit 5 | 类级别前后（static） |
| `@DisplayName` | JUnit 5 | 自定义测试名称 |
| `@ParameterizedTest` | JUnit 5 | 参数化测试 |
| `@Nested` | JUnit 5 | 嵌套测试类 |
| `@ExtendWith` | JUnit 5 | 注册扩展 |
| `@Mock` | Mockito | 创建 Mock 对象 |
| `@Spy` | Mockito | 创建 Spy（部分 Mock） |
| `@InjectMocks` | Mockito | 自动注入 Mock 到被测对象 |
| `@Captor` | Mockito | 参数捕获器 |
| `@SpringBootTest` | Spring Boot | 启动完整 Spring 容器 |
| `@WebMvcTest` | Spring Boot | Controller 切片测试 |
| `@DataJpaTest` | Spring Boot | JPA 切片测试 |
| `@MockBean` | Spring Boot | 替换容器中的 Bean |
| `@ActiveProfiles` | Spring Test | 指定测试 Profile |
| `@Transactional` | Spring Test | 测试后自动回滚 |
| `@DynamicPropertySource` | Spring Boot | 动态注入属性 |

---

## 学习建议

1. **必须掌握**：Mockito 核心 API + @SpringBootTest vs 切片测试的区别（几乎必考）
2. **动手实践**：对照项目中的 `src/test/java` 写真实测试，光看文档不够
3. **理解原则**：单元测试的核心是隔离和快速反馈，集成测试的核心是验证协作
4. **不要过度 Mock**：Mock 所有东西等于什么都没测，关键是找到合适的测试边界
5. **关联 Spring**：测试体系和 Spring 深度绑定，理解 IoC 容器有助于理解测试机制
