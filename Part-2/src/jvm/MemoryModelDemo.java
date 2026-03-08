package jvm;

import java.lang.management.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * JVM 内存结构（运行时数据区）— 面试最高频考点
 *
 * 面试核心考点：
 * 1. JVM 运行时数据区的划分（线程私有 vs 线程共享）
 * 2. 堆内存的分代结构（年轻代 / 老年代）
 * 3. 栈帧结构（局部变量表、操作数栈、动态链接、返回地址）
 * 4. 方法区 / 元空间的演进（PermGen → Metaspace）
 * 5. 字符串常量池的位置变迁
 * 6. 直接内存（Direct Memory）
 * 7. 各区域的 OOM 异常类型
 *
 * JVM 运行时数据区：
 * ┌─────────────────────────────────────────────────────────────┐
 * │                    JVM Runtime Data Areas                   │
 * ├──────────────────────────┬──────────────────────────────────┤
 * │     线程私有 (Per-Thread) │        线程共享 (Shared)          │
 * ├──────────────────────────┼──────────────────────────────────┤
 * │ ┌──────────────────────┐ │ ┌──────────────────────────────┐ │
 * │ │ 虚拟机栈 (VM Stack)   │ │ │ 堆 (Heap)                    │ │
 * │ │ ┌──────────────────┐ │ │ │ ┌────────┐ ┌──────────────┐ │ │
 * │ │ │ 栈帧 (Frame)     │ │ │ │ │ 年轻代  │ │    老年代     │ │ │
 * │ │ │ - 局部变量表      │ │ │ │ │Eden+S0 │ │   (Old Gen)  │ │ │
 * │ │ │ - 操作数栈        │ │ │ │ │  +S1   │ │              │ │ │
 * │ │ │ - 动态链接        │ │ │ │ └────────┘ └──────────────┘ │ │
 * │ │ │ - 返回地址        │ │ │ └──────────────────────────────┘ │
 * │ │ └──────────────────┘ │ │                                  │
 * │ └──────────────────────┘ │ ┌──────────────────────────────┐ │
 * │ ┌──────────────────────┐ │ │ 方法区/元空间 (Metaspace)     │ │
 * │ │ 本地方法栈            │ │ │ - 类信息、常量、静态变量      │ │
 * │ │ (Native Method Stack)│ │ │ - 运行时常量池               │ │
 * │ └──────────────────────┘ │ └──────────────────────────────┘ │
 * │ ┌──────────────────────┐ │                                  │
 * │ │ 程序计数器 (PC)       │ │ ┌──────────────────────────────┐ │
 * │ │ (唯一不会OOM的区域)   │ │ │ 直接内存 (Direct Memory)     │ │
 * │ └──────────────────────┘ │ │ (不属于JVM规范，NIO使用)     │ │
 * │                          │ └──────────────────────────────┘ │
 * └──────────────────────────┴──────────────────────────────────┘
 */
public class MemoryModelDemo {

    public static void main(String[] args) {
        System.out.println("========== JVM 内存结构（运行时数据区）==========\n");

        testProgramCounter();
        testVMStack();
        testHeapMemory();
        testMethodArea();
        testStringPool();
        testDirectMemory();
        testMemoryInfo();
        printSummary();
    }

    // ==================== 1. 程序计数器 (PC Register) ====================
    static void testProgramCounter() {
        System.out.println("--- 1. 程序计数器 (PC Register) ---");

        System.out.println("  特点：");
        System.out.println("    - 线程私有，每个线程都有一个独立的 PC");
        System.out.println("    - 记录当前线程执行的字节码指令地址（行号）");
        System.out.println("    - 执行 Java 方法时：记录字节码指令地址");
        System.out.println("    - 执行 Native 方法时：值为 Undefined");
        System.out.println("    - 唯一不会发生 OutOfMemoryError 的区域");
        System.out.println();

        System.out.println("  为什么需要程序计数器？");
        System.out.println("    - CPU 时间片轮转：线程切换后需要恢复到正确的执行位置");
        System.out.println("    - 字节码解释器通过改变 PC 值来选取下一条指令");
        System.out.println("  【面试要点】PC 是唯一不会 OOM 的区域，因为它只存储一个固定大小的地址值");
        System.out.println();
    }

    // ==================== 2. 虚拟机栈 (VM Stack) ====================
    static void testVMStack() {
        System.out.println("--- 2. 虚拟机栈 & 栈帧结构 ---");

        System.out.println("  虚拟机栈特点：");
        System.out.println("    - 线程私有，生命周期与线程相同");
        System.out.println("    - 每个方法调用创建一个栈帧（Stack Frame）");
        System.out.println("    - 默认栈大小：-Xss 参数设置（通常 512KB ~ 1MB）");
        System.out.println();

        System.out.println("  栈帧结构：");
        System.out.println("  ┌─────────────────────────────────────┐");
        System.out.println("  │           栈帧 (Stack Frame)         │");
        System.out.println("  ├─────────────────────────────────────┤");
        System.out.println("  │ 1. 局部变量表 (Local Variable Table)│");
        System.out.println("  │    - 基本类型直接存值               │");
        System.out.println("  │    - 引用类型存引用地址              │");
        System.out.println("  │    - 以 Slot 为单位（32位=1Slot）   │");
        System.out.println("  ├─────────────────────────────────────┤");
        System.out.println("  │ 2. 操作数栈 (Operand Stack)         │");
        System.out.println("  │    - 字节码指令的工作区              │");
        System.out.println("  │    - iadd: 弹出两个int，相加后压栈   │");
        System.out.println("  ├─────────────────────────────────────┤");
        System.out.println("  │ 3. 动态链接 (Dynamic Linking)       │");
        System.out.println("  │    - 指向运行时常量池的方法引用      │");
        System.out.println("  │    - 支持多态（运行时确定方法版本）  │");
        System.out.println("  ├─────────────────────────────────────┤");
        System.out.println("  │ 4. 方法返回地址 (Return Address)    │");
        System.out.println("  │    - 正常返回：调用者的 PC 值       │");
        System.out.println("  │    - 异常返回：通过异常表确定        │");
        System.out.println("  └─────────────────────────────────────┘");
        System.out.println();

        // 演示栈溢出
        System.out.println("  演示 StackOverflowError：");
        try {
            recursiveCall(0);
        } catch (StackOverflowError e) {
            System.out.println("  ❌ StackOverflowError: 递归深度过大");
        }

        System.out.println("  【面试要点】栈有两种异常：StackOverflowError（深度超限）、OutOfMemoryError（无法扩展）");
        System.out.println("  【面试要点】局部变量表大小在编译期确定，运行时不会改变");
        System.out.println();
    }

    static int recursiveCall(int depth) {
        if (depth > 100000) return depth; // 安全阀，但通常栈在此之前已溢出
        return recursiveCall(depth + 1);
    }

    // ==================== 3. 堆内存 (Heap) ====================
    static void testHeapMemory() {
        System.out.println("--- 3. 堆内存 & 分代结构 ---");

        System.out.println("  堆内存特点：");
        System.out.println("    - 线程共享，JVM 最大的一块内存区域");
        System.out.println("    - 所有对象实例和数组在堆上分配（逃逸分析可能栈上分配）");
        System.out.println("    - GC 的主要管理区域，又称 GC 堆");
        System.out.println();

        System.out.println("  分代结构（G1之前的经典布局）：");
        System.out.println("  ┌─────────────────────────────────────────────────┐");
        System.out.println("  │                   堆 (Heap)                     │");
        System.out.println("  ├─────────────────────────┬───────────────────────┤");
        System.out.println("  │    年轻代 (Young Gen)    │   老年代 (Old Gen)    │");
        System.out.println("  │    默认占堆 1/3          │   默认占堆 2/3        │");
        System.out.println("  ├────────┬───────┬────────┤                       │");
        System.out.println("  │  Eden  │  S0   │   S1   │                       │");
        System.out.println("  │  8/10  │ 1/10  │  1/10  │                       │");
        System.out.println("  └────────┴───────┴────────┴───────────────────────┘");
        System.out.println();

        System.out.println("  对象分配流程：");
        System.out.println("    1. 新对象优先在 Eden 区分配");
        System.out.println("    2. Eden 满 → 触发 Minor GC（Young GC）");
        System.out.println("    3. 存活对象复制到 Survivor 区（S0/S1 交替使用）");
        System.out.println("    4. 对象年龄达到阈值（默认15）→ 晋升到老年代");
        System.out.println("    5. 大对象直接进入老年代（避免复制开销）");
        System.out.println("    6. 老年代满 → 触发 Major GC / Full GC");
        System.out.println();

        // 获取实际堆内存信息
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        System.out.println("  当前堆内存信息：");
        System.out.println("    初始大小 (init):  " + heapUsage.getInit() / 1024 / 1024 + " MB");
        System.out.println("    已使用 (used):    " + heapUsage.getUsed() / 1024 / 1024 + " MB");
        System.out.println("    已提交 (commit):  " + heapUsage.getCommitted() / 1024 / 1024 + " MB");
        System.out.println("    最大值 (max):     " + heapUsage.getMax() / 1024 / 1024 + " MB");
        System.out.println();

        // 各内存池信息
        System.out.println("  各内存池详情：");
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            MemoryUsage usage = pool.getUsage();
            if (usage.getMax() > 0) {
                System.out.printf("    %-30s used=%-6dKB  max=%-6dKB%n",
                        pool.getName(),
                        usage.getUsed() / 1024,
                        usage.getMax() / 1024);
            }
        }

        System.out.println();
        System.out.println("  关键 JVM 参数：");
        System.out.println("    -Xms：堆初始大小（建议与 -Xmx 相同，避免动态扩展开销）");
        System.out.println("    -Xmx：堆最大大小");
        System.out.println("    -Xmn：年轻代大小");
        System.out.println("    -XX:NewRatio=2：老年代:年轻代 = 2:1");
        System.out.println("    -XX:SurvivorRatio=8：Eden:S0:S1 = 8:1:1");
        System.out.println("    -XX:MaxTenuringThreshold=15：晋升年龄阈值");

        System.out.println("  【面试要点】堆是 GC 主战场，对象优先在 Eden 分配，大对象直接进老年代");
        System.out.println("  【面试要点】-Xms 和 -Xmx 建议设置相同，避免堆大小动态调整的开销");
        System.out.println();
    }

    // ==================== 4. 方法区 / 元空间 ====================
    static void testMethodArea() {
        System.out.println("--- 4. 方法区 / 元空间 (Metaspace) ---");

        System.out.println("  方法区演进：");
        System.out.println("  ┌───────────┬──────────────────────────────────────────────┐");
        System.out.println("  │ JDK 版本  │ 实现方式                                     │");
        System.out.println("  ├───────────┼──────────────────────────────────────────────┤");
        System.out.println("  │ JDK 6     │ 永久代 (PermGen)：在堆中，-XX:PermSize 调整  │");
        System.out.println("  │ JDK 7     │ 永久代：字符串常量池、静态变量移出到堆        │");
        System.out.println("  │ JDK 8+    │ 元空间 (Metaspace)：使用本地内存（Native）   │");
        System.out.println("  └───────────┴──────────────────────────────────────────────┘");
        System.out.println();

        System.out.println("  方法区存储内容：");
        System.out.println("    - 类的结构信息（字段、方法、接口等元数据）");
        System.out.println("    - 运行时常量池（编译期常量 + 运行时解析后的符号引用）");
        System.out.println("    - 类的字节码");
        System.out.println("    - JIT 编译后的代码缓存");
        System.out.println();

        System.out.println("  为什么用 Metaspace 替代 PermGen？");
        System.out.println("    1. PermGen 大小固定难以调优，容易 OOM");
        System.out.println("    2. 字符串常量池在 PermGen 中导致性能问题");
        System.out.println("    3. 类元数据的生命周期与类加载器绑定，PermGen GC 效率低");
        System.out.println("    4. Metaspace 使用本地内存，大小受物理内存限制，更灵活");
        System.out.println();

        System.out.println("  Metaspace 关键参数：");
        System.out.println("    -XX:MetaspaceSize=256m      初始元空间大小（触发Full GC的阈值）");
        System.out.println("    -XX:MaxMetaspaceSize=512m   最大元空间大小（防止无限增长）");
        System.out.println("    -XX:MinMetaspaceFreeRatio   GC后最小空闲比例");

        System.out.println("  【面试要点】JDK 8 用 Metaspace 替代 PermGen，使用本地内存而非堆内存");
        System.out.println("  【面试要点】运行时常量池在方法区中，字符串常量池在 JDK 7+ 移到了堆中");
        System.out.println();
    }

    // ==================== 5. 字符串常量池 ====================
    static void testStringPool() {
        System.out.println("--- 5. 字符串常量池（高频考点）---");

        // == 比较引用地址
        String s1 = "hello";          // 字面量 → 常量池
        String s2 = "hello";          // 复用常量池中的引用
        String s3 = new String("hello"); // 堆上新对象
        String s4 = s3.intern();      // 返回常量池中的引用

        System.out.println("  s1 == s2:          " + (s1 == s2) + "  (同一常量池引用)");
        System.out.println("  s1 == s3:          " + (s1 == s3) + " (s3 是堆上新对象)");
        System.out.println("  s1 == s4:          " + (s1 == s4) + "  (intern 返回常量池引用)");
        System.out.println("  s1.equals(s3):     " + s1.equals(s3) + "  (值相同)");
        System.out.println();

        // 经典面试题：new String("abc") 创建了几个对象？
        System.out.println("  经典题: new String(\"abc\") 创建几个对象？");
        System.out.println("  答: 1个或2个。");
        System.out.println("    - 如果常量池中已有 \"abc\" → 只在堆上创建1个 String 对象");
        System.out.println("    - 如果常量池中没有 \"abc\" → 常量池1个 + 堆上1个 = 2个");
        System.out.println();

        // 字符串拼接
        String a = "hello";
        String b = "world";
        String c = "helloworld";
        String d = "hello" + "world";     // 编译期优化为 "helloworld"
        String e = a + b;                  // StringBuilder.append → 堆上新对象

        System.out.println("  \"hello\" + \"world\" == c:  " + (d == c) + "  (编译期常量折叠)");
        System.out.println("  a + b == c:               " + (e == c) + " (变量拼接在堆上)");
        System.out.println("  (a + b).intern() == c:    " + (e.intern() == c) + "  (intern 返回常量池)");
        System.out.println();

        // intern() 在 JDK 6 vs JDK 7+ 的区别
        System.out.println("  intern() 行为差异：");
        System.out.println("    JDK 6: intern 将字符串复制到永久代的常量池中");
        System.out.println("    JDK 7+: intern 只在常量池中存放堆对象的引用（不复制）");

        System.out.println("  【面试要点】字面量字符串存在常量池，new String 在堆上创建新对象");
        System.out.println("  【面试要点】编译期能确定的字符串拼接会被优化为一个常量");
        System.out.println("  【面试要点】intern() 在 JDK 7+ 不再复制，只存引用，节省内存");
        System.out.println();
    }

    // ==================== 6. 直接内存 (Direct Memory) ====================
    static void testDirectMemory() {
        System.out.println("--- 6. 直接内存 (Direct Memory) ---");

        System.out.println("  特点：");
        System.out.println("    - 不属于 JVM 运行时数据区，属于本地内存");
        System.out.println("    - 通过 NIO 的 DirectByteBuffer 使用");
        System.out.println("    - 避免 Java 堆与 Native 堆之间的数据复制，提升 IO 性能");
        System.out.println("    - 受 -XX:MaxDirectMemorySize 限制（默认与 -Xmx 相同）");
        System.out.println("    - 不受 GC 直接管理，释放依赖 Cleaner 机制");
        System.out.println();

        // 演示 Direct Memory 分配
        ByteBuffer directBuffer = ByteBuffer.allocateDirect(1024 * 1024); // 1MB
        ByteBuffer heapBuffer = ByteBuffer.allocate(1024 * 1024);          // 1MB

        System.out.println("  DirectByteBuffer: isDirect=" + directBuffer.isDirect());
        System.out.println("  HeapByteBuffer:   isDirect=" + heapBuffer.isDirect());
        System.out.println();

        System.out.println("  堆内存 vs 直接内存：");
        System.out.println("  ┌──────────────┬──────────────────┬──────────────────┐");
        System.out.println("  │              │ 堆内存 (Heap)     │ 直接内存 (Direct) │");
        System.out.println("  ├──────────────┼──────────────────┼──────────────────┤");
        System.out.println("  │ 分配速度     │ 快               │ 慢（系统调用）   │");
        System.out.println("  │ IO 性能      │ 需拷贝到本地内存  │ 零拷贝，IO更快   │");
        System.out.println("  │ GC 管理      │ ✅ 受 GC 管理    │ ❌ 不直接受 GC   │");
        System.out.println("  │ 使用场景     │ 一般对象          │ NIO / 大文件IO   │");
        System.out.println("  └──────────────┴──────────────────┴──────────────────┘");

        System.out.println("  【面试要点】直接内存通过减少一次内存拷贝提升 IO 性能");
        System.out.println("  【面试要点】Netty 大量使用直接内存（PooledByteBufAllocator）");
        System.out.println();
    }

    // ==================== 7. 运行时内存信息 ====================
    static void testMemoryInfo() {
        System.out.println("--- 7. 运行时内存信息（Runtime API）---");

        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;

        System.out.println("  最大可用内存 (-Xmx): " + maxMemory / 1024 / 1024 + " MB");
        System.out.println("  当前堆大小:          " + totalMemory / 1024 / 1024 + " MB");
        System.out.println("  已使用内存:          " + usedMemory / 1024 / 1024 + " MB");
        System.out.println("  空闲内存:            " + freeMemory / 1024 / 1024 + " MB");
        System.out.println("  可用处理器:          " + runtime.availableProcessors());
        System.out.println();

        // 触发 GC 前后对比
        List<byte[]> list = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            list.add(new byte[1024 * 1024]); // 分配 10MB
        }
        long usedBefore = runtime.totalMemory() - runtime.freeMemory();
        list.clear();
        System.gc(); // 建议 GC（不保证立即执行）
        long usedAfter = runtime.totalMemory() - runtime.freeMemory();
        System.out.println("  GC 前已用内存: " + usedBefore / 1024 / 1024 + " MB");
        System.out.println("  GC 后已用内存: " + usedAfter / 1024 / 1024 + " MB");
        System.out.println("  回收量: ~" + (usedBefore - usedAfter) / 1024 / 1024 + " MB");

        System.out.println("  【面试要点】System.gc() 只是建议 JVM 做 GC，不保证立即执行");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: JVM 运行时数据区有哪些？哪些线程私有？");
        System.out.println("A1: 线程私有：程序计数器、虚拟机栈、本地方法栈");
        System.out.println("    线程共享：堆、方法区（元空间）");
        System.out.println("    程序计数器是唯一不会 OOM 的区域。");
        System.out.println();
        System.out.println("Q2: 堆和栈有什么区别？");
        System.out.println("A2: 栈：线程私有，存储局部变量和方法调用信息，LIFO，自动回收");
        System.out.println("    堆：线程共享，存储对象实例，由 GC 管理回收");
        System.out.println("    栈的速度更快（无需GC），但大小有限（-Xss）。");
        System.out.println();
        System.out.println("Q3: 方法区（元空间）存什么？为什么用 Metaspace 替代 PermGen？");
        System.out.println("A3: 方法区存储类元数据、运行时常量池、JIT 编译代码等。");
        System.out.println("    PermGen 大小固定容易 OOM，Metaspace 使用本地内存更灵活。");
        System.out.println("    JDK 7 已将字符串常量池和静态变量移到堆中。");
        System.out.println();
        System.out.println("Q4: new String(\"abc\") 创建了几个对象？");
        System.out.println("A4: 最多2个。如果常量池中没有 \"abc\"，先在常量池创建一个，");
        System.out.println("    再在堆上创建一个 String 对象。如果常量池已有则只创建堆对象。");
    }
}
