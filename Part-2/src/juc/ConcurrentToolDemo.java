package juc;

/**
 * JUC 并发工具类 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. CountDownLatch（倒计时门闩）
 * 2. CyclicBarrier（循环栅栏）
 * 3. Semaphore（信号量）
 * 4. Exchanger（线程间交换数据）
 * 5. Phaser（阶段器，JDK7）
 * 6. CountDownLatch vs CyclicBarrier 区别
 *
 * 工具类对比：
 *
 *   ┌─────────────────┬───────────────────────────────────┐
 *   │   工具类         │         核心场景                  │
 *   ├─────────────────┼───────────────────────────────────┤
 *   │ CountDownLatch  │ 一个线程等待N个线程完成            │
 *   │ CyclicBarrier   │ N个线程互相等待，到齐后一起执行    │
 *   │ Semaphore       │ 控制同时访问资源的线程数           │
 *   │ Exchanger       │ 两个线程之间交换数据               │
 *   │ Phaser          │ 分阶段任务，动态注册               │
 *   └─────────────────┴───────────────────────────────────┘
 */

import java.util.concurrent.*;

public class ConcurrentToolDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== JUC 并发工具类 ==========\n");

        testCountDownLatch();
        testCyclicBarrier();
        testSemaphore();
        testExchanger();
        testCountDownLatchVsCyclicBarrier();
        printSummary();
    }

    // ==================== 1. CountDownLatch ====================
    public static void testCountDownLatch() throws InterruptedException {
        System.out.println("--- 1. CountDownLatch 倒计时门闩 ---");

        // 场景：主线程等待3个子线程完成初始化
        int workerCount = 3;
        CountDownLatch latch = new CountDownLatch(workerCount);

        System.out.println("  [主线程] 等待 " + workerCount + " 个工作线程初始化...");

        for (int i = 1; i <= workerCount; i++) {
            final int id = i;
            new Thread(() -> {
                try {
                    Thread.sleep(id * 100); // 模拟不同耗时
                    System.out.println("  [Worker-" + id + "] 初始化完毕, countDown");
                    latch.countDown(); // 计数器-1
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        }

        latch.await(); // 阻塞等待计数器归零
        System.out.println("  [主线程] 所有Worker初始化完毕，继续执行!");

        // 带超时的await
        CountDownLatch latch2 = new CountDownLatch(1);
        boolean completed = latch2.await(100, TimeUnit.MILLISECONDS);
        System.out.println("  await超时返回: " + completed + " (false=超时)");

        System.out.println("  【特点】一次性使用，计数器不可重置");
        System.out.println("  【场景】并行任务汇总、服务启动依赖检查\n");
    }

    // ==================== 2. CyclicBarrier ====================
    public static void testCyclicBarrier() throws InterruptedException {
        System.out.println("--- 2. CyclicBarrier 循环栅栏 ---");

        // 场景：3个线程各自完成计算后，汇总结果
        int parties = 3;
        CyclicBarrier barrier = new CyclicBarrier(parties, () -> {
            // 所有线程到达栅栏后执行的回调（由最后到达的线程执行）
            System.out.println("  [栅栏回调] 所有线程到达，开始汇总! 执行者: " + Thread.currentThread().getName());
        });

        for (int i = 1; i <= parties; i++) {
            final int id = i;
            new Thread(() -> {
                try {
                    System.out.println("  [Thread-" + id + "] 第1轮计算完毕, await...");
                    barrier.await(); // 等待其他线程
                    System.out.println("  [Thread-" + id + "] 通过第1轮栅栏");

                    // CyclicBarrier 可复用！
                    System.out.println("  [Thread-" + id + "] 第2轮计算完毕, await...");
                    barrier.await();
                    System.out.println("  [Thread-" + id + "] 通过第2轮栅栏");
                } catch (InterruptedException | BrokenBarrierException e) {
                    Thread.currentThread().interrupt();
                }
            }, "T-" + id).start();
        }

        Thread.sleep(1000);
        System.out.println("  【特点】可循环使用(Cyclic)，可指定栅栏回调动作");
        System.out.println("  【场景】多线程分段计算后汇总、游戏中等待所有玩家就绪\n");
    }

    // ==================== 3. Semaphore ====================
    public static void testSemaphore() throws InterruptedException {
        System.out.println("--- 3. Semaphore 信号量 ---");

        // 场景：停车场只有3个车位，5辆车抢车位
        int permits = 3;
        Semaphore semaphore = new Semaphore(permits); // 公平模式: new Semaphore(3, true)

        System.out.println("  停车场容量: " + permits + " 个车位");

        CountDownLatch done = new CountDownLatch(5);
        for (int i = 1; i <= 5; i++) {
            final int carId = i;
            new Thread(() -> {
                try {
                    System.out.println("  [车辆-" + carId + "] 尝试进入停车场...");
                    semaphore.acquire(); // 获取许可
                    System.out.println("  [车辆-" + carId + "] 停车成功! 剩余车位: " + semaphore.availablePermits());
                    Thread.sleep(200); // 停车时间
                    System.out.println("  [车辆-" + carId + "] 离开停车场");
                    semaphore.release(); // 释放许可
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            }).start();
        }

        done.await();
        System.out.println("  【特点】控制并发访问数量，支持公平/非公平模式");
        System.out.println("  【场景】限流、数据库连接池、接口限流\n");
    }

    // ==================== 4. Exchanger ====================
    public static void testExchanger() throws InterruptedException {
        System.out.println("--- 4. Exchanger 线程间数据交换 ---");

        Exchanger<String> exchanger = new Exchanger<>();

        Thread producer = new Thread(() -> {
            try {
                String data = "生产的数据";
                System.out.println("  [生产者] 准备交换: " + data);
                String received = exchanger.exchange(data); // 阻塞直到对方也调用exchange
                System.out.println("  [生产者] 收到: " + received);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        Thread consumer = new Thread(() -> {
            try {
                String data = "消费确认";
                System.out.println("  [消费者] 准备交换: " + data);
                String received = exchanger.exchange(data);
                System.out.println("  [消费者] 收到: " + received);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();

        System.out.println("  【特点】只能用于两个线程之间的数据交换");
        System.out.println("  【场景】遗传算法配对、管道设计\n");
    }

    // ==================== 5. CountDownLatch vs CyclicBarrier ====================
    public static void testCountDownLatchVsCyclicBarrier() {
        System.out.println("--- 5. CountDownLatch vs CyclicBarrier ---");

        System.out.println("  ┌──────────────────┬────────────────────┬────────────────────┐");
        System.out.println("  │     对比项        │  CountDownLatch    │  CyclicBarrier     │");
        System.out.println("  ├──────────────────┼────────────────────┼────────────────────┤");
        System.out.println("  │  计数器重置      │  不可重置(一次性)   │  可重置(可复用)     │");
        System.out.println("  │  等待方式        │  一个等多个         │  多个互相等待       │");
        System.out.println("  │  回调动作        │  无                │  有barrierAction   │");
        System.out.println("  │  底层实现        │  AQS SharedLock    │  ReentrantLock     │");
        System.out.println("  │  异常处理        │  无                │  BrokenBarrierException│");
        System.out.println("  │  典型场景        │  主线程等子线程     │  多线程分段计算     │");
        System.out.println("  └──────────────────┴────────────────────┴────────────────────┘\n");
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== 并发工具类 面试总结 ==========");
        System.out.println("Q1: CountDownLatch 和 CyclicBarrier 的区别？");
        System.out.println("  → CDL: 一个线程等N个线程，一次性，基于AQS");
        System.out.println("  → CB: N个线程互相等待，可复用，基于ReentrantLock");

        System.out.println("Q2: Semaphore 的使用场景？");
        System.out.println("  → 限流：控制同时访问资源的线程数");
        System.out.println("  → 类似令牌桶，acquire获取，release释放");

        System.out.println("Q3: 这些工具类的底层实现？");
        System.out.println("  → CountDownLatch: AQS 共享模式");
        System.out.println("  → CyclicBarrier: ReentrantLock + Condition");
        System.out.println("  → Semaphore: AQS 共享模式");

        System.out.println("Q4: AQS（AbstractQueuedSynchronizer）是什么？");
        System.out.println("  → JUC 大部分同步器的基础框架");
        System.out.println("  → 核心: volatile int state + CLH FIFO 双向队列");
        System.out.println("  → 两种模式: 独占(Exclusive) 和 共享(Shared)");
        System.out.println("  → ReentrantLock、Semaphore、CountDownLatch 都基于 AQS");
    }
}
