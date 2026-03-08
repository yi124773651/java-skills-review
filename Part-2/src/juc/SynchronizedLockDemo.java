package juc;

/**
 * synchronized 与 Lock 锁机制 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. synchronized 的三种使用方式（实例方法、静态方法、代码块）
 * 2. synchronized 底层原理（Monitor、monitorenter/monitorexit）
 * 3. 锁升级过程：无锁 → 偏向锁 → 轻量级锁 → 重量级锁
 * 4. ReentrantLock 与 synchronized 的区别
 * 5. 公平锁 vs 非公平锁
 * 6. 可重入锁原理
 * 7. ReadWriteLock 读写分离
 * 8. Condition 条件变量（生产者-消费者）
 * 9. 死锁的产生与排查
 *
 * 锁体系：
 *
 *   Lock (接口)
 *    ├── ReentrantLock（可重入互斥锁）
 *    └── ReadWriteLock (接口)
 *         └── ReentrantReadWriteLock
 *              ├── ReadLock（共享锁）
 *              └── WriteLock（排他锁）
 *
 *   synchronized（JVM内置锁，基于Monitor）
 *    ├── 偏向锁（单线程优化）
 *    ├── 轻量级锁（CAS自旋）
 *    └── 重量级锁（OS Mutex）
 */

import java.util.concurrent.locks.*;
import java.util.LinkedList;
import java.util.Queue;

public class SynchronizedLockDemo {

    private static int count = 0;
    private static final Object lock = new Object();

    public static void main(String[] args) throws Exception {
        System.out.println("========== synchronized 与 Lock 锁机制 ==========\n");

        testSynchronizedUsage();
        testReentrant();
        testReentrantLock();
        testFairVsUnfair();
        testReadWriteLock();
        testCondition();
        testDeadLock();
        printSummary();
    }

    // ==================== 1. synchronized 三种使用方式 ====================
    public static void testSynchronizedUsage() throws InterruptedException {
        System.out.println("--- 1. synchronized 三种使用方式 ---");

        SyncExample example = new SyncExample();

        // 方式一：同步实例方法 —— 锁的是 this 对象
        Thread t1 = new Thread(example::syncMethod);

        // 方式二：同步静态方法 —— 锁的是 Class 对象
        Thread t2 = new Thread(SyncExample::syncStaticMethod);

        // 方式三：同步代码块 —— 锁的是指定对象
        Thread t3 = new Thread(() -> {
            synchronized (lock) {
                System.out.println("  方式三: 同步代码块, 锁对象: lock");
            }
        });

        t1.start(); t2.start(); t3.start();
        t1.join(); t2.join(); t3.join();

        System.out.println("  ┌──────────────────┬──────────────────────────┐");
        System.out.println("  │     使用方式     │       锁对象             │");
        System.out.println("  ├──────────────────┼──────────────────────────┤");
        System.out.println("  │  实例方法        │  this（当前实例）         │");
        System.out.println("  │  静态方法        │  Class对象               │");
        System.out.println("  │  代码块          │  括号内指定的对象         │");
        System.out.println("  └──────────────────┴──────────────────────────┘");

        System.out.println("  【底层原理】synchronized 基于 Monitor 机制：");
        System.out.println("    字节码层面: monitorenter(加锁) + monitorexit(解锁)");
        System.out.println("    对象头 Mark Word 存储锁状态信息\n");
    }

    static class SyncExample {
        public synchronized void syncMethod() {
            System.out.println("  方式一: 同步实例方法, 锁对象: this");
        }

        public static synchronized void syncStaticMethod() {
            System.out.println("  方式二: 同步静态方法, 锁对象: SyncExample.class");
        }
    }

    // ==================== 2. 可重入性演示 ====================
    public static void testReentrant() {
        System.out.println("--- 2. 可重入锁（Reentrant）演示 ---");

        // synchronized 天然可重入
        synchronized (lock) {
            System.out.println("  第一层加锁");
            synchronized (lock) {
                System.out.println("  第二层加锁（同一个锁，可重入成功）");
                synchronized (lock) {
                    System.out.println("  第三层加锁（继续可重入）");
                }
            }
        }
        System.out.println("  【面试要点】可重入 = 同一线程可多次获取同一把锁，计数器+1，释放时-1\n");
    }

    // ==================== 3. ReentrantLock 使用 ====================
    public static void testReentrantLock() throws InterruptedException {
        System.out.println("--- 3. ReentrantLock 基本使用 ---");

        ReentrantLock reentrantLock = new ReentrantLock();
        count = 0;

        Runnable task = () -> {
            for (int i = 0; i < 10000; i++) {
                reentrantLock.lock();
                try {
                    count++;
                } finally {
                    reentrantLock.unlock(); // 必须在 finally 中释放
                }
            }
        };

        Thread t1 = new Thread(task);
        Thread t2 = new Thread(task);
        t1.start(); t2.start();
        t1.join(); t2.join();

        System.out.println("  ReentrantLock 保护下的 count = " + count + " (期望20000)");

        // tryLock: 尝试获取锁（非阻塞）
        ReentrantLock tryLockDemo = new ReentrantLock();
        tryLockDemo.lock();
        Thread t3 = new Thread(() -> {
            boolean acquired = tryLockDemo.tryLock();
            System.out.println("  tryLock() 是否获取成功: " + acquired);
        });
        t3.start();
        t3.join();
        tryLockDemo.unlock();

        System.out.println("  ┌─────────────────┬──────────────────┬──────────────────┐");
        System.out.println("  │     对比项       │  synchronized    │  ReentrantLock   │");
        System.out.println("  ├─────────────────┼──────────────────┼──────────────────┤");
        System.out.println("  │  实现方式       │  JVM内置         │  Java API        │");
        System.out.println("  │  锁释放         │  自动释放        │  手动unlock      │");
        System.out.println("  │  可中断         │  不可            │  lockInterruptibly│");
        System.out.println("  │  超时获取       │  不支持          │  tryLock(time)   │");
        System.out.println("  │  公平锁         │  只有非公平      │  可选公平/非公平  │");
        System.out.println("  │  条件变量       │  1个(wait/notify)│  多个Condition   │");
        System.out.println("  │  性能           │  JDK6后优化接近  │  接近            │");
        System.out.println("  └─────────────────┴──────────────────┴──────────────────┘\n");
    }

    // ==================== 4. 公平锁 vs 非公平锁 ====================
    public static void testFairVsUnfair() throws InterruptedException {
        System.out.println("--- 4. 公平锁 vs 非公平锁 ---");

        // 非公平锁（默认）：新来的线程可以插队
        ReentrantLock unfairLock = new ReentrantLock(false);
        // 公平锁：严格按照等待顺序获取
        ReentrantLock fairLock = new ReentrantLock(true);

        System.out.println("  非公平锁 isFair: " + unfairLock.isFair());
        System.out.println("  公平锁   isFair: " + fairLock.isFair());

        System.out.println("  【非公平锁】优点: 吞吐量高（减少线程切换）");
        System.out.println("  【公平锁】  优点: 不会饥饿，但性能略低");
        System.out.println("  【面试要点】synchronized 只有非公平锁；ReentrantLock 默认非公平\n");
    }

    // ==================== 5. ReadWriteLock 读写锁 ====================
    public static void testReadWriteLock() throws InterruptedException {
        System.out.println("--- 5. ReentrantReadWriteLock 读写锁 ---");

        ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock();
        ReentrantReadWriteLock.ReadLock readLock = rwLock.readLock();
        ReentrantReadWriteLock.WriteLock writeLock = rwLock.writeLock();

        // 多个读线程可以同时获取读锁（共享锁）
        Runnable readTask = () -> {
            readLock.lock();
            try {
                System.out.println("  " + Thread.currentThread().getName() + " 获取读锁, 读取数据...");
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                readLock.unlock();
            }
        };

        // 写线程独占写锁（排他锁）
        Runnable writeTask = () -> {
            writeLock.lock();
            try {
                System.out.println("  " + Thread.currentThread().getName() + " 获取写锁, 写入数据...");
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                writeLock.unlock();
            }
        };

        Thread r1 = new Thread(readTask, "读线程1");
        Thread r2 = new Thread(readTask, "读线程2");
        Thread w1 = new Thread(writeTask, "写线程1");

        r1.start(); r2.start();
        Thread.sleep(50);
        w1.start();
        r1.join(); r2.join(); w1.join();

        System.out.println("  ┌───────────┬───────────┬───────────┐");
        System.out.println("  │           │   读锁    │   写锁    │");
        System.out.println("  ├───────────┼───────────┼───────────┤");
        System.out.println("  │   读锁    │   兼容    │   互斥    │");
        System.out.println("  │   写锁    │   互斥    │   互斥    │");
        System.out.println("  └───────────┴───────────┴───────────┘");
        System.out.println("  【适用场景】读多写少，如缓存系统\n");
    }

    // ==================== 6. Condition 条件变量 ====================
    public static void testCondition() throws InterruptedException {
        System.out.println("--- 6. Condition 实现生产者-消费者 ---");

        ReentrantLock condLock = new ReentrantLock();
        Condition notFull = condLock.newCondition();
        Condition notEmpty = condLock.newCondition();
        Queue<Integer> buffer = new LinkedList<>();
        int capacity = 3;

        // 生产者
        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 5; i++) {
                condLock.lock();
                try {
                    while (buffer.size() == capacity) {
                        System.out.println("  [生产者] 缓冲区已满, await...");
                        notFull.await();
                    }
                    buffer.offer(i);
                    System.out.println("  [生产者] 生产: " + i + ", 缓冲区: " + buffer);
                    notEmpty.signal();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    condLock.unlock();
                }
            }
        }, "Producer");

        // 消费者
        Thread consumer = new Thread(() -> {
            for (int i = 1; i <= 5; i++) {
                condLock.lock();
                try {
                    while (buffer.isEmpty()) {
                        System.out.println("  [消费者] 缓冲区为空, await...");
                        notEmpty.await();
                    }
                    int val = buffer.poll();
                    System.out.println("  [消费者] 消费: " + val + ", 缓冲区: " + buffer);
                    notFull.signal();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    condLock.unlock();
                }
            }
        }, "Consumer");

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();

        System.out.println("  【面试要点】Condition 相比 wait/notify 可以精确唤醒指定条件的线程\n");
    }

    // ==================== 7. 死锁演示与排查 ====================
    public static void testDeadLock() throws InterruptedException {
        System.out.println("--- 7. 死锁演示与排查 ---");

        Object lockA = new Object();
        Object lockB = new Object();

        Thread t1 = new Thread(() -> {
            synchronized (lockA) {
                try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                synchronized (lockB) {
                    System.out.println("  t1 获取了 lockA 和 lockB");
                }
            }
        }, "DeadLock-t1");

        Thread t2 = new Thread(() -> {
            synchronized (lockB) {
                try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                synchronized (lockA) {
                    System.out.println("  t2 获取了 lockB 和 lockA");
                }
            }
        }, "DeadLock-t2");

        t1.start();
        t2.start();
        // 等待一段时间后检测死锁（实际中使用 jstack / jconsole）
        Thread.sleep(200);
        System.out.println("  [死锁已发生] t1持有lockA等待lockB, t2持有lockB等待lockA");
        System.out.println("  死锁四个必要条件:");
        System.out.println("    1. 互斥条件");
        System.out.println("    2. 持有并等待");
        System.out.println("    3. 不可剥夺");
        System.out.println("    4. 循环等待");
        System.out.println("  排查工具: jstack <pid>、jconsole、VisualVM");
        System.out.println("  避免方法: 按固定顺序获取锁、tryLock超时、减小锁粒度");

        // 强制中断死锁线程（仅演示用）
        t1.interrupt();
        t2.interrupt();
        t1.join(500);
        t2.join(500);
        System.out.println();
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== 锁机制 面试总结 ==========");
        System.out.println("Q1: synchronized 的底层原理？");
        System.out.println("  → 基于 Monitor 机制，字节码为 monitorenter/monitorexit");
        System.out.println("  → 对象头 Mark Word 存储锁状态");

        System.out.println("Q2: 锁升级过程是什么？");
        System.out.println("  → 无锁 → 偏向锁(单线程) → 轻量级锁(CAS自旋) → 重量级锁(OS Mutex)");
        System.out.println("  → JDK 15 默认关闭偏向锁(-XX:-UseBiasedLocking)");

        System.out.println("Q3: ReentrantLock 相比 synchronized 有什么优势？");
        System.out.println("  → 可中断、可超时、可公平、多条件变量、可尝试获取锁");

        System.out.println("Q4: 什么是死锁？如何排查和避免？");
        System.out.println("  → 四个必要条件：互斥、持有并等待、不可剥夺、循环等待");
        System.out.println("  → 排查: jstack、jconsole；避免: 固定顺序加锁、tryLock");

        System.out.println("Q5: 读写锁的适用场景？");
        System.out.println("  → 读多写少场景（如缓存），读-读不互斥，读-写/写-写互斥");
        System.out.println("  → StampedLock(JDK8) 提供乐观读，性能更好");
    }
}
