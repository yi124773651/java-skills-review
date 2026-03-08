package juc;

/**
 * ThreadLocal 线程本地变量 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. ThreadLocal 的作用与使用场景
 * 2. ThreadLocal 底层原理（ThreadLocalMap）
 * 3. ThreadLocal 内存泄漏问题与解决
 * 4. InheritableThreadLocal 父子线程传递
 * 5. ThreadLocal 在实际框架中的应用
 *
 * ThreadLocal 内部结构：
 *
 *   Thread 对象
 *   ┌─────────────────────────────────┐
 *   │  ThreadLocal.ThreadLocalMap     │
 *   │  ┌───────────────────────────┐  │
 *   │  │ Entry[] table             │  │
 *   │  │ ┌─────────┬─────────┐    │  │
 *   │  │ │ Key(弱引用) │ Value │    │  │
 *   │  │ │ ThreadLocal │ 实际值 │    │  │
 *   │  │ └─────────┴─────────┘    │  │
 *   │  └───────────────────────────┘  │
 *   └─────────────────────────────────┘
 *
 *   注意：Key 是 WeakReference<ThreadLocal>
 *         当 ThreadLocal 无强引用时, Key 会被GC
 *         但 Value 不会被GC → 内存泄漏！
 */

public class ThreadLocalDemo {

    // 定义 ThreadLocal 变量
    private static final ThreadLocal<String> userContext = new ThreadLocal<>();
    private static final ThreadLocal<Integer> requestId = ThreadLocal.withInitial(() -> 0);

    public static void main(String[] args) throws Exception {
        System.out.println("========== ThreadLocal 线程本地变量 ==========\n");

        testBasicUsage();
        testThreadIsolation();
        testInitialValue();
        testInheritableThreadLocal();
        testMemoryLeak();
        testRealWorldUsage();
        printSummary();
    }

    // ==================== 1. 基本用法 ====================
    public static void testBasicUsage() {
        System.out.println("--- 1. ThreadLocal 基本用法 ---");

        // set: 设置当前线程的值
        userContext.set("张三");
        System.out.println("  set 后 get: " + userContext.get()); // 张三

        // 修改
        userContext.set("李四");
        System.out.println("  修改后 get: " + userContext.get()); // 李四

        // remove: 移除当前线程的值（必须调用，防止内存泄漏！）
        userContext.remove();
        System.out.println("  remove 后 get: " + userContext.get()); // null

        System.out.println("  【重要】使用完毕后必须调用 remove()！\n");
    }

    // ==================== 2. 线程隔离性 ====================
    public static void testThreadIsolation() throws InterruptedException {
        System.out.println("--- 2. ThreadLocal 线程隔离性 ---");

        userContext.set("主线程的值");

        Thread t1 = new Thread(() -> {
            userContext.set("线程1的值");
            System.out.println("  [Thread-1] get: " + userContext.get());
            userContext.remove();
        });

        Thread t2 = new Thread(() -> {
            userContext.set("线程2的值");
            System.out.println("  [Thread-2] get: " + userContext.get());
            userContext.remove();
        });

        t1.start(); t2.start();
        t1.join(); t2.join();

        System.out.println("  [主线程] get: " + userContext.get()); // 不受子线程影响
        userContext.remove();
        System.out.println("  【原理】每个线程的 Thread 对象中有自己的 ThreadLocalMap\n");
    }

    // ==================== 3. 初始值 ====================
    public static void testInitialValue() {
        System.out.println("--- 3. ThreadLocal 初始值设置 ---");

        // 方式一：withInitial（推荐，JDK8+）
        ThreadLocal<String> tl1 = ThreadLocal.withInitial(() -> "默认值");
        System.out.println("  withInitial: " + tl1.get());
        tl1.remove();

        // 方式二：匿名类重写 initialValue
        ThreadLocal<Integer> tl2 = new ThreadLocal<Integer>() {
            @Override
            protected Integer initialValue() {
                return 42;
            }
        };
        System.out.println("  initialValue: " + tl2.get());
        tl2.remove();

        System.out.println("  【面试要点】withInitial 是 JDK8 加入的工厂方法，更简洁\n");
    }

    // ==================== 4. InheritableThreadLocal ====================
    public static void testInheritableThreadLocal() throws InterruptedException {
        System.out.println("--- 4. InheritableThreadLocal 父子线程传递 ---");

        // 普通 ThreadLocal: 子线程无法获取父线程的值
        ThreadLocal<String> normalTL = new ThreadLocal<>();
        normalTL.set("父线程值");

        // InheritableThreadLocal: 子线程可以继承父线程的值
        InheritableThreadLocal<String> inheritableTL = new InheritableThreadLocal<>();
        inheritableTL.set("父线程值(可继承)");

        Thread child = new Thread(() -> {
            System.out.println("  [子线程] ThreadLocal: " + normalTL.get());       // null
            System.out.println("  [子线程] InheritableTL: " + inheritableTL.get()); // 父线程值
            normalTL.remove();
            inheritableTL.remove();
        });
        child.start();
        child.join();

        normalTL.remove();
        inheritableTL.remove();

        System.out.println("  【注意】线程池场景下 InheritableThreadLocal 可能失效!");
        System.out.println("    原因: 线程复用，只在创建时继承父线程的值");
        System.out.println("    解决: 使用阿里 TransmittableThreadLocal(TTL)\n");
    }

    // ==================== 5. 内存泄漏问题 ====================
    public static void testMemoryLeak() {
        System.out.println("--- 5. ThreadLocal 内存泄漏问题 ---");

        System.out.println("  内存泄漏原因:");
        System.out.println("    1. ThreadLocalMap 的 Key 是 WeakReference<ThreadLocal>");
        System.out.println("    2. 当 ThreadLocal 对象无强引用时，Key 被GC回收");
        System.out.println("    3. 但 Value 仍被 Entry 强引用，无法回收");
        System.out.println("    4. 线程池中线程长期存活，Value 一直存在 → 内存泄漏");
        System.out.println();
        System.out.println("  ┌──────────────────────────────────────────────┐");
        System.out.println("  │  ThreadLocalMap.Entry                       │");
        System.out.println("  │  ┌─────────────────┬──────────────────────┐ │");
        System.out.println("  │  │ Key (弱引用)     │ Value (强引用)       │ │");
        System.out.println("  │  │ → null (被GC)   │ → 还活着! 泄漏!     │ │");
        System.out.println("  │  └─────────────────┴──────────────────────┘ │");
        System.out.println("  └──────────────────────────────────────────────┘");
        System.out.println();
        System.out.println("  解决方案:");
        System.out.println("    ★ 最佳实践: 使用完毕后在 finally 中调用 remove()");
        System.out.println("    ★ ThreadLocal 声明为 static final，避免被GC回收Key");

        // 正确用法示例
        System.out.println("\n  正确用法模板:");
        System.out.println("    private static final ThreadLocal<Xxx> TL = new ThreadLocal<>();");
        System.out.println("    try {");
        System.out.println("        TL.set(value);");
        System.out.println("        // 业务逻辑...");
        System.out.println("    } finally {");
        System.out.println("        TL.remove(); // 必须!");
        System.out.println("    }");
        System.out.println();
    }

    // ==================== 6. 实际应用场景 ====================
    public static void testRealWorldUsage() throws InterruptedException {
        System.out.println("--- 6. ThreadLocal 实际应用场景 ---");

        // 场景一：模拟 Web 请求上下文传递
        System.out.println("  场景一: Web请求上下文传递");
        simulateWebRequest("user-001", "/api/order");
        simulateWebRequest("user-002", "/api/product");

        // 场景二：SimpleDateFormat 线程安全
        System.out.println("  场景二: SimpleDateFormat 线程安全问题");
        System.out.println("    SimpleDateFormat 是非线程安全的");
        System.out.println("    方案1: 每次new（浪费资源）");
        System.out.println("    方案2: synchronized（性能差）");
        System.out.println("    方案3: ThreadLocal<SimpleDateFormat>（推荐）");
        System.out.println("    方案4: DateTimeFormatter（JDK8+，天然线程安全）");

        System.out.println("\n  常见框架中的 ThreadLocal 应用:");
        System.out.println("    • Spring: RequestContextHolder 存储请求信息");
        System.out.println("    • Spring: TransactionSynchronizationManager 事务管理");
        System.out.println("    • MyBatis: SqlSession 线程隔离");
        System.out.println("    • Dubbo: RpcContext 传递调用信息");
        System.out.println("    • Netty: FastThreadLocal 优化版\n");
    }

    private static final ThreadLocal<String> currentUser = new ThreadLocal<>();
    private static final ThreadLocal<String> currentPath = new ThreadLocal<>();

    private static void simulateWebRequest(String userId, String path) {
        // 模拟过滤器/拦截器设置上下文
        try {
            currentUser.set(userId);
            currentPath.set(path);

            // 模拟 Controller
            String user = currentUser.get();
            String requestPath = currentPath.get();
            System.out.println("    处理请求: user=" + user + ", path=" + requestPath);

            // 模拟 Service（不需要显式传参，直接从ThreadLocal获取）
            System.out.println("    Service层获取用户: " + currentUser.get());
        } finally {
            // 请求结束必须清除!（Filter/Interceptor的afterCompletion）
            currentUser.remove();
            currentPath.remove();
        }
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== ThreadLocal 面试总结 ==========");
        System.out.println("Q1: ThreadLocal 的原理？");
        System.out.println("  → 每个 Thread 持有自己的 ThreadLocalMap");
        System.out.println("  → ThreadLocalMap 的 Key 是 ThreadLocal 对象(弱引用)，Value 是实际值");
        System.out.println("  → 不同线程访问同一个 ThreadLocal，实际操作的是各自的 Map");

        System.out.println("Q2: ThreadLocal 为什么会内存泄漏？");
        System.out.println("  → Key 是弱引用，被GC后变为 null");
        System.out.println("  → 但 Value 是强引用，无法被回收");
        System.out.println("  → 线程池中线程长时间存活，导致 Value 一直占用内存");
        System.out.println("  → 解决: 用完后调用 remove()");

        System.out.println("Q3: ThreadLocal 和 synchronized 的区别？");
        System.out.println("  → synchronized: 多线程竞争同一资源，串行化访问");
        System.out.println("  → ThreadLocal: 每个线程一份副本，空间换时间，无竞争");

        System.out.println("Q4: InheritableThreadLocal 在线程池中的问题？");
        System.out.println("  → 线程复用导致只继承首次创建时的父线程值");
        System.out.println("  → 解决: 阿里开源 TransmittableThreadLocal(TTL)");

        System.out.println("Q5: ThreadLocal 的使用场景？");
        System.out.println("  → 请求上下文传递(Spring RequestContextHolder)");
        System.out.println("  → 数据库连接/事务管理(每个线程独立Connection)");
        System.out.println("  → 线程不安全对象的隔离(SimpleDateFormat)");
    }
}
