package juc;

/**
 * CompletableFuture 异步编程 - 体系知识点演示
 *
 * 面试核心考点：
 * 1. Future 的局限性
 * 2. CompletableFuture 创建方式（supplyAsync / runAsync）
 * 3. 链式调用（thenApply / thenAccept / thenRun）
 * 4. 组合操作（thenCompose / thenCombine）
 * 5. 多任务编排（allOf / anyOf）
 * 6. 异常处理（exceptionally / handle / whenComplete）
 * 7. 自定义线程池
 *
 * CompletableFuture 接口体系：
 *
 *   Future<T>                          CompletionStage<T>
 *      │                                      │
 *      └──────────┬───────────────────────────┘
 *                 │
 *        CompletableFuture<T>
 *          ├── supplyAsync(Supplier)     有返回值
 *          ├── runAsync(Runnable)        无返回值
 *          ├── thenApply(Function)       转换结果
 *          ├── thenAccept(Consumer)      消费结果
 *          ├── thenCompose(Function)     扁平化组合
 *          ├── thenCombine(CF, BiFunction) 合并两个结果
 *          ├── allOf(CF...)              等待全部完成
 *          ├── anyOf(CF...)              任一完成
 *          ├── exceptionally(Function)   异常兜底
 *          └── handle(BiFunction)        处理结果或异常
 */

import java.util.concurrent.*;

public class CompletableFutureDemo {

    public static void main(String[] args) throws Exception {
        System.out.println("========== CompletableFuture 异步编程 ==========\n");

        testFutureLimitation();
        testCreateAsync();
        testChainOperations();
        testCompose();
        testCombine();
        testAllOfAnyOf();
        testExceptionHandling();
        printSummary();
    }

    // ==================== 1. Future 的局限性 ====================
    public static void testFutureLimitation() throws Exception {
        System.out.println("--- 1. Future 的局限性 ---");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<String> future = pool.submit(() -> {
            Thread.sleep(200);
            return "Future 结果";
        });

        // 问题1: get() 是阻塞的
        String result = future.get(); // 阻塞等待
        System.out.println("  Future.get() 阻塞获取: " + result);

        // 问题2: 无法链式处理、无法组合多个Future、无法手动完成
        System.out.println("  Future 的局限:");
        System.out.println("    ✗ get() 阻塞调用线程");
        System.out.println("    ✗ 无法链式操作（需要嵌套回调）");
        System.out.println("    ✗ 无法组合多个 Future");
        System.out.println("    ✗ 无法手动完成/取消");
        System.out.println("    ✗ 没有异常回调机制");

        pool.shutdown();
        System.out.println();
    }

    // ==================== 2. 创建异步任务 ====================
    public static void testCreateAsync() throws Exception {
        System.out.println("--- 2. CompletableFuture 创建方式 ---");

        // supplyAsync: 有返回值（使用 ForkJoinPool.commonPool()）
        CompletableFuture<String> cf1 = CompletableFuture.supplyAsync(() -> {
            System.out.println("  supplyAsync 线程: " + Thread.currentThread().getName());
            return "异步结果";
        });
        System.out.println("  supplyAsync 结果: " + cf1.get());

        // runAsync: 无返回值
        CompletableFuture<Void> cf2 = CompletableFuture.runAsync(() -> {
            System.out.println("  runAsync 线程: " + Thread.currentThread().getName());
        });
        cf2.get();

        // 使用自定义线程池
        ExecutorService customPool = Executors.newFixedThreadPool(2);
        CompletableFuture<String> cf3 = CompletableFuture.supplyAsync(() -> {
            System.out.println("  自定义线程池: " + Thread.currentThread().getName());
            return "自定义池结果";
        }, customPool);
        System.out.println("  自定义线程池结果: " + cf3.get());

        customPool.shutdown();
        System.out.println("  【面试要点】默认使用 ForkJoinPool.commonPool()，生产环境建议自定义线程池\n");
    }

    // ==================== 3. 链式操作 ====================
    public static void testChainOperations() throws Exception {
        System.out.println("--- 3. 链式操作 thenApply / thenAccept / thenRun ---");

        // thenApply: 转换结果 T → U (相当于 map)
        CompletableFuture<Integer> cf1 = CompletableFuture.supplyAsync(() -> "Hello")
                .thenApply(s -> s + " World")
                .thenApply(String::length);
        System.out.println("  thenApply (转换): \"Hello\" → +\" World\" → length = " + cf1.get());

        // thenAccept: 消费结果 T → void
        CompletableFuture.supplyAsync(() -> "消费这个结果")
                .thenAccept(s -> System.out.println("  thenAccept (消费): " + s))
                .get();

        // thenRun: 不关心上一步结果，只做后续操作
        CompletableFuture.supplyAsync(() -> "结果被忽略")
                .thenRun(() -> System.out.println("  thenRun (后续): 不关心上一步结果"))
                .get();

        // Async 变体: thenApplyAsync 使用不同线程执行
        CompletableFuture.supplyAsync(() -> Thread.currentThread().getName())
                .thenApplyAsync(prev -> "上一步线程: " + prev + " → 当前线程: " + Thread.currentThread().getName())
                .thenAccept(s -> System.out.println("  thenApplyAsync: " + s))
                .get();

        System.out.println("  ┌───────────────┬────────────┬──────────────────┐");
        System.out.println("  │   方法         │  有输入?   │  有返回值?       │");
        System.out.println("  ├───────────────┼────────────┼──────────────────┤");
        System.out.println("  │  thenApply    │   是       │   是(Function)   │");
        System.out.println("  │  thenAccept   │   是       │   否(Consumer)   │");
        System.out.println("  │  thenRun      │   否       │   否(Runnable)   │");
        System.out.println("  └───────────────┴────────────┴──────────────────┘\n");
    }

    // ==================== 4. thenCompose（扁平化） ====================
    public static void testCompose() throws Exception {
        System.out.println("--- 4. thenCompose 扁平化组合 ---");

        // thenCompose: 类似 flatMap，避免 CompletableFuture<CompletableFuture<T>>
        CompletableFuture<String> cf = CompletableFuture.supplyAsync(() -> "用户ID:1001")
                .thenCompose(userId -> CompletableFuture.supplyAsync(() -> {
                    // 模拟根据用户ID查询用户信息
                    return "用户信息: {id:" + userId + ", name:张三}";
                }));

        System.out.println("  thenCompose: " + cf.get());
        System.out.println("  【类比】thenApply = map; thenCompose = flatMap\n");
    }

    // ==================== 5. thenCombine（合并两个结果） ====================
    public static void testCombine() throws Exception {
        System.out.println("--- 5. thenCombine 合并两个异步结果 ---");

        // 并行查询价格和折扣，合并计算最终价格
        CompletableFuture<Double> priceFuture = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return 100.0; // 原价
        });

        CompletableFuture<Double> discountFuture = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(150); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return 0.8; // 8折
        });

        CompletableFuture<String> result = priceFuture.thenCombine(discountFuture,
                (price, discount) -> "原价:" + price + " × 折扣:" + discount + " = 最终价:" + (price * discount));

        System.out.println("  thenCombine: " + result.get());
        System.out.println("  【场景】两个独立异步任务的结果合并\n");
    }

    // ==================== 6. allOf / anyOf ====================
    public static void testAllOfAnyOf() throws Exception {
        System.out.println("--- 6. allOf / anyOf 多任务编排 ---");

        // allOf: 等待所有完成
        long start = System.currentTimeMillis();
        CompletableFuture<String> task1 = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "任务1完成";
        });
        CompletableFuture<String> task2 = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "任务2完成";
        });
        CompletableFuture<String> task3 = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "任务3完成";
        });

        CompletableFuture.allOf(task1, task2, task3).join();
        long elapsed = System.currentTimeMillis() - start;
        System.out.println("  allOf 全部完成, 耗时约: " + elapsed + "ms (取决于最慢的任务)");
        System.out.println("    task1: " + task1.get());
        System.out.println("    task2: " + task2.get());
        System.out.println("    task3: " + task3.get());

        // anyOf: 任一完成即返回
        CompletableFuture<String> fast = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "快速任务";
        });
        CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> {
            try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return "慢速任务";
        });

        Object firstResult = CompletableFuture.anyOf(fast, slow).get();
        System.out.println("  anyOf 最先完成: " + firstResult);
        System.out.println("  【场景】allOf: 聚合多个微服务结果; anyOf: 多源查询取最快\n");
    }

    // ==================== 7. 异常处理 ====================
    public static void testExceptionHandling() throws Exception {
        System.out.println("--- 7. 异常处理机制 ---");

        // exceptionally: 异常兜底（类似 try-catch）
        CompletableFuture<String> cf1 = CompletableFuture.supplyAsync(() -> {
            if (true) throw new RuntimeException("模拟异常");
            return "正常结果";
        }).exceptionally(ex -> {
            System.out.println("  exceptionally 捕获: " + ex.getMessage());
            return "兜底结果";
        });
        System.out.println("  exceptionally 最终值: " + cf1.get());

        // handle: 同时处理正常结果和异常（类似 try-catch-finally）
        CompletableFuture<String> cf2 = CompletableFuture.supplyAsync(() -> {
            if (true) throw new RuntimeException("handle异常");
            return "正常";
        }).handle((result, ex) -> {
            if (ex != null) {
                System.out.println("  handle 异常: " + ex.getMessage());
                return "handle兜底";
            }
            return result;
        });
        System.out.println("  handle 最终值: " + cf2.get());

        // whenComplete: 不改变结果，只做回调
        CompletableFuture<String> cf3 = CompletableFuture.supplyAsync(() -> "whenComplete正常结果")
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        System.out.println("  whenComplete 异常: " + ex.getMessage());
                    } else {
                        System.out.println("  whenComplete 回调: " + result);
                    }
                });
        System.out.println("  whenComplete 最终值: " + cf3.get());

        System.out.println("  ┌─────────────────┬───────────┬────────────────────┐");
        System.out.println("  │     方法         │ 改变结果? │      说明          │");
        System.out.println("  ├─────────────────┼───────────┼────────────────────┤");
        System.out.println("  │ exceptionally   │   是      │ 仅处理异常         │");
        System.out.println("  │ handle          │   是      │ 处理结果和异常     │");
        System.out.println("  │ whenComplete    │   否      │ 只做回调，不改变值 │");
        System.out.println("  └─────────────────┴───────────┴────────────────────┘\n");
    }

    // ==================== 面试总结 ====================
    public static void printSummary() {
        System.out.println("========== CompletableFuture 面试总结 ==========");
        System.out.println("Q1: CompletableFuture 相比 Future 有什么优势？");
        System.out.println("  → 支持链式调用、组合操作、异常处理");
        System.out.println("  → 非阻塞回调，不需要手动调用 get()");

        System.out.println("Q2: thenApply 和 thenCompose 的区别？");
        System.out.println("  → thenApply: T→U (map)，可能产生嵌套 CF");
        System.out.println("  → thenCompose: T→CF<U> (flatMap)，扁平化");

        System.out.println("Q3: CompletableFuture 默认使用什么线程池？");
        System.out.println("  → ForkJoinPool.commonPool()");
        System.out.println("  → 生产环境建议自定义线程池，避免阻塞公共池");

        System.out.println("Q4: allOf 和 anyOf 的区别？");
        System.out.println("  → allOf: 等所有完成，返回 CF<Void>");
        System.out.println("  → anyOf: 等任一完成，返回 CF<Object>");

        System.out.println("Q5: Async 后缀方法和非 Async 方法的区别？");
        System.out.println("  → 无Async: 由上一步的线程执行（或调用线程）");
        System.out.println("  → 有Async: 提交到线程池异步执行");
    }
}
