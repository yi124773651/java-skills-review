package jvm;

/**
 * 对象创建、内存布局与访问定位 — 面试常考细节
 *
 * 面试核心考点：
 * 1. 对象创建的完整流程（5步）
 * 2. 对象的内存布局（对象头、实例数据、对齐填充）
 * 3. 对象头的组成（Mark Word + 类型指针）
 * 4. Mark Word 与锁升级的关系（无锁→偏向锁→轻量级锁→重量级锁）
 * 5. 对象的访问定位（句柄 vs 直接指针）
 * 6. 对象的内存分配策略（TLAB、逃逸分析、栈上分配）
 *
 * 对象内存布局（64位 JVM，开启压缩指针）：
 * ┌─────────────────────────────────────────────────────┐
 * │                    对象头 (Object Header)            │
 * │  ┌───────────────────────────────────────────────┐  │
 * │  │ Mark Word (8 bytes)                            │  │
 * │  │ - 哈希码、GC年龄、锁标志位、线程ID等          │  │
 * │  ├───────────────────────────────────────────────┤  │
 * │  │ 类型指针 (Klass Pointer) (4 bytes，压缩后)    │  │
 * │  │ - 指向方法区中的 Class 元数据                  │  │
 * │  ├───────────────────────────────────────────────┤  │
 * │  │ 数组长度 (4 bytes) — 仅数组对象有              │  │
 * │  └───────────────────────────────────────────────┘  │
 * ├─────────────────────────────────────────────────────┤
 * │              实例数据 (Instance Data)                │
 * │  - 各字段的值（按宽度排序：long/double → int → ...）│
 * ├─────────────────────────────────────────────────────┤
 * │              对齐填充 (Padding)                      │
 * │  - 保证对象大小是 8 字节的整数倍                     │
 * └─────────────────────────────────────────────────────┘
 */
public class ObjectMemoryDemo {

    public static void main(String[] args) {
        System.out.println("========== 对象创建、内存布局与访问定位 ==========\n");

        testObjectCreation();
        testObjectMemoryLayout();
        testMarkWord();
        testObjectAccess();
        testMemoryAllocation();
        testEscapeAnalysis();
        printSummary();
    }

    // ==================== 1. 对象创建的完整流程 ====================
    static void testObjectCreation() {
        System.out.println("--- 1. 对象创建的完整流程（new 关键字）---");

        System.out.println("  步骤1：类加载检查");
        System.out.println("    → 检查类是否已加载、解析、初始化，否则先执行类加载");
        System.out.println();
        System.out.println("  步骤2：分配内存");
        System.out.println("    → 根据类信息确定对象大小，从堆中划分内存");
        System.out.println("    ┌──────────────────┬──────────────────────────────────┐");
        System.out.println("    │ 分配方式         │ 条件                             │");
        System.out.println("    ├──────────────────┼──────────────────────────────────┤");
        System.out.println("    │ 指针碰撞         │ 堆内存规整（Serial / ParNew 等） │");
        System.out.println("    │ (Bump the Ptr)   │ 移动分界指针即可                 │");
        System.out.println("    ├──────────────────┼──────────────────────────────────┤");
        System.out.println("    │ 空闲列表         │ 堆内存不规整（CMS 等）           │");
        System.out.println("    │ (Free List)      │ 维护可用内存块列表               │");
        System.out.println("    └──────────────────┴──────────────────────────────────┘");
        System.out.println("    线程安全保证：CAS + TLAB（Thread Local Allocation Buffer）");
        System.out.println();
        System.out.println("  步骤3：零值初始化");
        System.out.println("    → 将分配的内存空间初始化为零值（int=0, boolean=false, ref=null）");
        System.out.println("    → 这就是为什么字段可以不赋初值就能使用");
        System.out.println();
        System.out.println("  步骤4：设置对象头");
        System.out.println("    → 设置 Mark Word（哈希码、GC年龄、锁信息）和类型指针");
        System.out.println();
        System.out.println("  步骤5：执行 <init>（构造方法）");
        System.out.println("    → 执行实例初始化块和构造方法，对象才真正可用");

        System.out.println("  【面试要点】new 指令只负责分配内存，<init> 才是初始化");
        System.out.println("  【面试要点】TLAB 让每个线程在 Eden 区有私有缓冲区，避免加锁");
        System.out.println();
    }

    // ==================== 2. 对象内存布局 ====================
    static void testObjectMemoryLayout() {
        System.out.println("--- 2. 对象内存布局 ---");

        System.out.println("  对象由三部分组成：");
        System.out.println();

        System.out.println("  ① 对象头 (Object Header)：");
        System.out.println("     - Mark Word (8 bytes)：存储运行时数据");
        System.out.println("     - Klass Pointer (4/8 bytes)：指向方法区的类元数据");
        System.out.println("     - 数组长度 (4 bytes)：仅数组对象有");
        System.out.println();

        System.out.println("  ② 实例数据 (Instance Data)：");
        System.out.println("     - 存储字段的值");
        System.out.println("     - 按宽度排序：longs/doubles → ints → shorts/chars → bytes → refs");
        System.out.println("     - 父类字段在子类字段之前");
        System.out.println();

        System.out.println("  ③ 对齐填充 (Padding)：");
        System.out.println("     - HotSpot 要求对象大小是 8 字节的整数倍");
        System.out.println("     - 不满则填充");
        System.out.println();

        // 估算对象大小
        System.out.println("  对象大小估算（64位 JVM，开启压缩指针 -XX:+UseCompressedOops）：");
        System.out.println("    new Object()：对象头 12 bytes + 填充 4 bytes = 16 bytes");
        System.out.println("    new int[0]： 对象头 12 bytes + 数组长度 4 bytes = 16 bytes");
        System.out.println("    new int[10]：16 bytes + 10 * 4 bytes = 56 bytes");
        System.out.println();

        System.out.println("  使用 JOL (Java Object Layout) 工具查看精确布局：");
        System.out.println("    依赖: org.openjdk.jol:jol-core");
        System.out.println("    代码: ClassLayout.parseInstance(obj).toPrintable()");

        System.out.println("  【面试要点】空对象占 16 字节（对象头12 + 填充4），开启压缩指针后");
        System.out.println("  【面试要点】-XX:+UseCompressedOops 将 64 位指针压缩为 32 位（堆 < 32GB）");
        System.out.println();
    }

    // ==================== 3. Mark Word 与锁 ====================
    static void testMarkWord() {
        System.out.println("--- 3. Mark Word 详解（与锁升级关联）---");

        System.out.println("  Mark Word (64位) 不同状态下的存储内容：");
        System.out.println("  ┌───────────────────────────────────────────────────────────────┐");
        System.out.println("  │ 锁状态       │ 存储内容                          │ 标志位    │");
        System.out.println("  ├──────────────┼───────────────────────────────────┼──────────┤");
        System.out.println("  │ 无锁         │ hashCode(31) + GC年龄(4) + 偏向(1)│ 01       │");
        System.out.println("  │ 偏向锁       │ 线程ID(54) + epoch(2) + 年龄(4)   │ 01       │");
        System.out.println("  │ 轻量级锁     │ 指向栈中锁记录的指针(62)          │ 00       │");
        System.out.println("  │ 重量级锁     │ 指向 Monitor 对象的指针(62)       │ 10       │");
        System.out.println("  │ GC 标记      │ 空                               │ 11       │");
        System.out.println("  └──────────────┴───────────────────────────────────┴──────────┘");
        System.out.println();

        System.out.println("  锁升级过程（不可逆）：");
        System.out.println("    无锁 → 偏向锁 → 轻量级锁 → 重量级锁");
        System.out.println("    │       │          │          │");
        System.out.println("    │       │          │          └─ 线程竞争激烈，阻塞等待");
        System.out.println("    │       │          └─ CAS 自旋获取锁（适度竞争）");
        System.out.println("    │       └─ 线程ID写入Mark Word（无竞争优化）");
        System.out.println("    └─ 对象刚创建");
        System.out.println();

        System.out.println("  关键细节：");
        System.out.println("    - 调用过 hashCode() 后无法进入偏向锁（hashCode 与线程ID共用空间）");
        System.out.println("    - GC 年龄占 4 位，最大值 15（所以 MaxTenuringThreshold 最大 15）");
        System.out.println("    - JDK 15 默认禁用偏向锁（-XX:-UseBiasedLocking）");

        System.out.println("  【面试要点】Mark Word 的锁标志位是理解 synchronized 锁升级的关键");
        System.out.println("  【面试要点】GC 年龄 4 位，所以 MaxTenuringThreshold 最大值是 15");
        System.out.println();
    }

    // ==================== 4. 对象访问定位 ====================
    static void testObjectAccess() {
        System.out.println("--- 4. 对象访问定位方式 ---");

        System.out.println("  方式一：句柄访问");
        System.out.println("  ┌──────────┐     ┌──────────────────┐     ┌──────────┐");
        System.out.println("  │ 栈帧     │     │   句柄池          │     │ 堆       │");
        System.out.println("  │ reference│────►│ 对象实例数据指针  │────►│ 实例数据 │");
        System.out.println("  │          │     │ 对象类型数据指针  │──┐  │          │");
        System.out.println("  └──────────┘     └──────────────────┘  │  └──────────┘");
        System.out.println("                                         │  ┌──────────┐");
        System.out.println("                                         └─►│ 方法区   │");
        System.out.println("                                            │ 类型数据 │");
        System.out.println("                                            └──────────┘");
        System.out.println("    优点：对象移动时只需修改句柄指针，reference 不变（GC友好）");
        System.out.println();

        System.out.println("  方式二：直接指针（HotSpot 使用）");
        System.out.println("  ┌──────────┐     ┌──────────────────┐");
        System.out.println("  │ 栈帧     │     │ 堆               │     ┌──────────┐");
        System.out.println("  │ reference│────►│ 对象头(类型指针) │────►│ 方法区   │");
        System.out.println("  │          │     │ 实例数据         │     │ 类型数据 │");
        System.out.println("  └──────────┘     └──────────────────┘     └──────────┘");
        System.out.println("    优点：访问速度快（少一次指针定位），HotSpot 采用此方式");

        System.out.println("  【面试要点】HotSpot 使用直接指针，速度更快；句柄方式 GC 时更方便");
        System.out.println();
    }

    // ==================== 5. 内存分配策略 ====================
    static void testMemoryAllocation() {
        System.out.println("--- 5. 内存分配策略 ---");

        System.out.println("  对象内存分配的优先级：");
        System.out.println("    1. 栈上分配（逃逸分析 + 标量替换）");
        System.out.println("    2. TLAB 分配（Thread Local Allocation Buffer）");
        System.out.println("    3. Eden 区分配");
        System.out.println("    4. 大对象直接进老年代");
        System.out.println();

        System.out.println("  TLAB (Thread Local Allocation Buffer)：");
        System.out.println("    - 每个线程在 Eden 区有一小块私有缓冲区");
        System.out.println("    - 线程分配对象时优先在 TLAB 中分配（无需加锁）");
        System.out.println("    - TLAB 用完才需要 CAS 竞争新的 TLAB");
        System.out.println("    - 参数：-XX:+UseTLAB（默认开启）");
        System.out.println("    - 默认大小：Eden 区的 1%");
        System.out.println();

        System.out.println("  大对象直接进老年代：");
        System.out.println("    - 避免在 Eden 和 Survivor 之间来回复制");
        System.out.println("    - 参数：-XX:PretenureSizeThreshold=1m（默认0，需配合 Serial/ParNew）");
        System.out.println("    - G1 中：超过 Region 大小一半的对象为 Humongous 对象");

        System.out.println("  【面试要点】TLAB 是解决多线程对象分配竞争的关键机制");
        System.out.println();
    }

    // ==================== 6. 逃逸分析 ====================
    static void testEscapeAnalysis() {
        System.out.println("--- 6. 逃逸分析 & JIT 优化 ---");

        System.out.println("  逃逸分析 (Escape Analysis)：分析对象的作用域");
        System.out.println("    - 方法逃逸：对象被方法外部引用（作为返回值、赋值给外部变量）");
        System.out.println("    - 线程逃逸：对象被其他线程访问（赋值给全局变量）");
        System.out.println("    - 不逃逸：对象只在方法内使用");
        System.out.println();

        System.out.println("  基于逃逸分析的优化：");
        System.out.println("    1. 栈上分配：不逃逸的对象直接在栈帧中分配，方法结束自动释放");
        System.out.println("       → 减少 GC 压力（不进堆，不需要回收）");
        System.out.println("    2. 标量替换：将对象拆解为基本类型字段，分别存入局部变量表");
        System.out.println("       → 对象不再整体存在，分散为标量（进一步优化）");
        System.out.println("    3. 锁消除：不逃逸的对象上的同步操作直接消除");
        System.out.println("       → StringBuffer.append 如果 buffer 不逃逸，去掉 synchronized");
        System.out.println();

        // 演示不逃逸的对象
        long start = System.nanoTime();
        for (int i = 0; i < 1_000_000; i++) {
            createPoint(i, i + 1); // Point 对象不逃逸，可能栈上分配
        }
        long time = System.nanoTime() - start;
        System.out.println("  创建100万个不逃逸对象耗时: " + time / 1_000_000 + " ms");
        System.out.println("  (JIT 编译后可能执行栈上分配或标量替换，不进堆)");
        System.out.println();

        System.out.println("  相关 JVM 参数：");
        System.out.println("    -XX:+DoEscapeAnalysis      开启逃逸分析（默认开启）");
        System.out.println("    -XX:+EliminateAllocations   标量替换（默认开启）");
        System.out.println("    -XX:+EliminateLocks         锁消除（默认开启）");

        System.out.println("  【面试要点】逃逸分析是 JIT 的重要优化，让对象可能不在堆上分配");
        System.out.println("  【面试要点】'Java 对象都在堆上分配' 不完全准确，JIT 可能栈上分配");
        System.out.println();
    }

    static int createPoint(int x, int y) {
        // Point 不逃逸：方法内创建，方法内使用，方法内销毁
        int[] point = {x, y};
        return point[0] + point[1];
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 对象创建的过程是什么？");
        System.out.println("A1: ①类加载检查 ②分配内存（指针碰撞/空闲列表 + TLAB/CAS）");
        System.out.println("    ③零值初始化 ④设置对象头 ⑤执行 <init> 构造方法。");
        System.out.println();
        System.out.println("Q2: 对象的内存布局是什么？对象头包含什么？");
        System.out.println("A2: 对象头 + 实例数据 + 对齐填充。");
        System.out.println("    对象头包含 Mark Word（锁信息、hashCode、GC年龄）");
        System.out.println("    和 Klass Pointer（类型指针）。数组还有长度字段。");
        System.out.println();
        System.out.println("Q3: 什么是逃逸分析？有什么优化？");
        System.out.println("A3: 分析对象作用域是否超出方法/线程。");
        System.out.println("    不逃逸的对象可以：①栈上分配 ②标量替换 ③锁消除。");
        System.out.println("    所以'Java 对象都在堆上'不完全准确。");
        System.out.println();
        System.out.println("Q4: 为什么 MaxTenuringThreshold 最大是 15？");
        System.out.println("A4: 因为 Mark Word 中 GC 年龄只有 4 位，最大值为 2^4-1=15。");
    }
}
