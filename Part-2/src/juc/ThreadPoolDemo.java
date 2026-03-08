package juc;

/**
 * 线程池 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. 线程池的7个核心参数
 * 2. 线程池的工作流程
 * 3. 4种拒绝策略
 * 4. 为什么不推荐用 Executors 创建线程池（阿里规约）
 * 5. 线程池的5种状态
 * 6. execute() vs submit()
 * 7. ScheduledThreadPoolExecutor 定时任务
 * 8. ForkJoinPool 分治框架
 * 9. 如何合理配置线程池大小
 *
 * 线程池继承体系：
 *
 *   Executor (接口)
 *    └── ExecutorService (接口)
 *         ├── AbstractExecutorService
 *         │    └── ThreadPoolExecutor ★核心
 *         │         └── ScheduledThreadPoolExecutor
 *         └── ForkJoinPool
 *
 * 线程池工作流程：
 *
 *   提交任务 → 核心线程未满？ ──是──► 创建核心线程执行
 *                  │否
 *                  ▼
 *             队列未满？ ──────是──► 放入阻塞队列
 *                  │否
 *                  ▼
 *           最大线程未满？ ──是──► 创建非核心线程执行
 *                  │否
 *                  ▼
 *              执行拒绝策略
 */

import java.util.concurrent.*;
import java.util.List;
import java.util.ArrayList;

public class ThreadPoolDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== 线程池 ==========\n");

        testThreadPoolExecutor();
        testRejectionPolicy();
        testExecuteVsSubmit();
        testScheduledPool();
        testForkJoinPool();
        testPoolSizing();
        printSummary();
    }

    // ==================== 1. ThreadPoolExecutor 7个核心参数 ====================
    public static void testThreadPoolExecutor() throws InterruptedException {
        System.out.println("--- 1. ThreadPoolExecutor 7个核心参数 ---");

        /**
         * 参数解析：
         * 1. corePoolSize    = 2   核心线程数（常驻）
         * 2. maximumPoolSize = 4   最大线程数
         * 3. keepAliveTime   = 60  非核心线程空闲存活时间
         * 4. unit            = SECONDS  时间单位
         * 5. workQueue       = ArrayBlockingQueue(2)  阻塞队列
         * 6. threadFactory   = defaultThreadFactory  线程工厂
         * 7. handler         = AbortPolicy  拒绝策略
         */
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2,                                     // corePoolSize
                4,                                     // maximumPoolSize
                60, TimeUnit.SECONDS,                  // keepAliveTime + unit
                new ArrayBlockingQueue<>(2),           // workQueue
                Executors.defaultThreadFactory(),       // threadFactory
                new ThreadPoolExecutor.AbortPolicy()   // handler
        );

        // 提交6个任务观察线程池行为
        System.out.println("  提交6个任务到线程池(core=2, max=4, queue=2):");
        for (int i = 1; i <= 6; i++) {
            final int taskId = i;
            try {
                pool.execute(() -> {
                    System.out.println("  Task-" + taskId + " 由 " + Thread.currentThread().getName() + " 执行");
                    try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                });
                System.out.println("    提交Task-" + taskId + " → 活跃:" + pool.getActiveCount()
                        + " 池大小:" + pool.getPoolSize() + " 队列:" + pool.getQueue().size());
            } catch (RejectedExecutionException e) {
                System.out.println("    提交Task-" + taskId + " → 被拒绝! (超出max+queue容量)");
            }
        }

        // 第7个任务会被拒绝 (max=4 + queue=2 = 6 已满)
        try {
            pool.execute(() -> System.out.println("  Task-7"));
        } catch (RejectedExecutionException e) {
            System.out.println("    提交Task-7 → 被拒绝! RejectedExecutionException");
        }

        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);

        System.out.println("\n  ┌──────────────────┬──────────────────────────────────┐");
        System.out.println("  │     参数          │         说明                      │");
        System.out.println("  ├──────────────────┼──────────────────────────────────┤");
        System.out.println("  │ corePoolSize     │ 核心线程数，不会被回收             │");
        System.out.println("  │ maximumPoolSize  │ 最大线程数(core+非core)           │");
        System.out.println("  │ keepAliveTime    │ 非核心线程空闲存活时间             │");
        System.out.println("  │ workQueue        │ 任务等待队列                       │");
        System.out.println("  │ threadFactory    │ 创建线程的工厂(可自定义命名)       │");
        System.out.println("  │ handler          │ 拒绝策略(队列满且达最大线程数)     │");
        System.out.println("  └──────────────────┴──────────────────────────────────┘\n");
    }

    // ==================== 2. 4种拒绝策略 ====================
    public static void testRejectionPolicy() {
        System.out.println("--- 2. 4种拒绝策略 ---");

        System.out.println("  ┌────────────────────────┬──────────────────────────────┐");
        System.out.println("  │      拒绝策略          │         行为                  │");
        System.out.println("  ├────────────────────────┼──────────────────────────────┤");
        System.out.println("  │ AbortPolicy (默认)     │ 抛出 RejectedExecutionException│");
        System.out.println("  │ CallerRunsPolicy       │ 由提交任务的线程自己执行       │");
        System.out.println("  │ DiscardPolicy          │ 静默丢弃，不抛异常            │");
        System.out.println("  │ DiscardOldestPolicy    │ 丢弃队列中最旧的任务          │");
        System.out.println("  └────────────────────────┴──────────────────────────────┘");

        // CallerRunsPolicy 演示
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                1, 1, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1),
                new ThreadPoolExecutor.CallerRunsPolicy() // 调用者执行
        );

        for (int i = 1; i <= 4; i++) {
            final int id = i;
            pool.execute(() -> {
                System.out.println("  Task-" + id + " 由 " + Thread.currentThread().getName() + " 执行");
                try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
        }
        pool.shutdown();
        try { pool.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        System.out.println("  【注意】CallerRunsPolicy 会让main线程执行任务，起到降速效果\n");
    }

    // ==================== 3. execute() vs submit() ====================
    public static void testExecuteVsSubmit() throws Exception {
        System.out.println("--- 3. execute() vs submit() ---");

        ExecutorService pool = Executors.newFixedThreadPool(2);

        // execute: 无返回值，异常直接抛出
        pool.execute(() -> System.out.println("  execute(): 无返回值, 线程=" + Thread.currentThread().getName()));

        // submit(Runnable): 返回 Future<?>
        Future<?> f1 = pool.submit(() -> System.out.println("  submit(Runnable): 返回Future"));
        f1.get(); // 等待完成

        // submit(Callable): 返回 Future<T>，可获取返回值
        Future<String> f2 = pool.submit(() -> {
            Thread.sleep(100);
            return "Callable 的返回值";
        });
        System.out.println("  submit(Callable): " + f2.get());

        // submit 异常被 Future 吞掉
        Future<?> f3 = pool.submit(() -> {
            throw new RuntimeException("submit中的异常");
        });
        try {
            f3.get(); // 调用 get() 时才会抛出 ExecutionException
        } catch (ExecutionException e) {
            System.out.println("  submit异常: 需要 get() 才能获取 → " + e.getCause().getMessage());
        }

        pool.shutdown();

        System.out.println("  ┌──────────────┬──────────────────┬──────────────────┐");
        System.out.println("  │    对比项     │    execute()     │    submit()      │");
        System.out.println("  ├──────────────┼──────────────────┼──────────────────┤");
        System.out.println("  │  返回值      │    void          │    Future<T>     │");
        System.out.println("  │  异常处理    │    直接抛出       │    封装在Future  │");
        System.out.println("  │  参数类型    │    Runnable      │    Runnable/Callable│");
        System.out.println("  └──────────────┴──────────────────┴──────────────────┘\n");
    }

    // ==================== 4. ScheduledThreadPoolExecutor ====================
    public static void testScheduledPool() throws InterruptedException {
        System.out.println("--- 4. ScheduledThreadPoolExecutor 定时任务 ---");

        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

        // 延迟执行
        System.out.println("  提交延迟任务(200ms后执行)...");
        scheduler.schedule(() -> {
            System.out.println("  [延迟任务] 200ms后执行");
        }, 200, TimeUnit.MILLISECONDS);

        // 固定速率执行
        ScheduledFuture<?> fixedRate = scheduler.scheduleAtFixedRate(() -> {
            System.out.println("  [fixedRate] 周期执行 at " + System.currentTimeMillis() % 10000);
        }, 100, 200, TimeUnit.MILLISECONDS);

        Thread.sleep(600);
        fixedRate.cancel(false);

        scheduler.shutdown();
        scheduler.awaitTermination(2, TimeUnit.SECONDS);

        System.out.println("  【面试要点】scheduleAtFixedRate: 按固定频率; scheduleWithFixedDelay: 按固定延迟\n");
    }

    // ==================== 5. ForkJoinPool ====================
    public static void testForkJoinPool() throws Exception {
        System.out.println("--- 5. ForkJoinPool 分治框架 ---");

        // 计算 1+2+...+100 (分治)
        ForkJoinPool forkJoinPool = new ForkJoinPool();
        SumTask task = new SumTask(1, 100);
        Integer result = forkJoinPool.invoke(task);

        System.out.println("  ForkJoinPool 计算 1+2+...+100 = " + result);
        System.out.println("  并行度: " + forkJoinPool.getParallelism());
        System.out.println("  【原理】工作窃取(Work-Stealing)：空闲线程从其他线程的双端队列尾部窃取任务");
        System.out.println("  【应用】Java8 parallelStream() 底层使用 ForkJoinPool.commonPool()\n");

        forkJoinPool.shutdown();
    }

    static class SumTask extends RecursiveTask<Integer> {
        private final int start, end;
        private static final int THRESHOLD = 10;

        SumTask(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        protected Integer compute() {
            if (end - start <= THRESHOLD) {
                int sum = 0;
                for (int i = start; i <= end; i++) sum += i;
                return sum;
            }
            int mid = (start + end) / 2;
            SumTask left = new SumTask(start, mid);
            SumTask right = new SumTask(mid + 1, end);
            left.fork();  // 异步执行左半部分
            int rightResult = right.compute(); // 同步执行右半部分
            int leftResult = left.join();      // 等待左半部分结果
            return leftResult + rightResult;
        }
    }

    // ==================== 6. 线程池大小配置 ====================
    public static void testPoolSizing() {
        System.out.println("--- 6. 如何合理配置线程池大小 ---");

        int cpuCores = Runtime.getRuntime().availableProcessors();
        System.out.println("  当前CPU核心数: " + cpuCores);

        System.out.println("  ┌──────────────────┬──────────────────────────────────┐");
        System.out.println("  │    任务类型       │       推荐线程数                  │");
        System.out.println("  ├──────────────────┼──────────────────────────────────┤");
        System.out.println("  │  CPU密集型        │  N+1 (N=CPU核心数)               │");
        System.out.println("  │  IO密集型         │  2N 或 N/(1-阻塞系数)            │");
        System.out.println("  │  混合型           │  拆分为CPU密集和IO密集两个池      │");
        System.out.println("  └──────────────────┴──────────────────────────────────┘");
        System.out.println("  CPU密集型(" + cpuCores + "+1): " + (cpuCores + 1) + " 个线程");
        System.out.println("  IO密集型(2*" + cpuCores + "): " + (cpuCores * 2) + " 个线程");

        System.out.println("\n  【阿里规约】为什么不推荐使用 Executors 创建线程池？");
        System.out.println("    newFixedThreadPool / newSingleThreadExecutor:");
        System.out.println("      → 队列是 LinkedBlockingQueue(无界), 可能OOM");
        System.out.println("    newCachedThreadPool / newScheduledThreadPool:");
        System.out.println("      → maximumPoolSize=Integer.MAX_VALUE, 可能创建大量线程导致OOM");
        System.out.println("    ★ 应使用 ThreadPoolExecutor 手动指定参数\n");
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== 线程池 面试总结 ==========");
        System.out.println("Q1: 线程池的7个参数是什么？");
        System.out.println("  → corePoolSize, maximumPoolSize, keepAliveTime, unit,");
        System.out.println("    workQueue, threadFactory, handler");

        System.out.println("Q2: 线程池的工作流程？");
        System.out.println("  → 提交任务→core未满→创建核心线程");
        System.out.println("  → core满→队列未满→入队等待");
        System.out.println("  → 队列满→max未满→创建非核心线程");
        System.out.println("  → max满→执行拒绝策略");

        System.out.println("Q3: 线程池有哪几种状态？");
        System.out.println("  → RUNNING→SHUTDOWN(不接新任务)→STOP(中断执行中任务)→TIDYING→TERMINATED");

        System.out.println("Q4: 为什么阿里规约禁止使用 Executors？");
        System.out.println("  → FixedThreadPool/SingleThread: 无界队列可能OOM");
        System.out.println("  → CachedThreadPool: 无限创建线程可能OOM");

        System.out.println("Q5: 如何设置线程池大小？");
        System.out.println("  → CPU密集型: N+1; IO密集型: 2N; 实际需要压测调优");
    }
}
