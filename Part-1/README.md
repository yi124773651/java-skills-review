# Java 基础代码手写练习清单

> 面试准备专用 | 在精不在多 | 按优先级排序

---

## ⭐⭐⭐⭐⭐ 必背默写（几乎必考）

### 1. LRU Cache（最近最少使用缓存）
```java
import java.util.LinkedHashMap;
import java.util.Map;

public class LRUCache<K, V> extends LinkedHashMap<K, V> {
    private final int capacity;

    public LRUCache(int capacity) {
        // accessOrder=true 表示按访问顺序排序
        super(capacity, 0.75f, true);
        this.capacity = capacity;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > capacity;
    }
}
```

### 2. 单例模式（双重检查锁 - 最常考版本）
```java
public class Singleton {
    // volatile 防止指令重排序
    private static volatile Singleton instance;

    private Singleton() {}

    public static Singleton getInstance() {
        if (instance == null) {                 // 第一次检查
            synchronized (Singleton.class) {
                if (instance == null) {         // 第二次检查
                    instance = new Singleton();
                }
            }
        }
        return instance;
    }
}
```

### 3. 快速排序
```java
public void quickSort(int[] arr, int left, int right) {
    if (left >= right) return;

    int pivot = arr[left];
    int i = left, j = right;

    while (i < j) {
        while (i < j && arr[j] >= pivot) j--;  // 从右找小于pivot的
        while (i < j && arr[i] <= pivot) i++;  // 从左找大于pivot的
        if (i < j) swap(arr, i, j);
    }

    swap(arr, left, i);  // pivot归位
    quickSort(arr, left, i - 1);
    quickSort(arr, i + 1, right);
}

private void swap(int[] arr, int i, int j) {
    int temp = arr[i];
    arr[i] = arr[j];
    arr[j] = temp;
}
```

---

## ⭐⭐⭐⭐ 高频必练（大厂常考）

### 4. 生产者-消费者模式（wait/notify）
```java
public class ProducerConsumer {
    private final Queue<Integer> queue = new LinkedList<>();
    private final int MAX_SIZE = 10;

    public synchronized void produce(int value) throws InterruptedException {
        while (queue.size() == MAX_SIZE) {
            wait();  // 队列满，等待
        }
        queue.offer(value);
        notifyAll();  // 通知消费者
    }

    public synchronized int consume() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();  // 队列空，等待
        }
        int value = queue.poll();
        notifyAll();  // 通知生产者
        return value;
    }
}
```

### 5. 手写简易线程池核心逻辑
```java
public class SimpleThreadPool {
    private final BlockingQueue<Runnable> taskQueue;
    private final List<Thread> workers;
    private volatile boolean isRunning = true;

    public SimpleThreadPool(int poolSize, int queueSize) {
        taskQueue = new ArrayBlockingQueue<>(queueSize);
        workers = new ArrayList<>(poolSize);

        for (int i = 0; i < poolSize; i++) {
            Thread worker = new Thread(() -> {
                while (isRunning || !taskQueue.isEmpty()) {
                    try {
                        Runnable task = taskQueue.poll(1, TimeUnit.SECONDS);
                        if (task != null) task.run();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            });
            worker.start();
            workers.add(worker);
        }
    }

    public void execute(Runnable task) throws InterruptedException {
        if (isRunning) taskQueue.put(task);
    }

    public void shutdown() {
        isRunning = false;
    }
}
```

### 6. 归并排序
```java
public void mergeSort(int[] arr, int left, int right) {
    if (left >= right) return;

    int mid = left + (right - left) / 2;
    mergeSort(arr, left, mid);
    mergeSort(arr, mid + 1, right);
    merge(arr, left, mid, right);
}

private void merge(int[] arr, int left, int mid, int right) {
    int[] temp = new int[right - left + 1];
    int i = left, j = mid + 1, k = 0;

    while (i <= mid && j <= right) {
        temp[k++] = arr[i] <= arr[j] ? arr[i++] : arr[j++];
    }
    while (i <= mid) temp[k++] = arr[i++];
    while (j <= right) temp[k++] = arr[j++];

    System.arraycopy(temp, 0, arr, left, temp.length);
}
```

---

## ⭐⭐⭐ 重点掌握（中大厂常考）

### 7. 简易阻塞队列
```java
public class SimpleBlockingQueue<T> {
    private final Object[] items;
    private int head, tail, count;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notFull = lock.newCondition();
    private final Condition notEmpty = lock.newCondition();

    public SimpleBlockingQueue(int capacity) {
        items = new Object[capacity];
    }

    public void put(T item) throws InterruptedException {
        lock.lock();
        try {
            while (count == items.length) notFull.await();
            items[tail] = item;
            tail = (tail + 1) % items.length;
            count++;
            notEmpty.signal();
        } finally {
            lock.unlock();
        }
    }

    @SuppressWarnings("unchecked")
    public T take() throws InterruptedException {
        lock.lock();
        try {
            while (count == 0) notEmpty.await();
            T item = (T) items[head];
            head = (head + 1) % items.length;
            count--;
            notFull.signal();
            return item;
        } finally {
            lock.unlock();
        }
    }
}
```

### 8. 深拷贝（序列化方式）
```java
public static <T extends Serializable> T deepCopy(T obj) {
    try {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(bos);
        oos.writeObject(obj);

        ByteArrayInputStream bis = new ByteArrayInputStream(bos.toByteArray());
        ObjectInputStream ois = new ObjectInputStream(bis);
        return (T) ois.readObject();
    } catch (Exception e) {
        throw new RuntimeException("Deep copy failed", e);
    }
}
```

### 9. 堆排序
```java
public void heapSort(int[] arr) {
    int n = arr.length;
    // 建堆：从最后一个非叶子节点开始下沉
    for (int i = n / 2 - 1; i >= 0; i--) {
        heapify(arr, n, i);
    }
    // 排序：依次将堆顶（最大）换到末尾
    for (int i = n - 1; i > 0; i--) {
        swap(arr, 0, i);
        heapify(arr, i, 0);
    }
}

private void heapify(int[] arr, int n, int i) {
    int largest = i;
    int left = 2 * i + 1;
    int right = 2 * i + 2;

    if (left < n && arr[left] > arr[largest]) largest = left;
    if (right < n && arr[right] > arr[largest]) largest = right;

    if (largest != i) {
        swap(arr, i, largest);
        heapify(arr, n, largest);
    }
}
```

---

## ⭐⭐ 进阶选练（中高级岗位）

### 10. 简易Redis分布式锁思想
```java
public class SimpleRedisLock {
    private final StringRedisTemplate redis;
    private final String lockKey;
    private final String lockValue;
    private final long expireTime;

    public boolean tryLock() {
        Boolean success = redis.opsForValue()
            .setIfAbsent(lockKey, lockValue, expireTime, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }

    public void unlock() {
        // Lua脚本保证原子性：只有持有锁的人才能释放
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                        "return redis.call('del', KEYS[1]) else return 0 end";
        redis.execute(new DefaultRedisScript<>(script, Long.class),
                      Collections.singletonList(lockKey), lockValue);
    }
}
```

---

## 练习建议

| 优先级 | 天数 | 练习内容 |
|--------|------|----------|
| ⭐⭐⭐⭐⭐ | Day 1-2 | LRU Cache、单例模式、快排 |
| ⭐⭐⭐⭐ | Day 3-4 | 生产者消费者、线程池、归并排序 |
| ⭐⭐⭐ | Day 5-6 | 阻塞队列、深拷贝、堆排序 |
| ⭐⭐ | Day 7+ | 分布式锁、延迟队列等进阶 |

**核心原则**：每道题至少手写3遍，直到不看答案能默写出来。
