package jvm;

/**
 * 垃圾回收 (Garbage Collection) — 面试重中之重
 *
 * 面试核心考点：
 * 1. 如何判断对象是否存活（引用计数 vs 可达性分析）
 * 2. GC Roots 有哪些
 * 3. 四种引用类型：强、软、弱、虚
 * 4. 垃圾回收算法：标记-清除、标记-复制、标记-整理、分代收集
 * 5. 垃圾收集器：Serial / Parallel / CMS / G1 / ZGC
 * 6. G1 收集器原理（重点）
 * 7. Minor GC / Major GC / Full GC 的触发条件
 * 8. 三色标记法与写屏障
 *
 * 垃圾收集器演进：
 * ┌────────────────────────────────────────────────────────────────┐
 * │  Serial     →   Parallel    →   CMS      →   G1    →  ZGC   │
 * │  (JDK1.3)      (JDK1.4)       (JDK1.5)     (JDK7)   (JDK11) │
 * │  单线程         多线程          低停顿       区域化    极低停顿 │
 * │  STW            STW            并发标记      Mixed GC  <1ms   │
 * └────────────────────────────────────────────────────────────────┘
 */
public class GarbageCollectionDemo {

    public static void main(String[] args) {
        System.out.println("========== 垃圾回收 (GC) ==========\n");

        testReachabilityAnalysis();
        testReferenceTypes();
        testGCAlgorithms();
        testGCCollectors();
        testG1Detail();
        testZGC();
        testGCTrigger();
        printSummary();
    }

    // ==================== 1. 对象存活判断 ====================
    static void testReachabilityAnalysis() {
        System.out.println("--- 1. 对象存活判断 ---");

        System.out.println("  方法一：引用计数法（JVM 不使用）");
        System.out.println("    原理：对象被引用+1，引用失效-1，为0则回收");
        System.out.println("    缺陷：无法解决循环引用（A→B, B→A）");
        System.out.println();

        System.out.println("  方法二：可达性分析（JVM 实际使用）");
        System.out.println("    原理：从 GC Roots 出发，沿引用链遍历，不可达的对象即为垃圾");
        System.out.println();

        System.out.println("  GC Roots 包括：");
        System.out.println("    1. 虚拟机栈中引用的对象（局部变量）");
        System.out.println("    2. 方法区中 static 引用的对象");
        System.out.println("    3. 方法区中 final 常量引用的对象");
        System.out.println("    4. 本地方法栈中 JNI 引用的对象");
        System.out.println("    5. JVM 内部引用（基本类型 Class、异常对象、类加载器）");
        System.out.println("    6. synchronized 持有的对象");
        System.out.println();

        // 演示：对象可回收不代表立即回收
        System.out.println("  对象的'自救'机制 — finalize()：");
        System.out.println("    - 不可达对象第一次被标记后，检查是否覆盖 finalize()");
        System.out.println("    - 如果覆盖且未被调用过，放入 F-Queue，由 Finalizer 线程执行");
        System.out.println("    - finalize() 中如果重新建立引用，对象'复活'（只有一次机会）");
        System.out.println("    - ⚠️ finalize() 已被废弃(JDK 9+)，不推荐使用！用 try-with-resources");

        System.out.println("  【面试要点】JVM 使用可达性分析，GC Roots 是起点，不可达即为垃圾");
        System.out.println("  【面试要点】finalize() 已废弃，资源释放用 try-with-resources 或 Cleaner");
        System.out.println();
    }

    // ==================== 2. 四种引用类型 ====================
    static void testReferenceTypes() {
        System.out.println("--- 2. 四种引用类型 ---");

        System.out.println("  ┌────────────┬──────────────────┬──────────────────┬────────────────┐");
        System.out.println("  │ 引用类型   │ 回收时机         │ 用途             │ 对应类          │");
        System.out.println("  ├────────────┼──────────────────┼──────────────────┼────────────────┤");
        System.out.println("  │ 强引用     │ 永不回收         │ 普通赋值         │ Object o=new() │");
        System.out.println("  │ (Strong)   │ (即使 OOM)       │                  │                │");
        System.out.println("  ├────────────┼──────────────────┼──────────────────┼────────────────┤");
        System.out.println("  │ 软引用     │ 内存不足时回收   │ 缓存             │ SoftReference  │");
        System.out.println("  │ (Soft)     │                  │                  │                │");
        System.out.println("  ├────────────┼──────────────────┼──────────────────┼────────────────┤");
        System.out.println("  │ 弱引用     │ 下次 GC 时回收   │ WeakHashMap      │ WeakReference  │");
        System.out.println("  │ (Weak)     │                  │ ThreadLocal      │                │");
        System.out.println("  ├────────────┼──────────────────┼──────────────────┼────────────────┤");
        System.out.println("  │ 虚引用     │ 随时可回收       │ 跟踪回收状态     │ PhantomReference│");
        System.out.println("  │ (Phantom)  │ get()返回null    │ 堆外内存管理     │                │");
        System.out.println("  └────────────┴──────────────────┴──────────────────┴────────────────┘");
        System.out.println();

        // 演示软引用
        System.out.println("  软引用示例（缓存场景）：");
        java.lang.ref.SoftReference<byte[]> softRef =
                new java.lang.ref.SoftReference<>(new byte[1024 * 1024]);
        System.out.println("    GC前: " + (softRef.get() != null ? "存在" : "已回收"));
        System.gc();
        System.out.println("    GC后: " + (softRef.get() != null ? "存在(内存充足)" : "已回收(内存不足)"));
        System.out.println();

        // 演示弱引用
        System.out.println("  弱引用示例：");
        java.lang.ref.WeakReference<Object> weakRef =
                new java.lang.ref.WeakReference<>(new Object());
        System.out.println("    GC前: " + (weakRef.get() != null ? "存在" : "已回收"));
        System.gc();
        System.out.println("    GC后: " + (weakRef.get() != null ? "存在" : "已回收(弱引用下次GC必回收)"));

        System.out.println("  【面试要点】软引用用于缓存（内存不足时释放），弱引用用于避免内存泄漏");
        System.out.println("  【面试要点】ThreadLocal 的 Entry 继承 WeakReference，防止 key 泄漏");
        System.out.println();
    }

    // ==================== 3. GC 算法 ====================
    static void testGCAlgorithms() {
        System.out.println("--- 3. 垃圾回收算法 ---");

        System.out.println("  算法一：标记-清除 (Mark-Sweep)");
        System.out.println("    过程：标记所有存活对象 → 清除未标记对象");
        System.out.println("    优点：简单");
        System.out.println("    缺点：①产生内存碎片 ②效率不稳定");
        System.out.println("    应用：CMS 收集器的老年代回收");
        System.out.println();

        System.out.println("  算法二：标记-复制 (Mark-Copy)");
        System.out.println("    过程：将内存分两半 → 存活对象复制到另一半 → 清空原区域");
        System.out.println("    优点：①无内存碎片 ②分配高效（指针碰撞）");
        System.out.println("    缺点：浪费一半内存空间（优化版用 Eden + 两个 Survivor）");
        System.out.println("    应用：年轻代回收（Eden:S0:S1 = 8:1:1，只浪费 10%）");
        System.out.println();

        System.out.println("  算法三：标记-整理 (Mark-Compact)");
        System.out.println("    过程：标记存活对象 → 移动到内存一端 → 清理边界外内存");
        System.out.println("    优点：无内存碎片");
        System.out.println("    缺点：移动对象开销大（需要 STW）");
        System.out.println("    应用：老年代回收");
        System.out.println();

        System.out.println("  算法四：分代收集 (Generational)");
        System.out.println("    核心假说：绝大多数对象都是朝生夕灭的");
        System.out.println("    策略：年轻代用复制算法（存活率低），老年代用标记-整理/清除");
        System.out.println();

        System.out.println("  算法对比：");
        System.out.println("  ┌──────────────┬─────────┬─────────┬─────────┐");
        System.out.println("  │              │ 碎片    │ 效率    │ 空间    │");
        System.out.println("  ├──────────────┼─────────┼─────────┼─────────┤");
        System.out.println("  │ 标记-清除    │ 有碎片  │ 中等    │ 不浪费  │");
        System.out.println("  │ 标记-复制    │ 无碎片  │ 最高    │ 浪费一半│");
        System.out.println("  │ 标记-整理    │ 无碎片  │ 较低    │ 不浪费  │");
        System.out.println("  └──────────────┴─────────┴─────────┴─────────┘");

        System.out.println("  【面试要点】年轻代用复制算法（对象存活率低），老年代用标记-整理");
        System.out.println("  【面试要点】分代假说：大部分对象活不过一次 GC，所以年轻代用复制算法高效");
        System.out.println();
    }

    // ==================== 4. 垃圾收集器 ====================
    static void testGCCollectors() {
        System.out.println("--- 4. 垃圾收集器全景 ---");

        System.out.println("  ┌─────────────────────────────────────────────────────────────────┐");
        System.out.println("  │          年轻代                        老年代                    │");
        System.out.println("  │  ┌──────────────────┐        ┌──────────────────────┐          │");
        System.out.println("  │  │ Serial           │───────►│ Serial Old           │          │");
        System.out.println("  │  │ (单线程,复制)     │        │ (单线程,标记-整理)    │          │");
        System.out.println("  │  └──────────────────┘        └──────────────────────┘          │");
        System.out.println("  │  ┌──────────────────┐        ┌──────────────────────┐          │");
        System.out.println("  │  │ ParNew           │───────►│ CMS                  │          │");
        System.out.println("  │  │ (多线程,复制)     │        │ (并发,标记-清除)      │          │");
        System.out.println("  │  └──────────────────┘        └──────────────────────┘          │");
        System.out.println("  │  ┌──────────────────┐        ┌──────────────────────┐          │");
        System.out.println("  │  │ Parallel Scavenge│───────►│ Parallel Old         │          │");
        System.out.println("  │  │ (多线程,吞吐优先) │        │ (多线程,标记-整理)    │          │");
        System.out.println("  │  └──────────────────┘        └──────────────────────┘          │");
        System.out.println("  │                                                                 │");
        System.out.println("  │  ┌──────────────────────────────────────────────────┐          │");
        System.out.println("  │  │ G1 (JDK 9 默认) — 不分代物理隔离，Region 化      │          │");
        System.out.println("  │  └──────────────────────────────────────────────────┘          │");
        System.out.println("  │  ┌──────────────────────────────────────────────────┐          │");
        System.out.println("  │  │ ZGC (JDK 15 正式) — 超低延迟 (< 1ms STW)         │          │");
        System.out.println("  │  └──────────────────────────────────────────────────┘          │");
        System.out.println("  └─────────────────────────────────────────────────────────────────┘");
        System.out.println();

        System.out.println("  收集器对比：");
        System.out.println("  ┌────────────┬────────┬──────────┬──────────┬───────────────────┐");
        System.out.println("  │ 收集器     │ 线程   │ 算法     │ 目标     │ 适用场景           │");
        System.out.println("  ├────────────┼────────┼──────────┼──────────┼───────────────────┤");
        System.out.println("  │ Serial     │ 单线程 │ 复制     │ 简单高效 │ 客户端/小堆       │");
        System.out.println("  │ Parallel   │ 多线程 │ 复制     │ 吞吐量   │ 后台计算/批处理   │");
        System.out.println("  │ CMS        │ 并发   │ 标记-清除│ 低停顿   │ Web应用(已废弃)   │");
        System.out.println("  │ G1         │ 并发   │ 混合     │ 可控停顿 │ 大堆/通用(默认)   │");
        System.out.println("  │ ZGC        │ 并发   │ 着色指针 │ 超低延迟 │ 超大堆/低延迟要求 │");
        System.out.println("  └────────────┴────────┴──────────┴──────────┴───────────────────┘");
        System.out.println();

        // CMS 四个阶段
        System.out.println("  CMS 收集器四个阶段（已废弃但面试常问）：");
        System.out.println("    1. 初始标记 (Initial Mark)    — STW，标记 GC Roots 直接关联的对象");
        System.out.println("    2. 并发标记 (Concurrent Mark) — 与用户线程并发，遍历引用链");
        System.out.println("    3. 重新标记 (Remark)          — STW，修正并发标记期间的变动");
        System.out.println("    4. 并发清除 (Concurrent Sweep)— 与用户线程并发，清除垃圾");
        System.out.println("    缺点：①CPU 敏感 ②浮动垃圾 ③内存碎片（标记-清除）");

        System.out.println("  【面试要点】JDK 8 默认 Parallel，JDK 9+ 默认 G1，CMS 已在 JDK 14 移除");
        System.out.println();
    }

    // ==================== 5. G1 收集器详解（重点）====================
    static void testG1Detail() {
        System.out.println("--- 5. G1 收集器详解（面试重点）---");

        System.out.println("  G1 (Garbage First) 核心思想：");
        System.out.println("    - 将堆划分为多个大小相等的 Region（默认 2048 个）");
        System.out.println("    - 每个 Region 可以是 Eden / Survivor / Old / Humongous");
        System.out.println("    - 不再物理隔离年轻代和老年代，逻辑分代");
        System.out.println("    - 优先回收'垃圾最多'的 Region（Garbage First）");
        System.out.println();

        System.out.println("  G1 Region 布局：");
        System.out.println("  ┌────┬────┬────┬────┬────┬────┬────┬────┐");
        System.out.println("  │ E  │ O  │ S  │ E  │ H  │ H  │ O  │ E  │");
        System.out.println("  ├────┼────┼────┼────┼────┼────┼────┼────┤");
        System.out.println("  │ O  │ E  │ O  │Free│ E  │ O  │ S  │Free│");
        System.out.println("  └────┴────┴────┴────┴────┴────┴────┴────┘");
        System.out.println("  E=Eden  S=Survivor  O=Old  H=Humongous  Free=空闲");
        System.out.println();

        System.out.println("  G1 回收过程：");
        System.out.println("    1. Young GC：回收所有 Eden + Survivor Region");
        System.out.println("    2. 并发标记周期 (Concurrent Marking)：");
        System.out.println("       ① 初始标记 (STW) → ② 并发标记 → ③ 最终标记 (STW) → ④ 清理 (STW)");
        System.out.println("    3. Mixed GC：回收所有年轻代 + 部分老年代 Region（按收益排序）");
        System.out.println("    4. Full GC（退化）：Mixed GC 来不及回收时触发，单线程 STW");
        System.out.println();

        System.out.println("  G1 核心参数：");
        System.out.println("    -XX:+UseG1GC                  启用 G1（JDK 9+ 默认）");
        System.out.println("    -XX:MaxGCPauseMillis=200      目标停顿时间（默认200ms）");
        System.out.println("    -XX:G1HeapRegionSize=4m       Region 大小（1~32MB，2的幂）");
        System.out.println("    -XX:G1NewSizePercent=5        年轻代最小比例");
        System.out.println("    -XX:G1MaxNewSizePercent=60    年轻代最大比例");
        System.out.println("    -XX:InitiatingHeapOccupancyPercent=45  触发并发标记的堆占用率");
        System.out.println();

        System.out.println("  G1 的三色标记法：");
        System.out.println("    白色：未被标记的对象（GC结束后白色对象即为垃圾）");
        System.out.println("    灰色：自身已标记，但引用的对象未全部标记");
        System.out.println("    黑色：自身及引用的对象都已标记（确认存活）");
        System.out.println();
        System.out.println("    并发标记的问题：用户线程修改引用导致'漏标'");
        System.out.println("    解决方案：写屏障 (Write Barrier) + SATB (Snapshot At The Beginning)");
        System.out.println("    G1 用 SATB：并发标记开始时对引用关系做快照，修改时记录原始引用");

        System.out.println("  【面试要点】G1 用 Region 替代固定分代，优先回收垃圾最多的区域");
        System.out.println("  【面试要点】-XX:MaxGCPauseMillis 控制停顿目标，G1 会自适应调整策略");
        System.out.println("  【面试要点】大对象(> Region/2)分配到 Humongous Region，可能触发 Full GC");
        System.out.println();
    }

    // ==================== 6. ZGC ====================
    static void testZGC() {
        System.out.println("--- 6. ZGC (Z Garbage Collector) ---");

        System.out.println("  ZGC 目标：");
        System.out.println("    - 停顿时间 < 1ms（不随堆大小增长）");
        System.out.println("    - 支持 TB 级堆内存");
        System.out.println("    - JDK 15 正式可用，JDK 21 引入分代 ZGC");
        System.out.println();

        System.out.println("  ZGC 核心技术：");
        System.out.println("    1. 着色指针 (Colored Pointers)：在指针中嵌入标记信息");
        System.out.println("       64位指针：[unused 16bit][Finalizable 1][Remapped 1][Marked1 1][Marked0 1][address 42bit]");
        System.out.println("    2. 读屏障 (Load Barrier)：读取对象引用时触发，修正指针");
        System.out.println("    3. 内存映射：同一物理内存映射到多个虚拟地址（Multi-Mapping）");
        System.out.println();

        System.out.println("  ZGC vs G1：");
        System.out.println("  ┌──────────────┬──────────────────┬──────────────────┐");
        System.out.println("  │              │ G1               │ ZGC              │");
        System.out.println("  ├──────────────┼──────────────────┼──────────────────┤");
        System.out.println("  │ 停顿时间     │ 数十~数百ms       │ < 1ms            │");
        System.out.println("  │ 堆大小       │ 推荐 4~64GB      │ 支持 TB 级       │");
        System.out.println("  │ 吞吐量       │ 较高             │ 略低于 G1        │");
        System.out.println("  │ JDK 版本     │ JDK 9+ 默认      │ JDK 15+ 正式     │");
        System.out.println("  │ 分代         │ 逻辑分代         │ JDK 21 分代ZGC   │");
        System.out.println("  └──────────────┴──────────────────┴──────────────────┘");
        System.out.println();

        System.out.println("  启用参数：");
        System.out.println("    -XX:+UseZGC                    启用 ZGC");
        System.out.println("    -XX:+ZGenerational              启用分代 ZGC (JDK 21+)");

        System.out.println("  【面试要点】ZGC 的核心是着色指针+读屏障，几乎所有操作与用户线程并发");
        System.out.println("  【面试要点】JDK 21 的分代 ZGC 是目前最先进的收集器");
        System.out.println();
    }

    // ==================== 7. GC 触发条件 ====================
    static void testGCTrigger() {
        System.out.println("--- 7. GC 触发条件 ---");

        System.out.println("  Minor GC（Young GC）触发条件：");
        System.out.println("    - Eden 区满");
        System.out.println("    - 速度快（年轻代存活对象少，复制算法高效）");
        System.out.println();

        System.out.println("  Major GC / Old GC 触发条件：");
        System.out.println("    - 老年代空间不足");
        System.out.println("    - 通常伴随至少一次 Minor GC");
        System.out.println("    - 速度比 Minor GC 慢 10 倍以上");
        System.out.println();

        System.out.println("  Full GC 触发条件（最应避免！）：");
        System.out.println("    1. 老年代空间不足");
        System.out.println("    2. 方法区/元空间不足");
        System.out.println("    3. System.gc() 建议（不保证）");
        System.out.println("    4. Minor GC 后晋升到老年代的对象大于老年代可用空间");
        System.out.println("    5. 空间分配担保失败");
        System.out.println("    6. CMS 并发模式失败 (Concurrent Mode Failure)");
        System.out.println();

        System.out.println("  对象进入老年代的条件：");
        System.out.println("    1. 年龄达到 -XX:MaxTenuringThreshold（默认15）");
        System.out.println("    2. 大对象直接分配（-XX:PretenureSizeThreshold）");
        System.out.println("    3. 动态年龄判断：Survivor 中同年龄对象总大小 > Survivor/2");
        System.out.println("    4. 空间分配担保：Minor GC 前老年代空间不足");

        System.out.println("  【面试要点】Full GC 是最慢的 GC，应尽量避免（调优核心目标）");
        System.out.println("  【面试要点】对象不一定要到15岁才晋升，动态年龄判断可能提前晋升");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: JVM 如何判断对象可以被回收？");
        System.out.println("A1: 使用可达性分析算法。从 GC Roots（栈引用、静态变量、常量、");
        System.out.println("    JNI引用等）出发遍历引用链，不可达的对象即为垃圾。");
        System.out.println("    注意：不可达对象不一定立即回收，还有 finalize() 自救机制（已废弃）。");
        System.out.println();
        System.out.println("Q2: 常见的垃圾回收算法有哪些？各适用什么场景？");
        System.out.println("A2: ①标记-清除：简单但有碎片（CMS老年代）");
        System.out.println("    ②标记-复制：无碎片但浪费空间（年轻代，Eden:S0:S1=8:1:1）");
        System.out.println("    ③标记-整理：无碎片但移动成本高（老年代）");
        System.out.println("    ④分代收集：年轻代复制+老年代整理，是实际使用的组合策略。");
        System.out.println();
        System.out.println("Q3: G1 收集器的特点？为什么成为默认收集器？");
        System.out.println("A3: G1 将堆划分为多个 Region，逻辑分代，优先回收垃圾最多的 Region。");
        System.out.println("    优点：①可预测的停顿时间 ②适合大堆 ③不产生碎片");
        System.out.println("    通过 -XX:MaxGCPauseMillis 设置停顿目标，G1 自适应调整。");
        System.out.println();
        System.out.println("Q4: 强引用、软引用、弱引用、虚引用的区别？");
        System.out.println("A4: 强引用：不回收。软引用：内存不足时回收（缓存）。");
        System.out.println("    弱引用：下次GC回收（WeakHashMap/ThreadLocal）。");
        System.out.println("    虚引用：随时回收，get()返回null，用于跟踪回收状态。");
        System.out.println();
        System.out.println("Q5: Full GC 频繁怎么排查？");
        System.out.println("A5: ①分析 GC 日志（-Xlog:gc*）②检查是否有大对象直接进老年代");
        System.out.println("    ③检查 Survivor 区是否太小导致频繁晋升 ④是否有内存泄漏");
        System.out.println("    ⑤检查是否调用了 System.gc() ⑥Metaspace 是否不足。");
    }
}
