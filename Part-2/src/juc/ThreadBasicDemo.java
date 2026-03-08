package juc;

/**
 * Java 线程基础 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. 线程的创建方式（4种）
 * 2. 线程的生命周期与6种状态
 * 3. start() 与 run() 的区别
 * 4. sleep() 与 wait() 的区别
 * 5. join()、yield()、interrupt() 的作用
 * 6. 守护线程 vs 用户线程
 * 7. 线程优先级
 *
 * 线程状态流转：
 *
 *   NEW ──start()──► RUNNABLE ◄──────────────────────┐
 *                       │                              │
 *                       ├── synchronized 竞争失败 ──► BLOCKED ──获取锁──┘
 *                       │                              │
 *                       ├── wait()/join()/park() ──► WAITING ──notify()/unpark()──┘
 *                       │                              │
 *                       ├── sleep(n)/wait(n) ────► TIMED_WAITING ──超时/通知──┘
 *                       │
 *                       └── run()结束 ──► TERMINATED
 */

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

public class ThreadBasicDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== Java 线程基础 ==========\n");

        testThreadCreation();
        testThreadStates();
        testStartVsRun();
        testSleepVsWait();
        testJoinAndInterrupt();
        testDaemonThread();
        testThreadPriority();
        printSummary();
    }

    // ==================== 1. 线程创建的4种方式 ====================
    public static void testThreadCreation() throws Exception {
        System.out.println("--- 1. 线程创建的4种方式 ---");

        // 方式一：继承 Thread 类
        Thread t1 = new MyThread();
        t1.start();
        t1.join();

        // 方式二：实现 Runnable 接口
        Thread t2 = new Thread(new MyRunnable());
        t2.start();
        t2.join();

        // 方式三：实现 Callable 接口（有返回值）
        FutureTask<String> futureTask = new FutureTask<>(new MyCallable());
        Thread t3 = new Thread(futureTask);
        t3.start();
        String result = futureTask.get(); // 阻塞获取结果
        System.out.println("  Callable 返回值: " + result);

        // 方式四：Lambda 表达式（本质是 Runnable）
        Thread t4 = new Thread(() -> System.out.println("  方式四: Lambda 创建线程"));
        t4.start();
        t4.join();

        System.out.println("  【面试要点】推荐使用 Runnable/Callable，避免单继承限制\n");
    }

    static class MyThread extends Thread {
        @Override
        public void run() {
            System.out.println("  方式一: 继承 Thread 类");
        }
    }

    static class MyRunnable implements Runnable {
        @Override
        public void run() {
            System.out.println("  方式二: 实现 Runnable 接口");
        }
    }

    static class MyCallable implements Callable<String> {
        @Override
        public String call() {
            System.out.println("  方式三: 实现 Callable 接口");
            return "Callable 执行完毕";
        }
    }

    // ==================== 2. 线程的6种状态 ====================
    public static void testThreadStates() throws InterruptedException {
        System.out.println("--- 2. 线程的6种状态（Thread.State） ---");

        // NEW: 创建但未启动
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        System.out.println("  创建后未start: " + t.getState()); // NEW

        // RUNNABLE: 调用start后
        t.start();
        System.out.println("  start()之后: " + t.getState());   // RUNNABLE

        // TIMED_WAITING: sleep中
        Thread.sleep(50);
        System.out.println("  sleep期间: " + t.getState());     // TIMED_WAITING

        t.join();
        System.out.println("  执行完毕后: " + t.getState());    // TERMINATED

        // BLOCKED 状态演示
        Object lock = new Object();
        Thread holder = new Thread(() -> {
            synchronized (lock) {
                try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });
        Thread waiter = new Thread(() -> {
            synchronized (lock) {
                // 等待获取锁
            }
        });
        holder.start();
        Thread.sleep(50);
        waiter.start();
        Thread.sleep(50);
        System.out.println("  等待锁的线程: " + waiter.getState()); // BLOCKED
        holder.join();
        waiter.join();

        // WAITING 状态演示
        Object waitLock = new Object();
        Thread waitThread = new Thread(() -> {
            synchronized (waitLock) {
                try { waitLock.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });
        waitThread.start();
        Thread.sleep(50);
        System.out.println("  wait()中的线程: " + waitThread.getState()); // WAITING
        synchronized (waitLock) { waitLock.notify(); }
        waitThread.join();

        System.out.println("  【面试要点】Java线程6种状态: NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED\n");
    }

    // ==================== 3. start() vs run() ====================
    public static void testStartVsRun() {
        System.out.println("--- 3. start() 与 run() 的区别 ---");

        Thread t = new Thread(() -> {
            System.out.println("  执行线程: " + Thread.currentThread().getName());
        });

        // 直接调用 run() —— 在当前线程执行，不会启动新线程
        System.out.print("  调用 run(): ");
        t.run(); // 输出 main

        // 调用 start() —— 启动新线程执行
        System.out.print("  调用 start(): ");
        t.start();
        try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }

        System.out.println("  【面试要点】start()会创建新线程并调用run()；直接调用run()只是普通方法调用\n");
    }

    // ==================== 4. sleep() vs wait() ====================
    public static void testSleepVsWait() throws InterruptedException {
        System.out.println("--- 4. sleep() 与 wait() 的区别 ---");

        Object lock = new Object();

        // sleep: 不释放锁
        Thread sleepThread = new Thread(() -> {
            synchronized (lock) {
                System.out.println("  sleep线程 获取锁");
                try {
                    Thread.sleep(100); // 不释放锁
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                System.out.println("  sleep线程 释放锁");
            }
        });

        // wait: 释放锁
        Thread waitThread = new Thread(() -> {
            synchronized (lock) {
                System.out.println("  wait线程 获取锁");
                try {
                    lock.wait(100); // 释放锁，等待通知或超时
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                System.out.println("  wait线程 重新获取锁");
            }
        });

        sleepThread.start();
        sleepThread.join();
        waitThread.start();
        waitThread.join();

        System.out.println("  ┌──────────────┬──────────────────┬──────────────────┐");
        System.out.println("  │    对比项     │     sleep()      │     wait()       │");
        System.out.println("  ├──────────────┼──────────────────┼──────────────────┤");
        System.out.println("  │   所属类     │    Thread        │    Object        │");
        System.out.println("  │   释放锁     │    不释放        │    释放          │");
        System.out.println("  │   唤醒方式   │    超时自动      │    notify/超时   │");
        System.out.println("  │   使用条件   │    任意位置      │    synchronized内│");
        System.out.println("  └──────────────┴──────────────────┴──────────────────┘\n");
    }

    // ==================== 5. join() 和 interrupt() ====================
    public static void testJoinAndInterrupt() throws InterruptedException {
        System.out.println("--- 5. join()、yield()、interrupt() ---");

        // join: 等待目标线程执行完毕
        Thread t1 = new Thread(() -> {
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            System.out.println("  t1 执行完毕");
        });
        t1.start();
        t1.join(); // main线程阻塞，等待t1完成
        System.out.println("  join(): main线程在t1之后继续");

        // interrupt: 中断线程（协作式）
        Thread t2 = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                // 工作中...
            }
            System.out.println("  t2 收到中断信号，优雅退出");
        });
        t2.start();
        Thread.sleep(50);
        t2.interrupt(); // 设置中断标志
        t2.join();

        // interrupt 对 sleep/wait 的影响
        Thread t3 = new Thread(() -> {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                System.out.println("  t3 sleep被中断，抛出 InterruptedException");
            }
        });
        t3.start();
        Thread.sleep(50);
        t3.interrupt();
        t3.join();

        System.out.println("  【面试要点】interrupt()是协作式中断，不会强制停止线程\n");
    }

    // ==================== 6. 守护线程 ====================
    public static void testDaemonThread() {
        System.out.println("--- 6. 守护线程 vs 用户线程 ---");

        Thread daemon = new Thread(() -> {
            while (true) {
                try { Thread.sleep(100); } catch (InterruptedException e) { break; }
            }
        });
        daemon.setDaemon(true); // 必须在 start() 之前设置
        daemon.start();

        System.out.println("  daemon.isDaemon(): " + daemon.isDaemon());
        System.out.println("  典型守护线程: GC线程、Finalizer线程");
        System.out.println("  【面试要点】所有用户线程结束时，JVM会退出，守护线程随之终止");
        System.out.println("  【面试要点】setDaemon() 必须在 start() 之前调用\n");
    }

    // ==================== 7. 线程优先级 ====================
    public static void testThreadPriority() {
        System.out.println("--- 7. 线程优先级 ---");

        Thread highPriority = new Thread(() -> {}, "高优先级");
        Thread lowPriority = new Thread(() -> {}, "低优先级");

        highPriority.setPriority(Thread.MAX_PRIORITY);  // 10
        lowPriority.setPriority(Thread.MIN_PRIORITY);    // 1

        System.out.println("  默认优先级: " + Thread.NORM_PRIORITY);    // 5
        System.out.println("  最高优先级: " + Thread.MAX_PRIORITY);     // 10
        System.out.println("  最低优先级: " + Thread.MIN_PRIORITY);     // 1
        System.out.println("  【面试要点】优先级只是建议，不保证执行顺序，依赖OS调度\n");
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== 线程基础 面试总结 ==========");
        System.out.println("Q1: 创建线程有几种方式？");
        System.out.println("  → 4种: 继承Thread、实现Runnable、实现Callable+FutureTask、线程池submit");
        System.out.println("  → 本质上都是实现Runnable接口(Callable通过FutureTask适配)");

        System.out.println("Q2: start() 和 run() 的区别？");
        System.out.println("  → start()创建新线程执行run()；直接调run()只是普通方法调用");
        System.out.println("  → 一个Thread对象只能start()一次，否则抛IllegalThreadStateException");

        System.out.println("Q3: sleep() 和 wait() 的区别？");
        System.out.println("  → sleep是Thread静态方法，不释放锁；wait是Object方法，释放锁");
        System.out.println("  → wait必须在synchronized块内使用，sleep任意位置");

        System.out.println("Q4: 如何优雅地停止线程？");
        System.out.println("  → 使用interrupt()设置中断标志 + isInterrupted()检查");
        System.out.println("  → 使用volatile boolean标志位");
        System.out.println("  → 不推荐使用stop()(已废弃)，会导致数据不一致");

        System.out.println("Q5: 线程有几种状态？如何转换？");
        System.out.println("  → 6种: NEW→RUNNABLE→(BLOCKED/WAITING/TIMED_WAITING)→TERMINATED");
        System.out.println("  → BLOCKED: 等待synchronized锁");
        System.out.println("  → WAITING: wait()/join()/LockSupport.park()");
        System.out.println("  → TIMED_WAITING: sleep(n)/wait(n)/join(n)");
    }
}
