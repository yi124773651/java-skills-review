# Mockito 与 Mock 测试

> 面试考点：Mock 概念、Mockito 核心 API、stub/verify/ArgumentCaptor、BDD 风格、与 Spring 集成。

---

## 一、为什么需要 Mock？

### 1.1 问题场景

```
单元测试 UserService.createUser() 时：
  UserService → UserRepository（操作数据库）
             → EmailService（发送邮件）
             → CacheService（操作 Redis）

如果不 Mock：
  ❌ 需要真实数据库 → 慢，环境依赖
  ❌ 需要邮件服务器 → 不可控
  ❌ 需要 Redis → 环境依赖
  ❌ 测的不是 UserService 本身，而是整个链路
```

### 1.2 测试替身分类

| 类型 | 英文 | 说明 | 例子 |
|------|------|------|------|
| **Dummy** | Dummy | 仅填充参数，不实际使用 | 传入一个 null 对象占位 |
| **Stub** | Stub | 返回固定值，不关心调用情况 | `when(repo.findById(1)).thenReturn(user)` |
| **Mock** | Mock | 可以验证交互行为（是否调用、调用几次等） | `verify(repo).save(any())` |
| **Spy** | Spy | 部分 Mock，真实对象 + 覆盖部分方法 | `spy(realService)` |
| **Fake** | Fake | 简化的真实实现 | 内存版 Repository 替代数据库 |

---

## 二、Mockito 核心 API

### 2.1 创建 Mock

```java
// 方式一：注解（推荐）
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailService emailService;

    @InjectMocks  // 自动注入上面的 Mock 到被测对象
    private UserService userService;
}

// 方式二：手动创建
UserRepository mockRepo = Mockito.mock(UserRepository.class);
```

### 2.2 Stubbing（打桩 / 设定返回值）

```java
// 返回固定值
when(userRepository.findById(1L)).thenReturn(Optional.of(user));

// 返回不同值（按调用顺序）
when(userRepository.findById(anyLong()))
    .thenReturn(Optional.of(user1))   // 第一次调用
    .thenReturn(Optional.of(user2))   // 第二次调用
    .thenReturn(Optional.empty());    // 第三次及以后

// 抛异常
when(userRepository.findById(-1L))
    .thenThrow(new IllegalArgumentException("ID 不合法"));

// void 方法抛异常
doThrow(new RuntimeException("发送失败"))
    .when(emailService).sendEmail(anyString(), anyString());

// 执行自定义逻辑
when(userRepository.save(any(User.class)))
    .thenAnswer(invocation -> {
        User u = invocation.getArgument(0);
        u.setId(1L);  // 模拟数据库生成 ID
        return u;
    });
```

### 2.3 Verify（行为验证）

```java
// 验证方法是否被调用
verify(userRepository).save(any(User.class));

// 验证调用次数
verify(emailService, times(1)).sendEmail(anyString(), anyString());
verify(userRepository, never()).deleteById(anyLong());
verify(cacheService, atLeastOnce()).put(anyString(), any());
verify(cacheService, atMost(3)).get(anyString());

// 验证调用顺序
InOrder inOrder = inOrder(userRepository, emailService);
inOrder.verify(userRepository).save(any());       // 先保存
inOrder.verify(emailService).sendEmail(any(), any()); // 再发邮件

// 验证没有更多交互
verifyNoMoreInteractions(userRepository);

// 验证零交互
verifyNoInteractions(cacheService);
```

### 2.4 参数匹配器

```java
// 精确匹配
when(repo.findById(1L)).thenReturn(Optional.of(user));

// 通配匹配
when(repo.findById(anyLong())).thenReturn(Optional.of(user));
when(repo.findByName(anyString())).thenReturn(Collections.emptyList());
when(repo.save(any(User.class))).thenReturn(user);

// 自定义匹配
when(repo.findByAge(intThat(age -> age >= 18 && age <= 60)))
    .thenReturn(userList);

// ⚠️ 重要规则：如果一个参数用了匹配器，其他参数也必须用匹配器
// ❌ 错误
when(repo.findByNameAndAge("张三", anyInt())).thenReturn(user);
// ✅ 正确
when(repo.findByNameAndAge(eq("张三"), anyInt())).thenReturn(user);
```

### 2.5 ArgumentCaptor（参数捕获）

```java
@Captor
ArgumentCaptor<User> userCaptor;

@Test
void createUser_shouldSaveCorrectUser() {
    userService.createUser("张三", 25);

    // 捕获 save 方法接收到的参数
    verify(userRepository).save(userCaptor.capture());

    User savedUser = userCaptor.getValue();
    assertEquals("张三", savedUser.getName());
    assertEquals(25, savedUser.getAge());
    assertNotNull(savedUser.getCreateTime());
}

// 捕获多次调用的所有参数
verify(emailService, times(3)).sendEmail(stringCaptor.capture(), any());
List<String> allEmails = stringCaptor.getAllValues();
assertThat(allEmails).hasSize(3);
```

---

## 三、Spy（部分 Mock）

```java
// Spy = 真实对象 + 可以覆盖部分方法
@Spy
private UserService userService = new UserService();

@Test
void test() {
    // 真实调用
    userService.realMethod();  // 执行真实逻辑

    // 覆盖某个方法
    doReturn("mocked").when(userService).someMethod();

    // ⚠️ Spy 的 when 语法注意
    // ❌ when(spy.method()).thenReturn(value) → 会先执行真实方法再 Mock
    // ✅ doReturn(value).when(spy).method()  → 直接返回，不执行真实方法
}
```

### Mock vs Spy 对比

| 对比 | Mock | Spy |
|------|------|-----|
| 创建方式 | `@Mock` / `mock()` | `@Spy` / `spy()` |
| 默认行为 | 返回默认值（null/0/false） | 调用真实方法 |
| 覆盖方法 | `when(...).thenReturn(...)` | `doReturn(...).when(spy).method()` |
| 使用场景 | 完全隔离依赖 | 测试部分方法，保留真实逻辑 |

---

## 四、BDD 风格（Behavior-Driven Development）

```java
import static org.mockito.BDDMockito.*;

@Test
@DisplayName("创建用户 - 用户名已存在应抛异常")
void createUser_shouldThrow_whenNameExists() {
    // Given（准备）
    given(userRepository.existsByName("张三")).willReturn(true);

    // When（执行）& Then（验证）
    assertThatThrownBy(() -> userService.createUser("张三", 25))
        .isInstanceOf(BusinessException.class)
        .hasMessage("用户名已存在");

    // Then（行为验证）
    then(userRepository).should(never()).save(any());
    then(emailService).shouldHaveNoInteractions();
}
```

BDD Mockito API 映射：

| 标准 API | BDD API | 对应 |
|----------|---------|------|
| `when(...).thenReturn(...)` | `given(...).willReturn(...)` | 打桩 |
| `when(...).thenThrow(...)` | `given(...).willThrow(...)` | 打桩异常 |
| `verify(mock).method()` | `then(mock).should().method()` | 行为验证 |
| `verifyNoInteractions(mock)` | `then(mock).shouldHaveNoInteractions()` | 零交互 |

---

## 五、与 Spring 集成

### 5.1 @MockBean / @SpyBean

```java
@SpringBootTest
class UserServiceIntegrationTest {

    @MockBean  // 替换 Spring 容器中的 Bean
    private EmailService emailService;

    @SpyBean   // 部分 Mock Spring 容器中的 Bean
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Test
    void createUser_shouldNotSendEmail_whenTestEnv() {
        // emailService 已被 Mock，不会真正发邮件
        userService.createUser("张三", 25);
        verify(emailService).sendEmail(anyString(), anyString());
    }
}
```

### 5.2 @MockBean vs @Mock

| 对比 | @Mock | @MockBean |
|------|-------|-----------|
| 来源 | Mockito | Spring Boot Test |
| 作用域 | 当前测试类 | Spring 容器 |
| 注入方式 | @InjectMocks 构造注入 | 替换容器中同类型的 Bean |
| 容器启动 | 不需要 | 需要 @SpringBootTest |
| 性能 | 快（无需启动 Spring） | 慢（需启动 Spring，且替换后可能重启上下文） |
| 适用 | 纯单元测试 | 集成测试中 Mock 部分依赖 |

> **Spring Boot 3.4+ 推荐**：使用 `@MockitoBean` / `@MockitoSpyBean` 替代 `@MockBean` / `@SpyBean`。

---

## 六、常见陷阱

### 6.1 Mock final 类 / static 方法

```java
// Mockito 3.4+ 支持 Mock final 类（需要配置）
// 创建 src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
// 内容：mock-maker-inline

// Mockito 3.4+ Mock static 方法
try (MockedStatic<LocalDateTime> mocked = mockStatic(LocalDateTime.class)) {
    mocked.when(LocalDateTime::now).thenReturn(fixedTime);
    // 测试代码
}
// try 块结束后自动恢复
```

### 6.2 常见错误

```java
// ❌ Mock 后忘记打桩，返回默认值
@Mock UserRepository repo;
// repo.findById(1L) → 返回 null（不是 Optional.empty()）
// 应该：when(repo.findById(1L)).thenReturn(Optional.of(user));

// ❌ 参数匹配器混用
when(repo.findByNameAndAge("张三", anyInt())); // 编译通过但运行时报错
when(repo.findByNameAndAge(eq("张三"), anyInt())); // ✅

// ❌ 对 Spy 使用 when...thenReturn
when(spy.method()).thenReturn(value); // 会先执行真实方法！
doReturn(value).when(spy).method();  // ✅
```

---

## 七、面试真题

### Q1：Mock 和 Stub 有什么区别？

**Stub** 关注**状态验证**：设置返回值，测试被测对象的输出是否正确。
**Mock** 关注**行为验证**：验证方法是否被调用、调用几次、参数是否正确。
Mockito 框架中两者是融合的，同一个 Mock 对象既能 stub（when-thenReturn）也能 verify。

### Q2：@Mock 和 @MockBean 有什么区别？

`@Mock` 是 Mockito 原生注解，配合 `@InjectMocks` 做纯单元测试，不需要启动 Spring 容器。
`@MockBean` 是 Spring Boot Test 注解，会替换 Spring 容器中同类型的 Bean，用于集成测试中 Mock 特定依赖。

### Q3：什么时候用 Mock，什么时候不用？

- **适合 Mock**：外部服务（HTTP/MQ）、数据库（单元测试时）、第三方 SDK、不确定性行为（时间/随机）
- **不适合 Mock**：被测对象本身、简单的值对象/DTO、需要验证真实集成的场景

---

## 八、与其他知识点的关联

| 关联方向 | 说明 |
|----------|------|
| → [JUnit 5 核心](01-JUnit5核心与断言.md) | Mockito 在 JUnit 5 中通过 @ExtendWith(MockitoExtension.class) 集成 |
| → [Spring Boot 测试体系](03-SpringBoot测试体系.md) | @MockBean 是 Spring Boot Test 对 Mockito 的封装 |
| → [测试策略与分层测试](04-测试策略与分层测试.md) | Mock 粒度决定了测试所在的层级 |
