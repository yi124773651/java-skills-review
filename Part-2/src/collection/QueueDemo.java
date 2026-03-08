package collection;

import java.util.*;
import java.util.concurrent.*;

/**
 * Queue 体系知识点演示
 *
 * 面试核心考点：
 * 1. Queue 和 Deque 的区别
 * 2. PriorityQueue 底层实现（小顶堆）
 * 3. ArrayDeque vs LinkedList 作为栈/队列
 * 4. BlockingQueue 的实现和应用（生产者-消费者模式）
 *
 * 继承体系：
 * Collection
 *   └── Queue（先进先出）
 *         ├── PriorityQueue    （优先级队列，小顶堆）
 *         ├── Deque            （双端队列接口）
 *         │     ├── ArrayDeque      （数组实现的双端队列）
 *         │     └── LinkedList      （同时实现 List 和 Deque）
 *         └── BlockingQueue    （阻塞队列接口）
 *               ├── ArrayBlockingQueue   （有界阻塞队列）
 *               ├── LinkedBlockingQueue  （可选有界）
 *               ├── PriorityBlockingQueue（优先级阻塞队列）
 *               ├── SynchronousQueue     （无缓冲的交换队列）
 *               └── DelayQueue           （延迟队列）
 */
public class QueueDemo {

    public static void main(String[] args) throws InterruptedException {
        System.out.println("========== Queue 体系知识点演示 ==========\n");

        // 1. Queue 接口两组方法
        testQueueMethods();

        // 2. PriorityQueue 优先级队列
        testPriorityQueue();

        // 3. ArrayDeque 双端队列
        testArrayDeque();

        // 4. ArrayDeque 作为栈（替代 Stack）
        testArrayDequeAsStack();

        // 5. BlockingQueue 阻塞队列
        testBlockingQueue();

        // 6. 各种 BlockingQueue 对比
        testBlockingQueueTypes();

        // 7. 面试总结
        printSummary();
    }

    /**
     * 1. Queue 接口两组方法
     *
     * 面试题：Queue 的 add/offer、remove/poll、element/peek 区别？
     *
     * | 操作   | 抛异常     | 返回特殊值 |
     * | 插入   | add(e)     | offer(e)   |  → 队列满时的不同行为
     * | 移除   | remove()   | poll()     |  → 队列空时的不同行为
     * | 检查   | element()  | peek()     |  → 队列空时的不同行为
     */
    public static void testQueueMethods() {
        System.out.println("--- 1. Queue 接口两组方法 ---");

        Queue<String> queue = new LinkedList<>();

        // offer 系列（推荐，返回 boolean/null）
        queue.offer("A");
        queue.offer("B");
        queue.offer("C");
        System.out.println("offer 后: " + queue);

        System.out.println("peek (查看队首，不删除): " + queue.peek());
        System.out.println("poll (取出队首，删除): " + queue.poll());
        System.out.println("poll 后: " + queue);

        // 队列为空时
        Queue<String> emptyQueue = new LinkedList<>();
        System.out.println("\n空队列操作:");
        System.out.println("  peek(): " + emptyQueue.peek());   // 返回 null
        System.out.println("  poll(): " + emptyQueue.poll());   // 返回 null
        try {
            emptyQueue.element();  // 抛 NoSuchElementException
        } catch (NoSuchElementException e) {
            System.out.println("  element(): NoSuchElementException");
        }
        try {
            emptyQueue.remove();   // 抛 NoSuchElementException
        } catch (NoSuchElementException e) {
            System.out.println("  remove(): NoSuchElementException");
        }

        System.out.println("\n结论: 优先使用 offer/poll/peek，避免异常");

        System.out.println();
    }

    /**
     * 2. PriorityQueue 优先级队列
     *
     * 面试题：PriorityQueue 的底层实现？
     * 答：
     * - 底层是数组实现的小顶堆（完全二叉树）
     * - 每次 poll() 取出最小元素
     * - 插入和删除时间复杂度 O(log n)
     * - 不是线程安全的
     * - 不允许 null 元素
     */
    public static void testPriorityQueue() {
        System.out.println("--- 2. PriorityQueue 优先级队列 ---");

        // 默认小顶堆（自然排序）
        PriorityQueue<Integer> minHeap = new PriorityQueue<>();
        minHeap.offer(5);
        minHeap.offer(1);
        minHeap.offer(3);
        minHeap.offer(2);
        minHeap.offer(4);

        System.out.println("小顶堆 (默认):");
        System.out.println("  直接打印 (不是排序顺序!): " + minHeap);
        System.out.print("  逐个 poll (排序顺序): ");
        while (!minHeap.isEmpty()) {
            System.out.print(minHeap.poll() + " ");
        }
        System.out.println();

        // 大顶堆（逆序 Comparator）
        PriorityQueue<Integer> maxHeap = new PriorityQueue<>(Comparator.reverseOrder());
        maxHeap.offer(5);
        maxHeap.offer(1);
        maxHeap.offer(3);
        System.out.print("大顶堆: ");
        while (!maxHeap.isEmpty()) {
            System.out.print(maxHeap.poll() + " ");
        }
        System.out.println();

        // 自定义优先级
        PriorityQueue<int[]> taskQueue = new PriorityQueue<>(
                (a, b) -> a[1] - b[1]);  // 按优先级值排序
        taskQueue.offer(new int[]{1, 3});  // 任务1，优先级3
        taskQueue.offer(new int[]{2, 1});  // 任务2，优先级1
        taskQueue.offer(new int[]{3, 2});  // 任务3，优先级2

        System.out.println("\n自定义优先级 (任务调度):");
        while (!taskQueue.isEmpty()) {
            int[] task = taskQueue.poll();
            System.out.println("  处理任务" + task[0] + " (优先级=" + task[1] + ")");
        }

        System.out.println("\n应用场景: TopK问题、任务调度、Dijkstra算法、合并K个有序链表");

        System.out.println();
    }

    /**
     * 3. ArrayDeque 双端队列
     *
     * 面试题：ArrayDeque 和 LinkedList 作为队列哪个好？
     * 答：ArrayDeque 更好。
     * - 数组实现，CPU缓存友好
     * - 没有链表节点的额外内存开销
     * - 不允许 null（LinkedList 允许）
     * - 官方推荐替代 Stack 和 LinkedList 作为队列使用
     */
    public static void testArrayDeque() {
        System.out.println("--- 3. ArrayDeque 双端队列 ---");

        ArrayDeque<String> deque = new ArrayDeque<>();

        // 作为队列使用（FIFO）
        deque.offerLast("A");   // 入队 = 尾部插入
        deque.offerLast("B");
        deque.offerLast("C");
        System.out.println("队列: " + deque);
        System.out.println("出队: " + deque.pollFirst());  // 队首出队
        System.out.println("出队后: " + deque);

        // 双端操作
        deque.offerFirst("X");  // 头部插入
        deque.offerLast("Y");   // 尾部插入
        System.out.println("双端操作后: " + deque);
        System.out.println("peekFirst: " + deque.peekFirst());
        System.out.println("peekLast: " + deque.peekLast());

        // ArrayDeque 底层是循环数组
        System.out.println("\n底层实现: 循环数组（可动态扩容，初始容量16）");
        System.out.println("不允许 null 元素（null 作为特殊返回值使用）");

        System.out.println();
    }

    /**
     * 4. ArrayDeque 作为栈
     *
     * 面试题：为什么不推荐使用 Stack？
     * 答：
     * - Stack 继承 Vector，所有方法 synchronized，性能差
     * - Stack 是类而非接口，设计不灵活
     * - 官方推荐使用 ArrayDeque 替代 Stack
     */
    public static void testArrayDequeAsStack() {
        System.out.println("--- 4. ArrayDeque 作为栈（替代 Stack）---");

        // 使用 Deque 接口，ArrayDeque 实现
        Deque<String> stack = new ArrayDeque<>();
        stack.push("A");  // 入栈（等同于 addFirst）
        stack.push("B");
        stack.push("C");
        System.out.println("栈: " + stack);  // [C, B, A] 栈顶在左

        System.out.println("peek (查看栈顶): " + stack.peek());
        System.out.println("pop (弹出栈顶): " + stack.pop());
        System.out.println("pop 后: " + stack);

        // 不推荐使用 Stack
        System.out.println("\n为什么不用 java.util.Stack？");
        System.out.println("  1. Stack 继承 Vector，synchronized 全部方法");
        System.out.println("  2. Vector 允许随机访问，违反栈的 LIFO 原则");
        System.out.println("  3. ArrayDeque 性能更好，且只暴露栈操作");

        System.out.println();
    }

    /**
     * 5. BlockingQueue 阻塞队列
     *
     * 面试题：BlockingQueue 有哪些阻塞方法？
     *
     * | 操作 | 抛异常  | 返回值    | 阻塞     | 超时               |
     * | 插入 | add(e)  | offer(e)  | put(e)   | offer(e,time,unit) |
     * | 移除 | remove()| poll()    | take()   | poll(time,unit)    |
     * | 检查 | element()| peek()   | -        | -                  |
     */
    public static void testBlockingQueue() throws InterruptedException {
        System.out.println("--- 5. BlockingQueue 阻塞队列 ---");

        // ArrayBlockingQueue: 有界阻塞队列
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(3);

        // 生产者-消费者模式
        System.out.println("【生产者-消费者模式演示】");

        // 生产者线程
        Thread producer = new Thread(() -> {
            String[] items = {"商品A", "商品B", "商品C", "商品D"};
            for (String item : items) {
                try {
                    queue.put(item);  // 队列满时阻塞等待
                    System.out.println("  生产: " + item + " | 队列大小: " + queue.size());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "Producer");

        // 消费者线程
        Thread consumer = new Thread(() -> {
            for (int i = 0; i < 4; i++) {
                try {
                    Thread.sleep(100);  // 模拟消费耗时
                    String item = queue.take();  // 队列空时阻塞等待
                    System.out.println("  消费: " + item + " | 队列大小: " + queue.size());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "Consumer");

        producer.start();
        consumer.start();
        producer.join();
        consumer.join();

        System.out.println();
    }

    /**
     * 6. 各种 BlockingQueue 对比
     */
    public static void testBlockingQueueTypes() {
        System.out.println("--- 6. BlockingQueue 实现类对比 ---");

        System.out.println("┌─────────────────────────┬──────────────────────────────────────┐");
        System.out.println("│   实现类                 │   特点                               │");
        System.out.println("├─────────────────────────┼──────────────────────────────────────┤");
        System.out.println("│  ArrayBlockingQueue     │  有界，数组实现，公平/非公平锁        │");
        System.out.println("│  LinkedBlockingQueue    │  可选有界(默认MAX)，链表实现          │");
        System.out.println("│  PriorityBlockingQueue  │  无界，带优先级                      │");
        System.out.println("│  SynchronousQueue       │  容量为0，直接交换(线程池用)          │");
        System.out.println("│  DelayQueue             │  延迟队列，元素到期才能取出           │");
        System.out.println("│  LinkedTransferQueue    │  transfer()直接传给消费者            │");
        System.out.println("└─────────────────────────┴──────────────────────────────────────┘");

        System.out.println("\n【线程池中的应用】");
        System.out.println("  FixedThreadPool    → LinkedBlockingQueue (无界，可能OOM!)");
        System.out.println("  CachedThreadPool   → SynchronousQueue (无缓冲，来任务就创建线程)");
        System.out.println("  ScheduledThreadPool → DelayedWorkQueue");
        System.out.println("  建议: 自定义线程池时用 ArrayBlockingQueue (有界)");

        System.out.println();
    }

    /**
     * 面试总结
     */
    public static void printSummary() {
        System.out.println("========== Queue 面试总结 ==========");
        System.out.println();
        System.out.println("Q1: PriorityQueue 的底层实现？");
        System.out.println("  → 数组实现的小顶堆(完全二叉树)，offer/poll O(log n)");
        System.out.println();
        System.out.println("Q2: ArrayDeque 和 LinkedList 做队列哪个好？");
        System.out.println("  → ArrayDeque 更好: 数组连续内存、无节点开销、CPU缓存友好");
        System.out.println();
        System.out.println("Q3: BlockingQueue 的阻塞方法？");
        System.out.println("  → put/take 阻塞；offer(timeout)/poll(timeout) 超时");
        System.out.println();
        System.out.println("Q4: 什么场景用 BlockingQueue？");
        System.out.println("  → 生产者-消费者模式、线程池任务队列、消息中间件本地缓冲");
    }
}
