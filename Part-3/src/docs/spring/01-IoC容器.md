# Spring IoC 容器核心知识

## 一、什么是 IoC（控制反转）

**IoC (Inversion of Control)** 是一种设计思想，将对象的创建和依赖关系的管理从程序代码中转移到外部容器。

### 传统方式 vs IoC

```java
// 传统方式：主动 new 依赖
public class UserService {
    private UserDao userDao = new UserDaoImpl(); // 强耦合
}

// IoC 方式：容器注入依赖
public class UserService {
    @Autowired
    private UserDao userDao; // 松耦合，由容器注入
}
```

**核心本质**：控制权从应用程序代码反转到了外部容器。

---

## 二、DI（依赖注入）的三种方式

### 1. 构造器注入（推荐）

```java
@Service
public class UserService {
    private final UserDao userDao;

    @Autowired // Spring 4.3+ 单构造器可省略
    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }
}
```

**优点**：
- 依赖不可变（final 字段）
- 依赖不为 null（构造时强制传入）
- 完全初始化的状态（构造完成即可用）
- 便于单元测试

### 2. Setter 注入

```java
@Service
public class UserService {
    private UserDao userDao;

    @Autowired
    public void setUserDao(UserDao userDao) {
        this.userDao = userDao;
    }
}
```

**适用场景**：可选依赖，允许依赖后续被重新配置。

### 3. 字段注入（不推荐）

```java
@Service
public class UserService {
    @Autowired
    private UserDao userDao;
}
```

**缺点**：
- 无法声明为 final
- 无法脱离 IoC 容器进行单元测试
- 隐藏了类的依赖关系

> **面试高频考点**：Spring 官方推荐构造器注入，因为它保证了不可变性和完全初始化。

---

## 三、IoC 容器的两大核心接口

### 1. BeanFactory

- Spring 的最底层接口，提供最基本的 IoC 功能
- **懒加载**：Bean 在首次 getBean() 时才创建
- 接口定义在 `org.springframework.beans.factory.BeanFactory`

### 2. ApplicationContext

- BeanFactory 的子接口，功能更强大
- **预加载**：容器启动时就创建所有单例 Bean
- 额外支持：国际化（i18n）、事件发布、AOP 集成、资源加载等

```
BeanFactory
  └── ApplicationContext
        ├── ClassPathXmlApplicationContext
        ├── FileSystemXmlApplicationContext
        ├── AnnotationConfigApplicationContext
        └── GenericWebApplicationContext
```

> **面试考点**：BeanFactory vs ApplicationContext 的区别？
> - BeanFactory 延迟加载，ApplicationContext 预加载
> - ApplicationContext 是 BeanFactory 的超集，增加了企业级功能
> - 实际开发中几乎都使用 ApplicationContext

---

## 四、@Autowired 注入原理

### 注入流程

1. **按类型查找**（byType）→ 容器中查找匹配的 Bean
2. 如果找到多个同类型 Bean → **按名称匹配**（byName，用字段名匹配 Bean 名称）
3. 还是无法确定 → 报 `NoUniqueBeanDefinitionException`

### 解决多个同类型 Bean 的冲突

```java
// 方式 1：@Primary 标注优先 Bean
@Primary
@Repository
public class MysqlUserDao implements UserDao { }

// 方式 2：@Qualifier 指定名称
@Autowired
@Qualifier("mysqlUserDao")
private UserDao userDao;

// 方式 3：字段名与 Bean 名一致
@Autowired
private UserDao mysqlUserDao; // 自动匹配名为 mysqlUserDao 的 Bean
```

---

## 五、@Resource vs @Autowired

| 特性 | @Autowired | @Resource |
|------|-----------|-----------|
| 来源 | Spring 框架 | JSR-250（Java 标准） |
| 注入方式 | 先 byType，后 byName | 先 byName，后 byType |
| 支持 @Qualifier | 支持 | 不支持（用 name 属性） |
| 支持 required=false | 支持 | 不支持 |

```java
@Resource(name = "mysqlUserDao")
private UserDao userDao;
```

---

## 六、Spring 容器启动流程（简化版）

```
1. 加载配置（XML / 注解 / JavaConfig）
2. 解析为 BeanDefinition（Bean 的元数据描述）
3. BeanFactoryPostProcessor 处理（修改 BeanDefinition）
4. 实例化 Bean（反射调用构造器）
5. 属性填充（依赖注入）
6. BeanPostProcessor#postProcessBeforeInitialization
7. 初始化方法（@PostConstruct / InitializingBean / init-method）
8. BeanPostProcessor#postProcessAfterInitialization（AOP 代理在此生成）
9. Bean 就绪，放入单例池
10. 容器关闭时调用销毁方法（@PreDestroy / DisposableBean / destroy-method）
```

> 这个流程与 Bean 生命周期紧密关联，详见 [03-Bean生命周期.md](03-Bean生命周期.md)

---

## 七、常见面试题

1. **什么是 Spring IoC？和 DI 的关系？**
   - IoC 是一种设计思想（控制反转），DI 是 IoC 的具体实现方式（依赖注入）

2. **为什么推荐构造器注入？**
   - 不可变、非空、完全初始化、方便测试

3. **BeanFactory 和 ApplicationContext 区别？**
   - 懒加载 vs 预加载，ApplicationContext 功能更丰富

4. **@Autowired 注入失败的常见原因？**
   - 接口多个实现未指定、Bean 未被扫描到、循环依赖
