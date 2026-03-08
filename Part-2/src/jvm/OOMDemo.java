package jvm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 常见 OOM 场景与排查 — 面试 + 工作高频
 *
 * 面试核心考点：
 * 1. 各种 OOM 的类型和触发条件
 * 2. 堆溢出 vs 栈溢出的区别
 * 3. 内存泄漏 vs 内存溢出的区别
 * 4. 每种 OOM 的排查思路和解决方案
 *
 * OOM 类型全景：
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │ 异常类型                              │ 区域      │ 常见原因       │
 * ├───────────────────────────────────────┼──────────┼───────────────┤
 * │ Java heap space                       │ 堆       │ 对象过多/泄漏 │
 * │ GC overhead limit exceeded            │ 堆       │ GC回收效率低  │
 * │ StackOverflowError                    │ 栈       │ 递归过深      │
 * │ unable to create new native thread    │ 栈       │ 线程创建过多  │
 * │ Metaspace                             │ 元空间   │ 类加载过多    │
 * │ Direct buffer memory                  │ 直接内存 │ NIO缓冲区泄漏 │
 * │ Requested array size exceeds VM limit │ 堆       │ 数组过大      │
 * └───────────────────────────────────────┴──────────┴───────────────┘
 *
 * ⚠️ 注意：本类中的演示方法会真正触发 OOM/StackOverflow
 *    每个方法都被 try-catch 保护，但运行时仍可能影响 JVM 状态
 *    建议通过阅读代码和注释学习，按需单独运行测试
 */
public class OOMDemo {

    public static void main(String[] args) {
        System.out.println("========== 常见 OOM 场景与排查 ==========\n");

        // 注意：以下方法会真正触发 OOM，默认只打印说明
        // 如需实际运行，取消对应方法调用的注释

        testHeapOOM();
        testGCOverheadLimit();
        testStackOverflow();
        testThreadOOM();
        testMetaspaceOOM();
        testDirectMemoryOOM();
        testMemoryLeakVsOverflow();
        testPreventionStrategy();
        printSummary();
    }

    // ==================== 1. 堆溢出 (Java heap space) ====================
    static void testHeapOOM() {
        System.out.println("--- 1. java.lang.OutOfMemoryError: Java heap space ---");

        System.out.println("  触发条件：堆内存不足以分配新对象，且 GC 后仍无法腾出空间");
        System.out.println();
        System.out.println("  演示代码（-Xmx20m 运行）：");
        System.out.println("    List<byte[]> list = new ArrayList<>();");
        System.out.println("    while (true) {");
        System.out.println("        list.add(new byte[1024 * 1024]); // 每次 1MB");
        System.out.println("    }");
        System.out.println();

        System.out.println("  常见原因：");
        System.out.println("    1. 堆大小设置过小（-Xmx 不够）");
        System.out.println("    2. 内存泄漏（对象不断累积，无法被 GC 回收）");
        System.out.println("    3. 一次性加载大量数据（不分页查询数据库、大文件全量读取）");
        System.out.println("    4. 大量创建对象的死循环");
        System.out.println();

        System.out.println("  排查方案：");
        System.out.println("    1. 加 -XX:+HeapDumpOnOutOfMemoryError 获取 dump");
        System.out.println("    2. MAT 分析：Leak Suspects → Dominator Tree");
        System.out.println("    3. 区分是内存泄漏还是堆太小");
        System.out.println("       - 泄漏：找到引用链修复代码");
        System.out.println("       - 堆小：调大 -Xmx");

        System.out.println("  【面试要点】堆OOM是最常见的OOM，分析dump是核心排查手段");
        System.out.println();
    }

    // ==================== 2. GC 开销超限 ====================
    static void testGCOverheadLimit() {
        System.out.println("--- 2. java.lang.OutOfMemoryError: GC overhead limit exceeded ---");

        System.out.println("  触发条件：GC 占用 98% 以上时间，却只回收了不到 2% 的内存");
        System.out.println();
        System.out.println("  演示代码（-Xmx10m 运行）：");
        System.out.println("    Map<Integer, String> map = new HashMap<>();");
        System.out.println("    for (int i = 0; ; i++) {");
        System.out.println("        map.put(i, \"value-\" + i);  // 持续增长，GC回收效率极低");
        System.out.println("    }");
        System.out.println();

        System.out.println("  和 heap space 的区别：");
        System.out.println("    - heap space：一次分配就超出可用内存");
        System.out.println("    - GC overhead：内存勉强够用但大部分时间在做 GC");
        System.out.println();

        System.out.println("  排查方案：");
        System.out.println("    1. 同 heap space 排查思路");
        System.out.println("    2. 检查是否有缓存只增不删（如 HashMap 不断 put）");
        System.out.println("    3. 关闭此检查：-XX:-UseGCOverheadLimit（不推荐，治标不治本）");

        System.out.println("  【面试要点】本质还是内存不够，只是表现为GC效率低");
        System.out.println();
    }

    // ==================== 3. 栈溢出 ====================
    static void testStackOverflow() {
        System.out.println("--- 3. java.lang.StackOverflowError ---");

        System.out.println("  触发条件：线程栈深度超过 -Xss 限制");
        System.out.println();

        // 实际演示
        int depth = 0;
        try {
            depth = stackOverflowTest(0);
        } catch (StackOverflowError e) {
            System.out.println("  StackOverflowError! 递归深度: " + depth);
        }

        System.out.println();
        System.out.println("  常见原因：");
        System.out.println("    1. 无终止条件的递归");
        System.out.println("    2. 递归深度过大（解析超深 JSON / 超长链表）");
        System.out.println("    3. 方法调用链过长");
        System.out.println();

        System.out.println("  解决方案：");
        System.out.println("    1. 检查递归终止条件");
        System.out.println("    2. 递归改迭代（尾递归优化 JVM 不支持，需手动改）");
        System.out.println("    3. 增大栈大小 -Xss（治标不治本）");

        System.out.println("  【面试要点】StackOverflowError 不是 OOM，是 Error 的子类");
        System.out.println();
    }

    static int stackOverflowTest(int depth) {
        return stackOverflowTest(depth + 1);
    }

    // ==================== 4. 无法创建新线程 ====================
    static void testThreadOOM() {
        System.out.println("--- 4. java.lang.OutOfMemoryError: unable to create new native thread ---");

        System.out.println("  触发条件：系统无法再创建新的 OS 线程");
        System.out.println();
        System.out.println("  演示代码（⚠️ 不要轻易运行！可能导致系统卡死）：");
        System.out.println("    while (true) {");
        System.out.println("        new Thread(() -> {");
        System.out.println("            try { Thread.sleep(Long.MAX_VALUE); } catch (Exception e) {}");
        System.out.println("        }).start();");
        System.out.println("    }");
        System.out.println();

        System.out.println("  线程数限制因素：");
        System.out.println("    - 操作系统限制：ulimit -u（Linux 用户最大进程数）");
        System.out.println("    - JVM 栈大小：-Xss 越大，能创建的线程越少");
        System.out.println("    - 公式：可创建线程数 ≈ (物理内存 - 堆 - 方法区) / Xss");
        System.out.println();

        System.out.println("  解决方案：");
        System.out.println("    1. 使用线程池控制线程数量（最佳方案）");
        System.out.println("    2. 减小 -Xss（如 256k）");
        System.out.println("    3. 减小堆大小，留更多内存给线程栈");
        System.out.println("    4. 增大 OS 限制：ulimit -u 65535");
        System.out.println("    5. Java 21+：使用虚拟线程替代平台线程");

        System.out.println("  【面试要点】线程OOM通常是没用线程池导致的，生产必须用线程池");
        System.out.println();
    }

    // ==================== 5. 元空间溢出 ====================
    static void testMetaspaceOOM() {
        System.out.println("--- 5. java.lang.OutOfMemoryError: Metaspace ---");

        System.out.println("  触发条件：加载的类元数据超过 -XX:MaxMetaspaceSize");
        System.out.println();
        System.out.println("  演示代码（-XX:MaxMetaspaceSize=10m 运行）：");
        System.out.println("    // 使用 CGLIB 或 Javassist 动态生成大量类");
        System.out.println("    while (true) {");
        System.out.println("        Enhancer enhancer = new Enhancer();");
        System.out.println("        enhancer.setSuperclass(OOMDemo.class);");
        System.out.println("        enhancer.setCallback((MethodInterceptor) (o, m, a, p) -> p.invokeSuper(o, a));");
        System.out.println("        enhancer.create();");
        System.out.println("    }");
        System.out.println();

        System.out.println("  常见原因：");
        System.out.println("    1. 动态代理生成大量类（CGLIB / Javassist / ASM）");
        System.out.println("    2. 大量 JSP 编译（每个 JSP 编译为一个类）");
        System.out.println("    3. 频繁热部署（类加载器泄漏，旧类无法卸载）");
        System.out.println("    4. 大量使用反射（反射生成的委托类）");
        System.out.println("    5. Lambda 表达式生成的内部类（极端情况）");
        System.out.println();

        System.out.println("  解决方案：");
        System.out.println("    1. 增大 -XX:MaxMetaspaceSize");
        System.out.println("    2. 检查是否有类加载器泄漏");
        System.out.println("    3. 检查动态代理是否有缓存（避免重复生成）");

        System.out.println("  【面试要点】Spring AOP 大量使用 CGLIB 动态代理，需关注 Metaspace");
        System.out.println();
    }

    // ==================== 6. 直接内存溢出 ====================
    static void testDirectMemoryOOM() {
        System.out.println("--- 6. java.lang.OutOfMemoryError: Direct buffer memory ---");

        System.out.println("  触发条件：NIO DirectByteBuffer 分配的堆外内存超过限制");
        System.out.println();
        System.out.println("  演示代码（-XX:MaxDirectMemorySize=10m 运行）：");
        System.out.println("    List<ByteBuffer> list = new ArrayList<>();");
        System.out.println("    while (true) {");
        System.out.println("        list.add(ByteBuffer.allocateDirect(1024 * 1024));");
        System.out.println("    }");
        System.out.println();

        System.out.println("  常见原因：");
        System.out.println("    1. NIO 程序大量使用 DirectByteBuffer");
        System.out.println("    2. Netty 的 PooledByteBufAllocator 配置不当");
        System.out.println("    3. 堆外内存未及时释放（GC 不直接管理）");
        System.out.println();

        System.out.println("  解决方案：");
        System.out.println("    1. 增大 -XX:MaxDirectMemorySize");
        System.out.println("    2. 检查 DirectByteBuffer 是否及时释放");
        System.out.println("    3. 使用 Netty 的引用计数管理（ByteBuf.release()）");

        System.out.println("  【面试要点】直接内存不受 GC 直接管理，释放依赖 Cleaner/Deallocator");
        System.out.println();
    }

    // ==================== 7. 内存泄漏 vs 内存溢出 ====================
    static void testMemoryLeakVsOverflow() {
        System.out.println("--- 7. 内存泄漏 vs 内存溢出 ---");

        System.out.println("  ┌──────────────────┬──────────────────────────────────────────┐");
        System.out.println("  │                  │ 说明                                     │");
        System.out.println("  ├──────────────────┼──────────────────────────────────────────┤");
        System.out.println("  │ 内存泄漏         │ 对象不再使用，但 GC 无法回收             │");
        System.out.println("  │ (Memory Leak)    │ 因为仍有引用指向它                       │");
        System.out.println("  │                  │ 慢性病，逐渐累积最终导致 OOM             │");
        System.out.println("  ├──────────────────┼──────────────────────────────────────────┤");
        System.out.println("  │ 内存溢出         │ 程序申请的内存超过 JVM 可提供的最大值     │");
        System.out.println("  │ (Out Of Memory)  │ 可能是泄漏导致，也可能是堆确实不够       │");
        System.out.println("  └──────────────────┴──────────────────────────────────────────┘");
        System.out.println();

        System.out.println("  关系：内存泄漏是原因，内存溢出是结果");
        System.out.println("  长期的内存泄漏最终会导致内存溢出 (OOM)");
        System.out.println();

        // 典型内存泄漏代码示例
        System.out.println("  典型泄漏代码：");
        System.out.println("    // ❌ ThreadLocal 用完不 remove");
        System.out.println("    private static ThreadLocal<byte[]> cache = new ThreadLocal<>();");
        System.out.println("    void handleRequest() {");
        System.out.println("        cache.set(new byte[1024 * 1024]);");
        System.out.println("        // 处理请求...");
        System.out.println("        // 忘记 cache.remove()! 线程池中线程复用导致泄漏");
        System.out.println("    }");
        System.out.println();
        System.out.println("    // ✅ 正确做法");
        System.out.println("    void handleRequest() {");
        System.out.println("        try {");
        System.out.println("            cache.set(new byte[1024 * 1024]);");
        System.out.println("            // 处理请求...");
        System.out.println("        } finally {");
        System.out.println("            cache.remove();  // 必须 remove!");
        System.out.println("        }");
        System.out.println("    }");

        System.out.println("  【面试要点】内存泄漏是因，OOM是果；ThreadLocal 必须在 finally 中 remove");
        System.out.println();
    }

    // ==================== 8. 预防策略 ====================
    static void testPreventionStrategy() {
        System.out.println("--- 8. OOM 预防策略 ---");

        System.out.println("  编码规范：");
        System.out.println("    1. 集合使用完及时 clear，避免静态集合无限增长");
        System.out.println("    2. ThreadLocal 在 finally 中 remove");
        System.out.println("    3. 资源使用 try-with-resources 确保关闭");
        System.out.println("    4. 数据库查询必须分页，避免全表加载到内存");
        System.out.println("    5. 大文件用流式处理（BufferedReader / Stream），不要一次读入");
        System.out.println("    6. 缓存设置上限和淘汰策略（LRU）");
        System.out.println();

        System.out.println("  JVM 配置：");
        System.out.println("    1. -XX:+HeapDumpOnOutOfMemoryError （生产必备！）");
        System.out.println("    2. -Xms = -Xmx （避免动态扩展）");
        System.out.println("    3. 合理设置 MaxMetaspaceSize （不要无限制）");
        System.out.println("    4. 开启 GC 日志便于事后分析");
        System.out.println();

        System.out.println("  监控告警：");
        System.out.println("    1. 堆使用率超过 80% 告警");
        System.out.println("    2. Full GC 频率超过阈值告警");
        System.out.println("    3. 线程数超过阈值告警");
        System.out.println("    4. 使用 Prometheus + Grafana 监控 JVM 指标");

        System.out.println("  【面试要点】预防优于排查，编码规范 + 合理配置 + 监控告警三位一体");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 你遇到过哪些 OOM？怎么解决的？");
        System.out.println("A1: 最常见的是 Java heap space，通常由内存泄漏或堆太小导致。");
        System.out.println("    排查方法：通过 -XX:+HeapDumpOnOutOfMemoryError 获取堆快照，");
        System.out.println("    用 MAT 分析 Dominator Tree 找到占用最大的对象，");
        System.out.println("    追溯 GC Roots 引用链定位泄漏点。");
        System.out.println();
        System.out.println("Q2: 内存泄漏和内存溢出有什么区别？");
        System.out.println("A2: 内存泄漏：对象不再使用但无法被回收（仍有引用），是原因。");
        System.out.println("    内存溢出：申请的内存超过可用内存，是结果。");
        System.out.println("    长期泄漏最终导致溢出（OOM）。");
        System.out.println();
        System.out.println("Q3: StackOverflowError 和 OutOfMemoryError 有什么区别？");
        System.out.println("A3: StackOverflow 是单个线程栈深度超限（通常递归导致）。");
        System.out.println("    OOM 是整体内存不足。");
        System.out.println("    栈相关的 OOM: unable to create new native thread（线程太多）。");
        System.out.println();
        System.out.println("Q4: 生产环境如何预防 OOM？");
        System.out.println("A4: 编码层面：集合设上限、ThreadLocal及时remove、数据库分页查询。");
        System.out.println("    配置层面：HeapDump + GC日志 + 合理内存参数。");
        System.out.println("    监控层面：堆使用率/GC频率/线程数告警。");
    }
}
