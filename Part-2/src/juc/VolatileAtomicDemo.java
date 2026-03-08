package juc;

/**
 * volatile 与原子类 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. Java 内存模型（JMM）
 * 2. volatile 的两大特性：可见性、有序性（禁止指令重排）
 * 3. volatile 不保证原子性
 * 4. happens-before 规则
 * 5. CAS（Compare And Swap）原理
 * 6. ABA 问题与解决方案
 * 7. Atomic 原子类家族
 * 8. LongAdder vs AtomicLong 性能对比
 *
 * JMM 内存模型：
 *
 *   线程A            线程B
 *   ┌────────┐      ┌────────┐
 *   │工作内存 │      │工作内存 │
 *   │(副本)  │      │(副本)  │
 *   └───┬────┘      └───┬────┘
 *       │   read/write   │
 *   ════╪════════════════╪════
 *       │   主内存(共享)  │
 *       └───────┬────────┘
 *               │
 *   ┌───────────────────────┐
 *   │      Main Memory      │
 *   └───────────────────────┘
 */

import java.util.concurrent.atomic.*;
import java.util.concurrent.CountDownLatch;

public class VolatileAtomicDemo {

    // volatile 变量
    private static volatile boolean running = true;
    private static volatile int volatileCount = 0;
    private static int normalCount = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("========== volatile 与原子类 ==========\n");

        testVolatileVisibility();
        testVolatileNotAtomic();
        testAtomicInteger();
        testCAS();
        testABAProblem();
        testAtomicReference();
        testLongAdder();
        printSummary();
    }

    // ==================== 1. volatile 可见性 ====================
    public static void testVolatileVisibility() throws InterruptedException {
        System.out.println("--- 1. volatile 可见性演示 ---");

        running = true;
        Thread worker = new Thread(() -> {
            int count = 0;
            while (running) {
                count++;
            }
            System.out.println("  Worker 线程退出, 循环次数: " + count);
        });

        worker.start();
        Thread.sleep(100);
        running = false; // volatile 保证对 worker 线程立即可见
        worker.join(1000);

        System.out.println("  如果不用 volatile，Worker 可能永远看不到 running=false");
        System.out.println("  【原理】volatile 写操作会刷新到主内存，读操作从主内存加载\n");
    }

    // ==================== 2. volatile 不保证原子性 ====================
    public static void testVolatileNotAtomic() throws InterruptedException {
        System.out.println("--- 2. volatile 不保证原子性 ---");

        volatileCount = 0;
        CountDownLatch latch = new CountDownLatch(10);

        for (int i = 0; i < 10; i++) {
            new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    volatileCount++; // 非原子操作：read-modify-write
                }
                latch.countDown();
            }).start();
        }
        latch.await();

        System.out.println("  volatile int 结果: " + volatileCount + " (期望10000, 实际可能小于10000)");
        System.out.println("  【原因】i++ 包含三步: 读取→加1→写回，volatile不能保证这三步的原子性");
        System.out.println("  【解决】使用 AtomicInteger 或 synchronized\n");
    }

    // ==================== 3. AtomicInteger 原子类 ====================
    public static void testAtomicInteger() throws InterruptedException {
        System.out.println("--- 3. AtomicInteger 原子操作 ---");

        AtomicInteger atomicInt = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(10);

        for (int i = 0; i < 10; i++) {
            new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    atomicInt.incrementAndGet(); // CAS 原子操作
                }
                latch.countDown();
            }).start();
        }
        latch.await();

        System.out.println("  AtomicInteger 结果: " + atomicInt.get() + " (期望10000)");

        // 常用 API
        AtomicInteger demo = new AtomicInteger(10);
        System.out.println("  get(): " + demo.get());
        System.out.println("  getAndIncrement(): " + demo.getAndIncrement() + " → " + demo.get());
        System.out.println("  incrementAndGet(): " + demo.incrementAndGet());
        System.out.println("  getAndAdd(5): " + demo.getAndAdd(5) + " → " + demo.get());
        System.out.println("  compareAndSet(17, 100): " + demo.compareAndSet(17, 100) + " → " + demo.get());
        System.out.println("  updateAndGet(x -> x * 2): " + demo.updateAndGet(x -> x * 2));
        System.out.println();
    }

    // ==================== 4. CAS 原理 ====================
    public static void testCAS() {
        System.out.println("--- 4. CAS (Compare And Swap) 原理 ---");

        AtomicInteger value = new AtomicInteger(100);

        // CAS: 期望值=100，新值=200
        boolean success1 = value.compareAndSet(100, 200);
        System.out.println("  CAS(100→200): " + success1 + ", 当前值: " + value.get());

        // CAS: 期望值=100（已是200），失败
        boolean success2 = value.compareAndSet(100, 300);
        System.out.println("  CAS(100→300): " + success2 + ", 当前值: " + value.get());

        System.out.println("  【CAS原理】");
        System.out.println("    1. 读取当前值 V");
        System.out.println("    2. 计算新值 N");
        System.out.println("    3. 比较 V == 期望值 E ? 写入N : 重试(自旋)");
        System.out.println("  【底层】Unsafe.compareAndSwapInt() → CPU cmpxchg 指令");
        System.out.println("  【缺点】1.ABA问题 2.自旋开销 3.只能保证单变量原子性\n");
    }

    // ==================== 5. ABA 问题 ====================
    public static void testABAProblem() throws InterruptedException {
        System.out.println("--- 5. ABA 问题与解决 ---");

        // 问题演示：值从 A→B→A，CAS认为没变过
        AtomicInteger aba = new AtomicInteger(1);

        Thread t1 = new Thread(() -> {
            int a = aba.get(); // 读到 1
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            // 期间 t2 把 1→2→1
            boolean result = aba.compareAndSet(a, 10);
            System.out.println("  [ABA] t1 CAS(1→10): " + result + " (不知道中间被改过)");
        });

        Thread t2 = new Thread(() -> {
            aba.compareAndSet(1, 2); // A→B
            aba.compareAndSet(2, 1); // B→A
            System.out.println("  [ABA] t2 完成 1→2→1 的操作");
        });

        t1.start(); t2.start();
        t1.join(); t2.join();

        // 解决方案：AtomicStampedReference（带版本号）
        System.out.println("\n  --- AtomicStampedReference 解决 ABA ---");
        AtomicStampedReference<Integer> stampedRef = new AtomicStampedReference<>(1, 0);

        Thread t3 = new Thread(() -> {
            int stamp = stampedRef.getStamp(); // 记录版本号
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            boolean result = stampedRef.compareAndSet(1, 10, stamp, stamp + 1);
            System.out.println("  [Stamped] t3 CAS(1→10): " + result + " (版本号不匹配，检测到ABA)");
        });

        Thread t4 = new Thread(() -> {
            int stamp = stampedRef.getStamp();
            stampedRef.compareAndSet(1, 2, stamp, stamp + 1);
            stamp = stampedRef.getStamp();
            stampedRef.compareAndSet(2, 1, stamp, stamp + 1);
            System.out.println("  [Stamped] t4 完成 1→2→1, 版本号: " + stampedRef.getStamp());
        });

        t3.start(); t4.start();
        t3.join(); t4.join();
        System.out.println();
    }

    // ==================== 6. AtomicReference ====================
    public static void testAtomicReference() {
        System.out.println("--- 6. Atomic 家族一览 ---");

        // AtomicReference: 引用类型的原子操作
        AtomicReference<String> ref = new AtomicReference<>("Hello");
        ref.compareAndSet("Hello", "World");
        System.out.println("  AtomicReference: " + ref.get());

        // AtomicIntegerArray: 数组元素原子操作
        AtomicIntegerArray array = new AtomicIntegerArray(5);
        array.set(0, 100);
        array.getAndIncrement(0);
        System.out.println("  AtomicIntegerArray[0]: " + array.get(0));

        // AtomicIntegerFieldUpdater: 字段级别原子更新
        System.out.println("\n  ┌────────────────────────┬──────────────────────────┐");
        System.out.println("  │      Atomic 类         │       说明               │");
        System.out.println("  ├────────────────────────┼──────────────────────────┤");
        System.out.println("  │  AtomicInteger/Long    │  基本整型原子类           │");
        System.out.println("  │  AtomicBoolean         │  布尔原子类              │");
        System.out.println("  │  AtomicReference<V>    │  引用类型原子类           │");
        System.out.println("  │  AtomicIntegerArray    │  整型数组原子类           │");
        System.out.println("  │  AtomicStampedReference│  带版本号的引用(解决ABA)  │");
        System.out.println("  │  AtomicMarkableReference│  带标记的引用            │");
        System.out.println("  │  LongAdder             │  高并发计数器(JDK8)       │");
        System.out.println("  │  LongAccumulator       │  通用累加器(JDK8)         │");
        System.out.println("  └────────────────────────┴──────────────────────────┘\n");
    }

    // ==================== 7. LongAdder vs AtomicLong ====================
    public static void testLongAdder() throws InterruptedException {
        System.out.println("--- 7. LongAdder vs AtomicLong 性能对比 ---");

        int threadCount = 10;
        int loopCount = 1000000;

        // AtomicLong
        AtomicLong atomicLong = new AtomicLong(0);
        CountDownLatch latch1 = new CountDownLatch(threadCount);
        long start1 = System.nanoTime();
        for (int i = 0; i < threadCount; i++) {
            new Thread(() -> {
                for (int j = 0; j < loopCount; j++) atomicLong.incrementAndGet();
                latch1.countDown();
            }).start();
        }
        latch1.await();
        long time1 = System.nanoTime() - start1;

        // LongAdder
        LongAdder longAdder = new LongAdder();
        CountDownLatch latch2 = new CountDownLatch(threadCount);
        long start2 = System.nanoTime();
        for (int i = 0; i < threadCount; i++) {
            new Thread(() -> {
                for (int j = 0; j < loopCount; j++) longAdder.increment();
                latch2.countDown();
            }).start();
        }
        latch2.await();
        long time2 = System.nanoTime() - start2;

        System.out.println("  AtomicLong   结果: " + atomicLong.get() + ", 耗时: " + time1 / 1_000_000 + "ms");
        System.out.println("  LongAdder    结果: " + longAdder.sum() + ", 耗时: " + time2 / 1_000_000 + "ms");
        System.out.println("  【原理】LongAdder 采用分段(Cell数组)思想，减少CAS竞争");
        System.out.println("  【适用】高并发计数场景用 LongAdder，需要精确值用 AtomicLong\n");
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== volatile 与原子类 面试总结 ==========");
        System.out.println("Q1: volatile 的作用和原理？");
        System.out.println("  → 可见性: 写操作刷新主内存，读操作从主内存加载");
        System.out.println("  → 有序性: 内存屏障禁止指令重排(LoadLoad/StoreStore/LoadStore/StoreLoad)");
        System.out.println("  → 不保证原子性: i++等复合操作仍需 Atomic 类或锁");

        System.out.println("Q2: 什么是 JMM（Java内存模型）？");
        System.out.println("  → 定义了线程和主内存之间的抽象关系");
        System.out.println("  → 每个线程有工作内存(CPU缓存)，共享变量存在主内存");
        System.out.println("  → 8种操作: lock/unlock/read/load/use/assign/store/write");

        System.out.println("Q3: happens-before 规则有哪些？");
        System.out.println("  → 程序顺序规则、volatile规则、锁规则、线程start/join规则");
        System.out.println("  → 传递性规则");

        System.out.println("Q4: CAS 的原理和缺点？");
        System.out.println("  → Compare And Swap，CPU级别原子指令(cmpxchg)");
        System.out.println("  → 缺点: ABA问题(用Stamped解决)、自旋开销、单变量限制");

        System.out.println("Q5: LongAdder 为什么比 AtomicLong 快？");
        System.out.println("  → 分段思想：内部维护 Cell[] 数组，不同线程操作不同 Cell");
        System.out.println("  → sum() 时汇总所有 Cell + base 值");
        System.out.println("  → 空间换时间，减少 CAS 竞争");
    }
}
