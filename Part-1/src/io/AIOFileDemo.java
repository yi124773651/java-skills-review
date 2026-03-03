package io;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousFileChannel;
import java.nio.channels.CompletionHandler;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

/**
 * AIO 异步文件操作示例
 *
 * 面试核心考点：
 * 1. AIO 是什么？异步非阻塞 IO，JDK 7 引入（NIO.2）
 * 2. AIO 的两种使用方式：Future 和 CompletionHandler
 * 3. AIO vs NIO 的区别：NIO 是同步非阻塞，AIO 是异步非阻塞
 * 4. AIO 的底层实现：Linux 用 epoll 模拟，Windows 用 IOCP
 *
 * 三种 IO 模型对比：
 * ┌─────────┬──────────────┬──────────────────────────────────────────┐
 * │  模型   │    特点       │                工作方式                   │
 * ├─────────┼──────────────┼──────────────────────────────────────────┤
 * │  BIO    │ 同步阻塞     │ 线程发起IO后阻塞，直到数据就绪并拷贝完成   │
 * │  NIO    │ 同步非阻塞   │ 线程轮询检查数据是否就绪，就绪后同步拷贝   │
 * │  AIO    │ 异步非阻塞   │ 线程发起IO后立即返回，系统完成后回调通知   │
 * └─────────┴──────────────┴──────────────────────────────────────────┘
 */
public class AIOFileDemo {

    private static final String BASE_PATH =
            "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";

    public static void main(String[] args) throws Exception {
        new File(BASE_PATH).mkdirs();

        System.out.println("========== AIO 异步文件操作示例 ==========\n");

        // 1. AIO 基本概念
        printAIOConcepts();

        // 2. Future 方式 - 异步写入
        testAsyncWriteWithFuture();

        // 3. Future 方式 - 异步读取
        testAsyncReadWithFuture();

        // 4. CompletionHandler 方式 - 异步写入
        testAsyncWriteWithCallback();

        // 5. CompletionHandler 方式 - 异步读取
        testAsyncReadWithCallback();

        // 6. 面试要点总结
        printInterviewSummary();

        // 等待异步操作完成
        Thread.sleep(2000);
    }

    /**
     * 1. AIO 基本概念
     */
    public static void printAIOConcepts() {
        System.out.println("--- 1. AIO 核心概念 ---");
        System.out.println();
        System.out.println("【什么是 AIO？】");
        System.out.println("AIO (Asynchronous I/O) 是 JDK 7 引入的异步非阻塞 IO。");
        System.out.println("也叫 NIO.2，在 java.nio.channels 包下。");
        System.out.println();
        System.out.println("【AIO 核心类】");
        System.out.println("- AsynchronousFileChannel: 异步文件通道");
        System.out.println("- AsynchronousSocketChannel: 异步 TCP 客户端");
        System.out.println("- AsynchronousServerSocketChannel: 异步 TCP 服务端");
        System.out.println("- AsynchronousChannelGroup: 异步通道组（线程池）");
        System.out.println();
        System.out.println("【两种异步操作方式】");
        System.out.println("1. Future 方式: 调用后返回 Future，通过 get() 阻塞获取结果");
        System.out.println("2. CompletionHandler 方式: 注册回调，操作完成后系统自动调用");
        System.out.println();
    }

    /**
     * 2. Future 方式 - 异步写入
     */
    public static void testAsyncWriteWithFuture() throws IOException, ExecutionException, InterruptedException {
        System.out.println("--- 2. Future 方式 - 异步写入 ---");

        Path path = Paths.get(BASE_PATH + "aio_future_write.txt");

        // 创建异步文件通道
        AsynchronousFileChannel channel = AsynchronousFileChannel.open(
                path,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
        );

        ByteBuffer buffer = ByteBuffer.wrap("Hello AIO with Future!".getBytes());

        // 异步写入，返回 Future
        Future<Integer> future = channel.write(buffer, 0);

        System.out.println("写入操作已发起，主线程可以做其他事...");

        // 这里可以执行其他任务
        doOtherWork();

        // 获取结果（阻塞直到完成）
        Integer bytesWritten = future.get();
        System.out.println("写入完成，字节数: " + bytesWritten);

        channel.close();
        System.out.println();
    }

    /**
     * 3. Future 方式 - 异步读取
     */
    public static void testAsyncReadWithFuture() throws IOException, ExecutionException, InterruptedException {
        System.out.println("--- 3. Future 方式 - 异步读取 ---");

        Path path = Paths.get(BASE_PATH + "aio_future_write.txt");

        AsynchronousFileChannel channel = AsynchronousFileChannel.open(
                path,
                StandardOpenOption.READ
        );

        ByteBuffer buffer = ByteBuffer.allocate(1024);

        // 异步读取
        Future<Integer> future = channel.read(buffer, 0);

        System.out.println("读取操作已发起...");

        // 等待完成
        Integer bytesRead = future.get();
        System.out.println("读取完成，字节数: " + bytesRead);

        buffer.flip();
        String content = new String(buffer.array(), 0, buffer.limit());
        System.out.println("读取内容: " + content);

        channel.close();
        System.out.println();
    }

    /**
     * 4. CompletionHandler 方式 - 异步写入
     * 面试重点：回调方式更符合异步编程范式
     */
    public static void testAsyncWriteWithCallback() throws IOException {
        System.out.println("--- 4. CompletionHandler 方式 - 异步写入 ---");

        Path path = Paths.get(BASE_PATH + "aio_callback_write.txt");

        AsynchronousFileChannel channel = AsynchronousFileChannel.open(
                path,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
        );

        ByteBuffer buffer = ByteBuffer.wrap("Hello AIO with CompletionHandler!".getBytes());

        // 异步写入，使用回调
        channel.write(buffer, 0, "写入操作", new CompletionHandler<Integer, String>() {

            @Override
            public void completed(Integer result, String attachment) {
                // 操作成功完成时回调
                System.out.println("[回调] " + attachment + "成功，字节数: " + result);
                try {
                    channel.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }

            @Override
            public void failed(Throwable exc, String attachment) {
                // 操作失败时回调
                System.out.println("[回调] " + attachment + "失败: " + exc.getMessage());
                try {
                    channel.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        });

        System.out.println("写入操作已发起（回调方式），主线程继续执行...");
        System.out.println();
    }

    /**
     * 5. CompletionHandler 方式 - 异步读取
     */
    public static void testAsyncReadWithCallback() throws IOException, InterruptedException {
        System.out.println("--- 5. CompletionHandler 方式 - 异步读取 ---");

        // 等待上一个写操作完成
        Thread.sleep(500);

        Path path = Paths.get(BASE_PATH + "aio_callback_write.txt");

        AsynchronousFileChannel channel = AsynchronousFileChannel.open(
                path,
                StandardOpenOption.READ
        );

        ByteBuffer buffer = ByteBuffer.allocate(1024);

        // 使用匿名内部类实现回调
        channel.read(buffer, 0, buffer, new CompletionHandler<Integer, ByteBuffer>() {

            @Override
            public void completed(Integer result, ByteBuffer attachment) {
                System.out.println("[回调] 读取成功，字节数: " + result);

                attachment.flip();
                String content = new String(attachment.array(), 0, attachment.limit());
                System.out.println("[回调] 读取内容: " + content);

                try {
                    channel.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }

            @Override
            public void failed(Throwable exc, ByteBuffer attachment) {
                System.out.println("[回调] 读取失败: " + exc.getMessage());
                try {
                    channel.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        });

        System.out.println("读取操作已发起（回调方式），主线程继续执行...");
        System.out.println();
    }

    /**
     * 模拟其他工作
     */
    private static void doOtherWork() {
        System.out.println("主线程正在做其他工作...");
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * 6. 面试要点总结
     */
    public static void printInterviewSummary() {
        System.out.println("========== 面试要点总结 ==========");
        System.out.println();

        System.out.println("【AIO 两种使用方式对比】");
        System.out.println("┌────────────────────┬──────────────────────────────────┐");
        System.out.println("│      方式           │             特点                  │");
        System.out.println("├────────────────────┼──────────────────────────────────┤");
        System.out.println("│ Future             │ 简单直观，但 get() 会阻塞线程    │");
        System.out.println("│ CompletionHandler  │ 真正异步，回调方式，不阻塞线程   │");
        System.out.println("└────────────────────┴──────────────────────────────────┘");
        System.out.println();

        System.out.println("【CompletionHandler 接口】");
        System.out.println("void completed(V result, A attachment)  // 操作成功回调");
        System.out.println("void failed(Throwable exc, A attachment) // 操作失败回调");
        System.out.println("- result: 操作结果（如读写字节数）");
        System.out.println("- attachment: 附件对象，可传递上下文信息");
        System.out.println();

        System.out.println("【AIO 底层实现】");
        System.out.println("- Windows: IOCP (I/O Completion Ports) 真正的异步 IO");
        System.out.println("- Linux: 使用 epoll 模拟异步（不是真正的内核级异步）");
        System.out.println("- 这也是为什么 Netty 在 Linux 上选择 NIO 而非 AIO");
        System.out.println();

        System.out.println("【AIO 的适用场景】");
        System.out.println("- 文件异步操作");
        System.out.println("- Windows 平台的高性能网络应用");
        System.out.println("- 连接数少但每次操作耗时长的场景");
        System.out.println();
    }
}
