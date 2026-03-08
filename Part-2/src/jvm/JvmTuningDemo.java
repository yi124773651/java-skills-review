package jvm;

/**
 * JVM 调优参数与实战排查 — 工作中最实用的 JVM 知识
 *
 * 面试核心考点：
 * 1. 常用 JVM 参数分类与含义
 * 2. GC 日志分析
 * 3. 线上问题排查工具（jps / jstat / jmap / jstack / arthas）
 * 4. CPU 飙高排查流程
 * 5. 内存泄漏排查流程
 * 6. 线程死锁排查
 * 7. 常见调优策略
 *
 * JVM 参数分类：
 * ┌─────────────────────────────────────────────────────────────┐
 * │  -X 参数（非标准）          │ -XX 参数（不稳定）            │
 * │  -Xms  堆初始大小           │ -XX:+UseG1GC 布尔型           │
 * │  -Xmx  堆最大大小           │ -XX:MaxGCPauseMillis=200 KV型 │
 * │  -Xss  栈大小               │ -XX:+PrintGCDetails           │
 * │  -Xmn  年轻代大小           │ -XX:+HeapDumpOnOutOfMemoryError│
 * └─────────────────────────────────────────────────────────────┘
 */
public class JvmTuningDemo {

    public static void main(String[] args) {
        System.out.println("========== JVM 调优参数与实战排查 ==========\n");

        testCommonParameters();
        testGCLogAnalysis();
        testDiagnosticTools();
        testCPUTroubleshooting();
        testMemoryLeakTroubleshooting();
        testDeadlockTroubleshooting();
        testTuningStrategy();
        printSummary();
    }

    // ==================== 1. 常用 JVM 参数 ====================
    static void testCommonParameters() {
        System.out.println("--- 1. 常用 JVM 参数 ---");

        System.out.println("  【内存相关】");
        System.out.println("  ┌────────────────────────────────┬──────────────────────────────┐");
        System.out.println("  │ 参数                           │ 说明                         │");
        System.out.println("  ├────────────────────────────────┼──────────────────────────────┤");
        System.out.println("  │ -Xms512m                      │ 堆初始大小（建议=Xmx）       │");
        System.out.println("  │ -Xmx2g                        │ 堆最大大小                   │");
        System.out.println("  │ -Xmn256m                      │ 年轻代大小                   │");
        System.out.println("  │ -Xss512k                      │ 线程栈大小                   │");
        System.out.println("  │ -XX:MetaspaceSize=256m         │ 元空间初始阈值               │");
        System.out.println("  │ -XX:MaxMetaspaceSize=512m      │ 元空间最大值                 │");
        System.out.println("  │ -XX:MaxDirectMemorySize=256m   │ 直接内存最大值               │");
        System.out.println("  └────────────────────────────────┴──────────────────────────────┘");
        System.out.println();

        System.out.println("  【GC 相关】");
        System.out.println("  ┌────────────────────────────────┬──────────────────────────────┐");
        System.out.println("  │ -XX:+UseG1GC                  │ 使用 G1 收集器（JDK9+默认）  │");
        System.out.println("  │ -XX:+UseZGC                   │ 使用 ZGC 收集器              │");
        System.out.println("  │ -XX:MaxGCPauseMillis=200       │ G1 目标停顿时间              │");
        System.out.println("  │ -XX:NewRatio=2                 │ 老年代:年轻代 = 2:1          │");
        System.out.println("  │ -XX:SurvivorRatio=8            │ Eden:S0:S1 = 8:1:1           │");
        System.out.println("  │ -XX:MaxTenuringThreshold=15    │ 晋升年龄阈值                 │");
        System.out.println("  └────────────────────────────────┴──────────────────────────────┘");
        System.out.println();

        System.out.println("  【诊断相关（生产必备！）】");
        System.out.println("  ┌────────────────────────────────────────┬──────────────────────┐");
        System.out.println("  │ -XX:+HeapDumpOnOutOfMemoryError       │ OOM时自动dump堆      │");
        System.out.println("  │ -XX:HeapDumpPath=/tmp/heapdump.hprof  │ dump文件路径          │");
        System.out.println("  │ -Xlog:gc*:file=gc.log:time            │ GC日志（JDK9+统一）  │");
        System.out.println("  │ -XX:+PrintGCDetails (JDK8)            │ 详细GC日志（JDK8）   │");
        System.out.println("  └────────────────────────────────────────┴──────────────────────┘");
        System.out.println();

        System.out.println("  生产环境推荐配置（4核8G服务器）：");
        System.out.println("    -Xms4g -Xmx4g");
        System.out.println("    -XX:+UseG1GC -XX:MaxGCPauseMillis=200");
        System.out.println("    -XX:+HeapDumpOnOutOfMemoryError");
        System.out.println("    -XX:HeapDumpPath=/data/logs/heapdump.hprof");
        System.out.println("    -Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=5,filesize=10m");

        System.out.println("  【面试要点】生产环境必须加 HeapDumpOnOutOfMemoryError + GC日志");
        System.out.println();
    }

    // ==================== 2. GC 日志分析 ====================
    static void testGCLogAnalysis() {
        System.out.println("--- 2. GC 日志分析 ---");

        System.out.println("  JDK 8 GC 日志示例：");
        System.out.println("    [GC (Allocation Failure)");
        System.out.println("     [PSYoungGen: 76288K->10720K(89088K)]");
        System.out.println("     76288K->21480K(294400K), 0.0156ms]");
        System.out.println();
        System.out.println("    解读：");
        System.out.println("    - GC 原因：Allocation Failure（Eden 满）");
        System.out.println("    - 年轻代：76288K → 10720K（容量89088K）");
        System.out.println("    - 整个堆：76288K → 21480K（容量294400K）");
        System.out.println("    - 耗时：0.0156ms");
        System.out.println();

        System.out.println("  JDK 9+ 统一日志格式（-Xlog:gc*）：");
        System.out.println("    [0.123s][info][gc] GC(0) Pause Young (Normal)");
        System.out.println("    [0.123s][info][gc] GC(0) Eden: 24M->0M(25M) Survivors: 0M->3M(4M)");
        System.out.println("    [0.123s][info][gc] GC(0) Old: 0M->2M(50M)");
        System.out.println("    [0.123s][info][gc] GC(0) Pause Young 24M->5M(79M) 3.456ms");
        System.out.println();

        System.out.println("  GC 日志分析工具：");
        System.out.println("    - GCViewer：开源 GC 日志可视化");
        System.out.println("    - GCEasy (gceasy.io)：在线分析，自动诊断");
        System.out.println("    - JFR (Java Flight Recorder)：JVM 内置性能记录器");

        System.out.println("  【面试要点】关注 GC 频率、GC 耗时、GC 后老年代占用三个指标");
        System.out.println();
    }

    // ==================== 3. 诊断工具 ====================
    static void testDiagnosticTools() {
        System.out.println("--- 3. JVM 诊断工具 ---");

        System.out.println("  【JDK 自带命令行工具】");
        System.out.println("  ┌────────────┬──────────────────────────────────────────────┐");
        System.out.println("  │ 工具       │ 用途                                         │");
        System.out.println("  ├────────────┼──────────────────────────────────────────────┤");
        System.out.println("  │ jps        │ 查看 Java 进程 PID                           │");
        System.out.println("  │ jstat      │ 查看 GC 统计信息（堆使用、GC 次数/耗时）    │");
        System.out.println("  │ jinfo      │ 查看/修改 JVM 参数                           │");
        System.out.println("  │ jmap       │ 堆内存快照 (heap dump)                       │");
        System.out.println("  │ jstack     │ 线程快照 (thread dump)                       │");
        System.out.println("  │ jcmd       │ 综合诊断工具（替代上述多个工具）             │");
        System.out.println("  └────────────┴──────────────────────────────────────────────┘");
        System.out.println();

        System.out.println("  常用命令：");
        System.out.println("    jps -l                          # 查看 Java 进程");
        System.out.println("    jstat -gcutil <pid> 1000 10     # 每秒打印GC统计，共10次");
        System.out.println("    jmap -heap <pid>                # 查看堆内存分布");
        System.out.println("    jmap -dump:format=b,file=heap.hprof <pid>  # 导出堆快照");
        System.out.println("    jstack <pid>                    # 打印线程堆栈");
        System.out.println("    jstack -l <pid>                 # 包含锁信息");
        System.out.println();

        System.out.println("  【可视化工具】");
        System.out.println("    - MAT (Memory Analyzer Tool)：Eclipse 出品，分析 heap dump");
        System.out.println("    - VisualVM：JDK 自带，实时监控 CPU/内存/线程");
        System.out.println("    - JConsole：JMX 监控工具");
        System.out.println("    - JFR + JMC：Java Flight Recorder + Mission Control");
        System.out.println();

        System.out.println("  【Arthas（阿里开源，生产利器！）】");
        System.out.println("    - dashboard          # 实时面板：CPU/内存/GC/线程");
        System.out.println("    - thread -n 3        # 最忙的3个线程");
        System.out.println("    - thread -b          # 查看阻塞线程");
        System.out.println("    - heapdump /tmp/h.hprof  # 导出堆快照");
        System.out.println("    - sc -d ClassName    # 查看类加载信息");
        System.out.println("    - watch Class method '{params, returnObj}'  # 实时观测方法");
        System.out.println("    - trace Class method  # 方法调用链路耗时");
        System.out.println("    - jad ClassName       # 反编译（线上验证代码版本）");

        System.out.println("  【面试要点】线上不要直接 jmap -dump（STW风险），用 Arthas 或 JFR");
        System.out.println("  【面试要点】Arthas 的 trace/watch 是排查慢接口的利器");
        System.out.println();
    }

    // ==================== 4. CPU 飙高排查 ====================
    static void testCPUTroubleshooting() {
        System.out.println("--- 4. CPU 飙高排查流程（高频面试题！）---");

        System.out.println("  排查步骤（Linux 环境）：");
        System.out.println();
        System.out.println("  步骤1：找到 CPU 高的 Java 进程");
        System.out.println("    $ top                                  # 找到 PID");
        System.out.println();
        System.out.println("  步骤2：找到 CPU 高的线程");
        System.out.println("    $ top -Hp <pid>                        # 按线程显示");
        System.out.println("    记录线程 TID（十进制），如 12345");
        System.out.println();
        System.out.println("  步骤3：将线程 ID 转为十六进制");
        System.out.println("    $ printf '%x\\n' 12345                  # → 3039");
        System.out.println();
        System.out.println("  步骤4：在 jstack 中搜索该线程");
        System.out.println("    $ jstack <pid> | grep -A 20 '0x3039'");
        System.out.println("    查看线程堆栈，定位到具体代码行");
        System.out.println();

        System.out.println("  Arthas 更简单：");
        System.out.println("    $ thread -n 3          # 直接显示CPU最高的3个线程及堆栈");
        System.out.println();

        System.out.println("  常见 CPU 飙高原因：");
        System.out.println("    1. 死循环 / 无限递归");
        System.out.println("    2. 频繁 Full GC（GC线程占CPU）→ jstat 确认");
        System.out.println("    3. 大量正则计算（回溯导致 CPU 消耗大）");
        System.out.println("    4. 加密/序列化等计算密集操作");
        System.out.println("    5. 线程死锁导致 CPU 自旋");

        System.out.println("  【面试要点】top → top -Hp → printf十六进制 → jstack grep，必须熟练！");
        System.out.println();
    }

    // ==================== 5. 内存泄漏排查 ====================
    static void testMemoryLeakTroubleshooting() {
        System.out.println("--- 5. 内存泄漏排查流程 ---");

        System.out.println("  现象：");
        System.out.println("    - 堆内存持续增长，GC 后无法回收");
        System.out.println("    - Full GC 越来越频繁");
        System.out.println("    - 最终 OOM");
        System.out.println();

        System.out.println("  排查步骤：");
        System.out.println("    1. 确认内存趋势");
        System.out.println("       $ jstat -gcutil <pid> 5000      # 每5秒一次，观察老年代增长");
        System.out.println("       关注: O(老年代使用率) 持续上升不回落 → 疑似泄漏");
        System.out.println();
        System.out.println("    2. 获取堆快照");
        System.out.println("       方法A: 预设参数（推荐）");
        System.out.println("         -XX:+HeapDumpOnOutOfMemoryError");
        System.out.println("       方法B: 手动导出");
        System.out.println("         $ jmap -dump:format=b,file=heap.hprof <pid>");
        System.out.println("       方法C: Arthas");
        System.out.println("         heapdump /tmp/heap.hprof");
        System.out.println();
        System.out.println("    3. 用 MAT 分析堆快照");
        System.out.println("       - Leak Suspects Report：自动分析可疑泄漏点");
        System.out.println("       - Dominator Tree：按对象大小排序");
        System.out.println("       - Histogram：按类统计实例数和大小");
        System.out.println("       - GC Roots 路径：找到持有泄漏对象的引用链");
        System.out.println();

        System.out.println("  常见内存泄漏场景：");
        System.out.println("    1. 集合类持有对象引用不释放（Map/List 只加不删）");
        System.out.println("    2. ThreadLocal 未及时 remove（线程池场景）");
        System.out.println("    3. 连接/流未关闭（数据库连接、IO流）");
        System.out.println("    4. 监听器/回调未注销");
        System.out.println("    5. 静态集合引用不断增长");
        System.out.println("    6. 内部类持有外部类引用（匿名内部类持有 Activity 等）");

        System.out.println("  【面试要点】生产环境必须预设 HeapDumpOnOutOfMemoryError");
        System.out.println("  【面试要点】MAT 分析关注 Dominator Tree 和 GC Roots 引用链");
        System.out.println();
    }

    // ==================== 6. 线程死锁排查 ====================
    static void testDeadlockTroubleshooting() {
        System.out.println("--- 6. 线程死锁排查 ---");

        System.out.println("  排查方式：");
        System.out.println();
        System.out.println("  方式1: jstack");
        System.out.println("    $ jstack -l <pid>");
        System.out.println("    # 输出末尾会有 'Found one Java-level deadlock' 提示");
        System.out.println("    # 并给出死锁线程和锁的持有/等待关系");
        System.out.println();
        System.out.println("  方式2: Arthas");
        System.out.println("    $ thread -b              # 直接显示阻塞线程");
        System.out.println();
        System.out.println("  方式3: VisualVM / JConsole");
        System.out.println("    图形化界面直接检测死锁");
        System.out.println();
        System.out.println("  方式4: 代码中检测");
        System.out.println("    ThreadMXBean mxBean = ManagementFactory.getThreadMXBean();");
        System.out.println("    long[] deadlockedThreads = mxBean.findDeadlockedThreads();");
        System.out.println();

        // 演示代码检测
        java.lang.management.ThreadMXBean mxBean = java.lang.management.ManagementFactory.getThreadMXBean();
        long[] deadlocked = mxBean.findDeadlockedThreads();
        System.out.println("  当前死锁线程: " + (deadlocked == null ? "无" : deadlocked.length + "个"));

        System.out.println("  【面试要点】jstack 可以自动检测死锁，输出锁的持有关系");
        System.out.println();
    }

    // ==================== 7. 调优策略 ====================
    static void testTuningStrategy() {
        System.out.println("--- 7. 常见调优策略 ---");

        System.out.println("  调优目标：");
        System.out.println("    - 低延迟场景：减少 GC 停顿时间（Web 应用、交易系统）");
        System.out.println("    - 高吞吐场景：最大化应用运行时间占比（批处理、后台计算）");
        System.out.println();

        System.out.println("  常见调优策略：");
        System.out.println("    1. Xms = Xmx：避免堆大小动态调整的开销");
        System.out.println("    2. 合理设置年轻代大小：对象存活率低 → 增大年轻代 → 减少 Minor GC");
        System.out.println("    3. 选择合适的收集器：");
        System.out.println("       - 低延迟 + 堆 < 16GB → G1");
        System.out.println("       - 超低延迟 + 大堆 → ZGC");
        System.out.println("       - 高吞吐 → Parallel");
        System.out.println("    4. 避免大对象：大对象直接进老年代，增加 Full GC 频率");
        System.out.println("    5. 合理使用缓存：设置上限，使用 LRU 淘汰策略");
        System.out.println("    6. 关注 Metaspace：动态代理/反射多时增大 MetaspaceSize");
        System.out.println();

        System.out.println("  Full GC 频繁的排查清单：");
        System.out.println("    □ System.gc() 调用？→ 加 -XX:+DisableExplicitGC");
        System.out.println("    □ 老年代太小？→ 增大 -Xmx 或调整 NewRatio");
        System.out.println("    □ 内存泄漏？→ MAT 分析 heap dump");
        System.out.println("    □ 大对象过多？→ 检查大数组、大字符串");
        System.out.println("    □ Metaspace 不足？→ 增大 MaxMetaspaceSize");
        System.out.println("    □ 晋升过快？→ 检查 Survivor 区大小和年龄阈值");

        System.out.println("  【面试要点】调优的核心是减少 Full GC，关注 GC 日志的频率和耗时");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 生产环境 JVM 参数怎么配？");
        System.out.println("A1: -Xms=-Xmx（避免动态调整）、选择合适的 GC（大多用 G1）、");
        System.out.println("    必须开启 HeapDumpOnOutOfMemoryError 和 GC 日志。");
        System.out.println("    一般堆大小为物理内存的 50%-70%。");
        System.out.println();
        System.out.println("Q2: 线上 CPU 飙高怎么排查？");
        System.out.println("A2: top找进程 → top -Hp找线程 → printf转十六进制 → jstack grep定位代码。");
        System.out.println("    或直接用 Arthas: thread -n 3。");
        System.out.println("    常见原因：死循环、频繁Full GC、正则回溯。");
        System.out.println();
        System.out.println("Q3: 线上内存泄漏怎么排查？");
        System.out.println("A3: jstat 观察老年代增长趋势 → 获取 heap dump（预设参数或jmap）");
        System.out.println("    → MAT 分析（Dominator Tree + Leak Suspects）→ 找到 GC Roots 引用链。");
        System.out.println("    常见原因：集合只加不删、ThreadLocal未remove、连接未关闭。");
        System.out.println();
        System.out.println("Q4: 你用过哪些 JVM 诊断工具？");
        System.out.println("A4: JDK自带: jps/jstat/jmap/jstack/jcmd，可视化: MAT/VisualVM，");
        System.out.println("    生产利器: Arthas（dashboard/thread/trace/watch/heapdump）。");
        System.out.println("    线上优先用 Arthas，非侵入式，不需要重启应用。");
    }
}
