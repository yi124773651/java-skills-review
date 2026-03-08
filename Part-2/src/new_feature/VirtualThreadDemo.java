package new_feature;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;

/**
 * 虚拟线程 (Virtual Threads) — Java 21 最重磅新特性
 *
 * 面试核心考点：
 * 1. 虚拟线程 vs 平台线程：用户态调度 vs 内核态调度
 * 2. 虚拟线程的实现原理：Continuation + Scheduler (ForkJoinPool)
 * 3. 虚拟线程适用场景：IO 密集型任务（非 CPU 密集型！）
 * 4. 虚拟线程的创建方式：Thread.ofVirtual / Executors.newVirtualThreadPerTaskExecutor
 * 5. 虚拟线程的注意事项：不要池化、避免 synchronized (用 ReentrantLock)
 * 6. Structured Concurrency 结构化并发 (Preview)
 * 7. Scoped Values (Preview) — ThreadLocal 的替代方案
 *
 * 线程模型对比：
 * ┌──────────────────────────────────────────────────────────┐
 * │          Platform Thread           Virtual Thread        │
 * │  ┌──────┐   1:1    ┌──────┐    ┌──────┐  M:N  ┌──────┐ │
 * │  │ Java │ ───────► │ OS   │    │ Java │ ────► │ OS   │ │
 * │  │Thread│          │Thread│    │VThread│       │Thread│ │
 * │  └──────┘          └──────┘    └──────┘       └──────┘ │
 * │                                   ...           ↑       │
 * │  内存: ~1MB/线程                │ VThread│ ────┘        │
 * │  数量: 几千个                   └──────┘               │
 * │                                内存: ~几KB/线程         │
 * │                                数量: 数百万个           │
 * └──────────────────────────────────────────────────────────┘
 */
public class VirtualThreadDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== 虚拟线程 (Java 21) ==========\n");

        testCreateVirtualThread();
        testVirtualThreadExecutor();
        testPerformanceComparison();
        testPinning();
        testBestPractice();
        printSummary();
    }

    // ==================== 1. 创建虚拟线程 ====================
    static void testCreateVirtualThread() throws Exception {
        System.out.println("--- 1. 创建虚拟线程 ---");

        // 方式1: Thread.ofVirtual()
        Thread vThread1 = Thread.ofVirtual()
                .name("vthread-1")
                .start(() -> {
                    System.out.println("  方式1: " + Thread.currentThread());
                    System.out.println("    isVirtual: " + Thread.currentThread().isVirtual());
                });
        vThread1.join();

        // 方式2: Thread.startVirtualThread (快捷方式)
        Thread vThread2 = Thread.startVirtualThread(() -> {
            System.out.println("  方式2: Thread.startVirtualThread → " + Thread.currentThread());
        });
        vThread2.join();

        // 方式3: Thread.ofVirtual().factory() 创建工厂
        ThreadFactory factory = Thread.ofVirtual().name("worker-", 0).factory();
        Thread vThread3 = factory.newThread(() -> {
            System.out.println("  方式3: ThreadFactory → " + Thread.currentThread());
        });
        vThread3.start();
        vThread3.join();

        // 对比：平台线程
        Thread pThread = Thread.ofPlatform()
                .name("platform-1")
                .start(() -> {
                    System.out.println("  平台线程: " + Thread.currentThread());
                    System.out.println("    isVirtual: " + Thread.currentThread().isVirtual());
                });
        pThread.join();

        System.out.println("  【面试要点】虚拟线程是用户态线程，由 JVM 调度，不由 OS 调度");
        System.out.println();
    }

    // ==================== 2. 虚拟线程 ExecutorService ====================
    static void testVirtualThreadExecutor() throws Exception {
        System.out.println("--- 2. Executors.newVirtualThreadPerTaskExecutor ---");

        // 推荐的使用方式：每个任务一个虚拟线程
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures = new ArrayList<>();

            for (int i = 0; i < 5; i++) {
                final int taskId = i;
                futures.add(executor.submit(() -> {
                    Thread.sleep(100); // 模拟 IO
                    return "Task-" + taskId + " done by " + Thread.currentThread();
                }));
            }

            for (var future : futures) {
                System.out.println("  " + future.get());
            }
        } // try-with-resources: executor 自动 shutdown
        System.out.println("  【面试要点】不要池化虚拟线程！每次用完即弃，创建成本极低");
        System.out.println("  【面试要点】newVirtualThreadPerTaskExecutor 是最推荐的使用方式");
        System.out.println();
    }

    // ==================== 3. 性能对比 ====================
    static void testPerformanceComparison() throws Exception {
        System.out.println("--- 3. 性能对比：平台线程 vs 虚拟线程 ---");

        int taskCount = 10_000;

        // 虚拟线程：轻松创建 10000 个
        Instant vStart = Instant.now();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < taskCount; i++) {
                futures.add(executor.submit(() -> {
                    Thread.sleep(Duration.ofMillis(100));
                    return null;
                }));
            }
            for (var f : futures) f.get();
        }
        long vTime = Duration.between(vStart, Instant.now()).toMillis();

        // 平台线程池：受限于线程数
        Instant pStart = Instant.now();
        try (var executor = Executors.newFixedThreadPool(200)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < taskCount; i++) {
                futures.add(executor.submit(() -> {
                    Thread.sleep(Duration.ofMillis(100));
                    return null;
                }));
            }
            for (var f : futures) f.get();
        }
        long pTime = Duration.between(pStart, Instant.now()).toMillis();

        System.out.println("  任务数: " + taskCount + " (每个 sleep 100ms)");
        System.out.println("  虚拟线程耗时: " + vTime + " ms");
        System.out.println("  平台线程(200)耗时: " + pTime + " ms");
        System.out.println("  速度比: " + String.format("%.1f", (double) pTime / vTime) + "x");

        System.out.println("  【面试要点】虚拟线程优势在 IO 密集型场景，10000 个并发 IO 任务轻松处理");
        System.out.println("  【面试要点】CPU 密集型任务虚拟线程没有优势（最终都在平台线程上执行）");
        System.out.println();
    }

    // ==================== 4. Pinning 问题（重要陷阱）====================
    static void testPinning() throws Exception {
        System.out.println("--- 4. Pinning 问题（虚拟线程陷阱）---");

        System.out.println("  虚拟线程在以下情况会 'pinned' 到载体线程（无法卸载）：");
        System.out.println("    1. 在 synchronized 块/方法中阻塞");
        System.out.println("    2. 执行 native 方法或 FFM 操作");
        System.out.println();

        // ❌ 反模式：synchronized 中进行 IO
        System.out.println("  ❌ 反模式:");
        System.out.println("    synchronized (lock) {");
        System.out.println("        // IO 操作 → 虚拟线程被 pin 到载体线程");
        System.out.println("        socket.read();");
        System.out.println("    }");
        System.out.println();

        // ✅ 正确做法：使用 ReentrantLock
        System.out.println("  ✅ 正确做法:");
        System.out.println("    private final ReentrantLock lock = new ReentrantLock();");
        System.out.println("    lock.lock();");
        System.out.println("    try {");
        System.out.println("        socket.read(); // 虚拟线程可以正常卸载");
        System.out.println("    } finally {");
        System.out.println("        lock.unlock();");
        System.out.println("    }");

        // 实际演示 ReentrantLock 配合虚拟线程
        var lock = new java.util.concurrent.locks.ReentrantLock();
        var counter = new int[]{0};

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 1000; i++) {
                executor.submit(() -> {
                    lock.lock();
                    try {
                        counter[0]++;
                    } finally {
                        lock.unlock();
                    }
                });
            }
        }
        System.out.println();
        System.out.println("  ReentrantLock + 虚拟线程: counter = " + counter[0]);

        System.out.println("  【面试要点】虚拟线程中用 ReentrantLock 替代 synchronized");
        System.out.println("  【面试要点】-Djdk.tracePinnedThreads=short 可检测 pinning 问题");
        System.out.println();
    }

    // ==================== 5. 最佳实践 ====================
    static void testBestPractice() {
        System.out.println("--- 5. 虚拟线程最佳实践 ---");

        System.out.println("  ✅ 适合虚拟线程的场景：");
        System.out.println("    - Web 服务器处理 HTTP 请求（每个请求一个虚拟线程）");
        System.out.println("    - 数据库查询");
        System.out.println("    - 远程服务调用 (RPC/HTTP)");
        System.out.println("    - 文件 IO");
        System.out.println("    - 消息队列消费");
        System.out.println();

        System.out.println("  ❌ 不适合的场景：");
        System.out.println("    - CPU 密集型计算（用平台线程或 parallelStream）");
        System.out.println("    - 大量使用 synchronized 的遗留代码");
        System.out.println("    - 依赖 ThreadLocal 做大量缓存（虚拟线程数量可能很大）");
        System.out.println();

        System.out.println("  核心原则：");
        System.out.println("    1. 不要池化虚拟线程（创建成本 ≈ 创建对象）");
        System.out.println("    2. 用 ReentrantLock 替代 synchronized");
        System.out.println("    3. 谨慎使用 ThreadLocal（虚拟线程数量可能达百万）");
        System.out.println("    4. 不要在虚拟线程中做 CPU 密集计算");
        System.out.println("    5. 用 try-with-resources 管理 ExecutorService 生命周期");
        System.out.println();

        System.out.println("  Spring Boot 3.2+ 虚拟线程支持：");
        System.out.println("    application.properties:");
        System.out.println("    spring.threads.virtual.enabled=true");
        System.out.println("    → Tomcat 为每个请求创建一个虚拟线程");
        System.out.println();

        System.out.println("  【面试要点】虚拟线程让 '一个请求一个线程' 模型重新可行");
        System.out.println("  【面试要点】Spring Boot 3.2+ 一行配置即可启用虚拟线程");
        System.out.println();
    }

    // ==================== 面试总结 ====================
    static void printSummary() {
        System.out.println("========== 面试高频问题总结 ==========");
        System.out.println();
        System.out.println("Q1: 虚拟线程和平台线程有什么区别？");
        System.out.println("A1: 平台线程是 1:1 映射 OS 线程，创建成本高（~1MB栈），数量受限（数千个）。");
        System.out.println("    虚拟线程是用户态线程，M:N 映射到 OS 线程，创建成本极低（~几KB），");
        System.out.println("    可创建数百万个。JVM 通过 Continuation 实现挂起/恢复。");
        System.out.println();
        System.out.println("Q2: 虚拟线程的原理是什么？");
        System.out.println("A2: 底层基于 Continuation（续体）+ ForkJoinPool 调度器。");
        System.out.println("    当虚拟线程执行 IO 操作时，JVM 将其从载体线程上卸载（unmount），");
        System.out.println("    保存栈帧到堆内存。IO 完成后再挂载（mount）到可用的载体线程上继续执行。");
        System.out.println("    这样少量平台线程就能运行大量虚拟线程。");
        System.out.println();
        System.out.println("Q3: 虚拟线程为什么不能替代所有线程池？");
        System.out.println("A3: 虚拟线程只对 IO 密集型任务有优势。");
        System.out.println("    CPU 密集型任务最终还是在平台线程上执行，虚拟线程反而增加调度开销。");
        System.out.println("    另外要注意 Pinning 问题：synchronized 块中的阻塞操作会导致虚拟线程");
        System.out.println("    无法从载体线程卸载，抵消虚拟线程的优势。");
        System.out.println();
        System.out.println("Q4: 使用虚拟线程有什么注意事项？");
        System.out.println("A4: ①不要池化（每次新建，成本极低）②用 ReentrantLock 替代 synchronized");
        System.out.println("    ③谨慎使用 ThreadLocal（虚拟线程可能有百万个）④不要用于 CPU 密集计算");
        System.out.println("    ⑤Spring Boot 3.2+ 加一行配置即可启用。");
    }
}
