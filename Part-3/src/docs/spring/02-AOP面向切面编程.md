# Spring AOP 面向切面编程

## 一、AOP 核心概念

**AOP (Aspect-Oriented Programming)** 是对 OOP 的补充，将横切关注点（如日志、事务、安全）从业务代码中分离出来。

### 核心术语

| 术语 | 说明 | 类比 |
|------|------|------|
| **Aspect（切面）** | 横切关注点的模块化（一个类） | 日志切面、事务切面 |
| **JoinPoint（连接点）** | 程序执行的某个点（方法调用、异常抛出） | 可以插入逻辑的位置 |
| **Pointcut（切入点）** | 匹配 JoinPoint 的表达式 | 定义"在哪里"切入 |
| **Advice（通知/增强）** | 在 JoinPoint 上执行的动作 | 定义"做什么" |
| **Target（目标对象）** | 被代理的原始对象 | 业务类本身 |
| **Proxy（代理对象）** | AOP 创建的代理 | 包装了增强逻辑的对象 |
| **Weaving（织入）** | 将 Aspect 应用到 Target 的过程 | 编译时/加载时/运行时 |

---

## 二、五种通知类型

```java
@Aspect
@Component
public class LogAspect {

    // 1. 前置通知：方法执行前
    @Before("execution(* com.example.service.*.*(..))")
    public void before(JoinPoint jp) {
        System.out.println("方法调用前: " + jp.getSignature().getName());
    }

    // 2. 后置通知：方法正常返回后
    @AfterReturning(pointcut = "execution(* com.example.service.*.*(..))",
                    returning = "result")
    public void afterReturning(JoinPoint jp, Object result) {
        System.out.println("方法返回: " + result);
    }

    // 3. 异常通知：方法抛出异常时
    @AfterThrowing(pointcut = "execution(* com.example.service.*.*(..))",
                   throwing = "ex")
    public void afterThrowing(JoinPoint jp, Exception ex) {
        System.out.println("方法异常: " + ex.getMessage());
    }

    // 4. 最终通知：方法执行后（无论是否异常，类似 finally）
    @After("execution(* com.example.service.*.*(..))")
    public void after(JoinPoint jp) {
        System.out.println("方法结束");
    }

    // 5. 环绕通知：最强大，可控制是否执行目标方法
    @Around("execution(* com.example.service.*.*(..))")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = pjp.proceed(); // 执行目标方法
        long cost = System.currentTimeMillis() - start;
        System.out.println("耗时: " + cost + "ms");
        return result;
    }
}
```

### 执行顺序（Spring 5.2.7+）

```
@Around (前半段)
  → @Before
    → 目标方法
  → @AfterReturning / @AfterThrowing
  → @After
@Around (后半段)
```

> **注意**：Spring 5.2.7 之前 @After 在 @AfterReturning 之前执行，之后版本修正了这个顺序。

---

## 三、切入点表达式

### execution 表达式（最常用）

```
execution(修饰符? 返回类型 包名.类名.方法名(参数类型) 异常?)
```

```java
// 匹配 service 包下所有类的所有方法
execution(* com.example.service.*.*(..))

// 匹配所有 public 方法
execution(public * *(..))

// 匹配所有以 save 开头的方法
execution(* save*(..))

// 匹配参数为 String 的方法
execution(* *(String))
```

### 其他表达式

```java
// @annotation: 匹配带有指定注解的方法
@Around("@annotation(com.example.annotation.Log)")

// within: 匹配指定类型内的所有方法
@Before("within(com.example.service.*)")

// @within: 匹配带有指定注解的类的所有方法
@Before("@within(org.springframework.stereotype.Service)")

// bean: 匹配指定名称的 Bean 的所有方法
@Before("bean(userService)")
```

---

## 四、JDK 动态代理 vs CGLIB 代理

这是 **最高频面试题** 之一：

| 特性 | JDK 动态代理 | CGLIB 代理 |
|------|-------------|-----------|
| **原理** | 基于接口，实现 InvocationHandler | 基于继承，生成目标类的子类 |
| **要求** | 目标类必须实现接口 | 目标类不能是 final |
| **性能** | 创建快，调用稍慢 | 创建慢，调用快 |
| **Spring 默认** | — | Spring Boot 2.x+ 默认 CGLIB |

### JDK 动态代理核心代码

```java
public class JdkProxy implements InvocationHandler {
    private Object target;

    public Object createProxy(Object target) {
        this.target = target;
        return Proxy.newProxyInstance(
            target.getClass().getClassLoader(),
            target.getClass().getInterfaces(),
            this
        );
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        System.out.println("增强逻辑-前");
        Object result = method.invoke(target, args); // 反射调用原方法
        System.out.println("增强逻辑-后");
        return result;
    }
}
```

### CGLIB 代理核心原理

```java
// CGLIB 通过生成目标类的子类来实现代理
// 使用 ASM 字节码框架动态生成子类
public class CglibProxy implements MethodInterceptor {
    public Object createProxy(Class<?> targetClass) {
        Enhancer enhancer = new Enhancer();
        enhancer.setSuperclass(targetClass);
        enhancer.setCallback(this);
        return enhancer.create();
    }

    @Override
    public Object intercept(Object obj, Method method, Object[] args,
                           MethodProxy proxy) throws Throwable {
        System.out.println("增强逻辑-前");
        Object result = proxy.invokeSuper(obj, args); // 调用父类方法
        System.out.println("增强逻辑-后");
        return result;
    }
}
```

### Spring 的选择策略

```
目标类实现了接口？
  ├── 是 → Spring 5.x 默认仍使用 JDK 代理（可配置）
  └── 否 → 使用 CGLIB 代理

Spring Boot 2.x+ 默认：
  └── 全部使用 CGLIB（spring.aop.proxy-target-class=true）
```

---

## 五、AOP 失效场景（重要）

### 1. 内部方法调用（this 调用）

```java
@Service
public class UserService {
    public void methodA() {
        this.methodB(); // AOP 失效！直接调用 this，不走代理
    }

    @Transactional
    public void methodB() {
        // 事务不生效
    }
}
```

**解决方案**：
```java
// 方案 1：注入自身
@Autowired
private UserService self;
public void methodA() {
    self.methodB(); // 走代理
}

// 方案 2：从 ApplicationContext 获取代理对象
@Autowired
private ApplicationContext ctx;
public void methodA() {
    ctx.getBean(UserService.class).methodB();
}

// 方案 3：AopContext（需开启 exposeProxy）
@EnableAspectJAutoProxy(exposeProxy = true)
public void methodA() {
    ((UserService) AopContext.currentProxy()).methodB();
}
```

### 2. 其他失效场景

- 方法是 **private/final/static** 的（CGLIB 无法代理）
- 目标类没有被 Spring 管理（不是 Bean）
- 异常被 catch 吞掉（@Transactional 感知不到异常）

---

## 六、常见面试题

1. **Spring AOP 和 AspectJ 的区别？**
   - Spring AOP 是运行时代理（仅支持方法级别），AspectJ 是编译时/加载时织入（更强大，支持字段、构造器等）
   - Spring AOP 更简单，AspectJ 更完整

2. **JDK 代理和 CGLIB 的区别？Spring Boot 默认用哪个？**
   - JDK 基于接口，CGLIB 基于继承；Spring Boot 2.x+ 默认 CGLIB

3. **AOP 在 Spring 中的应用场景？**
   - @Transactional 事务、@Async 异步、@Cacheable 缓存、日志、权限、性能监控

4. **为什么内部调用 AOP 会失效？如何解决？**
   - this 调用不走代理对象；注入自身/AopContext/ApplicationContext
