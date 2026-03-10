# JUnit 5 核心与断言

> 面试考点：JUnit 5 架构、生命周期回调、常用注解、断言体系、参数化测试。

---

## 一、JUnit 5 架构

### 1.1 模块组成

```
JUnit 5 = JUnit Platform + JUnit Jupiter + JUnit Vintage
           │                 │                 │
           │                 │                 └── 兼容 JUnit 3/4
           │                 └── 新的编程模型 + 扩展模型（核心）
           └── 测试运行基础设施（IDE/构建工具集成）
```

| 模块 | 作用 | Maven 坐标 |
|------|------|-----------|
| **Platform** | 启动测试框架的基础，定义 TestEngine API | `junit-platform-launcher` |
| **Jupiter** | JUnit 5 的编程模型和扩展模型 | `junit-jupiter` |
| **Vintage** | 向后兼容 JUnit 3/4 | `junit-vintage-engine` |

### 1.2 Maven 依赖

```xml
<!-- Spring Boot 项目已自动包含 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope>
</dependency>

<!-- 或单独引入 JUnit 5 -->
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.10.2</version>
    <scope>test</scope>
</dependency>
```

---

## 二、核心注解

### 2.1 测试声明注解

| 注解 | 作用 | 说明 |
|------|------|------|
| `@Test` | 标记测试方法 | 不需要 public（JUnit 5 与 JUnit 4 的区别） |
| `@DisplayName` | 自定义测试显示名称 | 支持中文、emoji |
| `@Disabled` | 禁用测试 | 等价于 JUnit 4 的 `@Ignore` |
| `@Tag` | 标记测试分组 | 用于过滤执行，如 `@Tag("slow")` |
| `@Nested` | 嵌套测试类 | 支持内部类组织测试，表达测试层级关系 |

### 2.2 生命周期注解

```
┌─────────────────────────────────────────┐
│ @BeforeAll（类级别，static）             │   ← 初始化共享资源
│                                         │
│   ┌─────────────────────────────────┐   │
│   │ @BeforeEach                     │   │   ← 每个测试前执行
│   │                                 │   │
│   │   @Test (testMethod1)           │   │
│   │                                 │   │
│   │ @AfterEach                      │   │   ← 每个测试后执行
│   └─────────────────────────────────┘   │
│                                         │
│   ┌─────────────────────────────────┐   │
│   │ @BeforeEach                     │   │
│   │                                 │   │
│   │   @Test (testMethod2)           │   │
│   │                                 │   │
│   │ @AfterEach                      │   │
│   └─────────────────────────────────┘   │
│                                         │
│ @AfterAll（类级别，static）              │   ← 清理共享资源
└─────────────────────────────────────────┘
```

```java
class UserServiceTest {

    @BeforeAll
    static void initAll() {
        // 类级别初始化，只执行一次
    }

    @BeforeEach
    void init() {
        // 每个测试方法执行前调用
    }

    @Test
    @DisplayName("创建用户应返回用户ID")
    void createUser_shouldReturnUserId() {
        // ...
    }

    @AfterEach
    void tearDown() {
        // 每个测试方法执行后调用
    }

    @AfterAll
    static void tearDownAll() {
        // 类级别清理，只执行一次
    }
}
```

### 2.3 JUnit 4 vs JUnit 5 注解对比

| JUnit 4 | JUnit 5 | 说明 |
|----------|---------|------|
| `@Test` | `@Test` | JUnit 5 不在 `@Test` 上设置 expected/timeout |
| `@Before` | `@BeforeEach` | |
| `@After` | `@AfterEach` | |
| `@BeforeClass` | `@BeforeAll` | |
| `@AfterClass` | `@AfterAll` | |
| `@Ignore` | `@Disabled` | |
| `@Category` | `@Tag` | |
| `@RunWith` | `@ExtendWith` | JUnit 5 用扩展模型替代 Runner |
| `@Rule` | `@ExtendWith` | 统一用扩展模型 |

---

## 三、断言体系

### 3.1 JUnit Jupiter 内置断言

```java
import static org.junit.jupiter.api.Assertions.*;

// 基础断言
assertEquals(expected, actual);
assertEquals(expected, actual, "失败消息");
assertNotEquals(unexpected, actual);

// 布尔断言
assertTrue(condition);
assertFalse(condition);

// 空值断言
assertNull(object);
assertNotNull(object);

// 同一对象
assertSame(expected, actual);       // == 比较
assertNotSame(unexpected, actual);

// 异常断言（JUnit 5 新特性，替代 @Test(expected=...)）
assertThrows(IllegalArgumentException.class, () -> {
    service.createUser(null);
});

// 带返回值的异常断言
IllegalArgumentException ex = assertThrows(
    IllegalArgumentException.class,
    () -> service.createUser(null)
);
assertEquals("用户名不能为空", ex.getMessage());

// 超时断言
assertTimeout(Duration.ofSeconds(2), () -> {
    service.heavyComputation();
});

// 分组断言（不会短路，全部执行）
assertAll("用户信息校验",
    () -> assertEquals("张三", user.getName()),
    () -> assertEquals(25, user.getAge()),
    () -> assertNotNull(user.getEmail())
);
```

### 3.2 AssertJ（更流畅的断言库）

```java
import static org.assertj.core.api.Assertions.*;

// 链式调用，可读性更好
assertThat(user.getName())
    .isNotNull()
    .isEqualTo("张三")
    .startsWith("张");

// 集合断言
assertThat(userList)
    .hasSize(3)
    .extracting(User::getName)
    .containsExactly("张三", "李四", "王五");

// 异常断言
assertThatThrownBy(() -> service.createUser(null))
    .isInstanceOf(IllegalArgumentException.class)
    .hasMessageContaining("不能为空");

// 数值断言
assertThat(result).isBetween(1, 100);
assertThat(price).isCloseTo(9.99, within(0.01));
```

> **面试建议**：Spring Boot Starter Test 默认包含 AssertJ，生产项目推荐使用。

---

## 四、参数化测试

### 4.1 @ValueSource

```java
@ParameterizedTest
@DisplayName("判断正整数")
@ValueSource(ints = {1, 5, 100, Integer.MAX_VALUE})
void isPositive_shouldReturnTrue(int number) {
    assertTrue(number > 0);
}

@ParameterizedTest
@ValueSource(strings = {"", "  ", "\t"})
void isBlank_shouldReturnTrue(String input) {
    assertTrue(input.isBlank());
}
```

### 4.2 @CsvSource

```java
@ParameterizedTest
@CsvSource({
    "1, 1, 2",
    "2, 3, 5",
    "100, 200, 300"
})
void add_shouldReturnSum(int a, int b, int expected) {
    assertEquals(expected, calculator.add(a, b));
}
```

### 4.3 @MethodSource

```java
@ParameterizedTest
@MethodSource("provideUsers")
void createUser_shouldSucceed(String name, int age) {
    User user = service.createUser(name, age);
    assertNotNull(user.getId());
}

static Stream<Arguments> provideUsers() {
    return Stream.of(
        Arguments.of("张三", 25),
        Arguments.of("李四", 30),
        Arguments.of("王五", 18)
    );
}
```

### 4.4 @EnumSource

```java
@ParameterizedTest
@EnumSource(value = OrderStatus.class, names = {"PENDING", "PROCESSING"})
void isActive_shouldReturnTrue(OrderStatus status) {
    assertTrue(status.isActive());
}
```

---

## 五、条件执行

```java
// 操作系统条件
@EnabledOnOs(OS.LINUX)
@DisabledOnOs(OS.WINDOWS)

// JRE 版本条件
@EnabledOnJre(JRE.JAVA_17)
@EnabledForJreRange(min = JRE.JAVA_11, max = JRE.JAVA_21)

// 环境变量/系统属性条件
@EnabledIfEnvironmentVariable(named = "ENV", matches = "prod")
@EnabledIfSystemProperty(named = "os.arch", matches = ".*64.*")

// 自定义条件
@EnabledIf("customCondition")
boolean customCondition() {
    return LocalDateTime.now().getHour() < 18;
}
```

---

## 六、测试执行顺序

```java
// 方法排序
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class OrderedTest {

    @Test @Order(1)
    void createUser() { }

    @Test @Order(2)
    void findUser() { }

    @Test @Order(3)
    void deleteUser() { }
}

// 其他排序策略
@TestMethodOrder(MethodOrderer.DisplayName.class)    // 按显示名排序
@TestMethodOrder(MethodOrderer.MethodName.class)     // 按方法名排序
@TestMethodOrder(MethodOrderer.Random.class)         // 随机顺序
```

> **最佳实践**：单元测试不应依赖执行顺序。`@Order` 通常用于集成测试。

---

## 七、嵌套测试

```java
@DisplayName("用户服务测试")
class UserServiceTest {

    @Nested
    @DisplayName("创建用户")
    class CreateUser {

        @Test
        @DisplayName("正常创建")
        void shouldCreateSuccessfully() { }

        @Test
        @DisplayName("用户名为空时应抛异常")
        void shouldThrowWhenNameIsNull() { }
    }

    @Nested
    @DisplayName("查询用户")
    class FindUser {

        @Test
        @DisplayName("根据ID查询")
        void shouldFindById() { }

        @Test
        @DisplayName("查询不存在的ID应返回空")
        void shouldReturnEmptyForNonExistentId() { }
    }
}
```

输出效果：
```
用户服务测试
├── 创建用户
│   ├── ✅ 正常创建
│   └── ✅ 用户名为空时应抛异常
└── 查询用户
    ├── ✅ 根据ID查询
    └── ✅ 查询不存在的ID应返回空
```

---

## 八、扩展模型（Extension）

JUnit 5 用统一的扩展模型替代了 JUnit 4 的 Runner + Rule 机制。

```java
// 自定义扩展：记录测试耗时
public class TimingExtension implements BeforeTestExecutionCallback, AfterTestExecutionCallback {

    private static final Logger log = LoggerFactory.getLogger(TimingExtension.class);

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        getStore(context).put("start", System.currentTimeMillis());
    }

    @Override
    public void afterTestExecution(ExtensionContext context) {
        long start = getStore(context).get("start", long.class);
        long duration = System.currentTimeMillis() - start;
        log.info("{} 耗时: {} ms", context.getDisplayName(), duration);
    }

    private ExtensionContext.Store getStore(ExtensionContext context) {
        return context.getStore(ExtensionContext.Namespace.create(getClass(), context.getRequiredTestMethod()));
    }
}

// 使用
@ExtendWith(TimingExtension.class)
class MyTest { }
```

常用扩展接口：

| 接口 | 时机 |
|------|------|
| `BeforeAllCallback` | 所有测试前 |
| `BeforeEachCallback` | 每个测试前 |
| `BeforeTestExecutionCallback` | 测试执行前（在 @BeforeEach 之后） |
| `AfterTestExecutionCallback` | 测试执行后（在 @AfterEach 之前） |
| `AfterEachCallback` | 每个测试后 |
| `AfterAllCallback` | 所有测试后 |
| `ParameterResolver` | 注入测试方法参数 |
| `TestInstancePostProcessor` | 测试实例创建后 |

---

## 九、面试真题

### Q1：JUnit 4 和 JUnit 5 有什么区别？

| 维度 | JUnit 4 | JUnit 5 |
|------|---------|---------|
| 架构 | 单模块 | 三模块（Platform + Jupiter + Vintage） |
| 注解 | @Before/@After | @BeforeEach/@AfterEach |
| 异常测试 | `@Test(expected=...)` | `assertThrows()` |
| 扩展 | @RunWith + @Rule | 统一的 @ExtendWith |
| 参数化 | @Parameterized（Runner） | @ParameterizedTest + 多种 Source |
| 嵌套测试 | 不支持 | @Nested |
| 条件执行 | 不支持（或 Assume） | @EnabledIf 等丰富注解 |
| 最低 Java | Java 5 | Java 8+ |

### Q2：assertAll 有什么用？

普通断言遇到第一个失败就停止，后续断言不会执行。`assertAll` 会执行所有断言，一次性报告所有失败项，避免"修一个跑一次"的问题。

### Q3：@ExtendWith 和 @SpringBootTest 是什么关系？

`@SpringBootTest` 内部使用了 `@ExtendWith(SpringExtension.class)`，SpringExtension 是 Spring 对 JUnit 5 扩展模型的实现，负责启动 Spring 容器和依赖注入。

---

## 十、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [Mockito 与 Mock 测试](02-Mockito与Mock测试.md) | 单元测试中隔离依赖的核心工具 |
| → [Spring Boot 测试体系](03-SpringBoot测试体系.md) | @SpringBootTest = @ExtendWith + Spring 容器 |
| → [测试策略与分层测试](04-测试策略与分层测试.md) | JUnit 5 的 @Tag 用于分层执行 |
