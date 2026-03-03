package io;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousChannelGroup;
import java.nio.channels.AsynchronousServerSocketChannel;
import java.nio.channels.AsynchronousSocketChannel;
import java.nio.channels.CompletionHandler;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * AIO 异步网络编程示例
 *
 * 面试核心考点：
 * 1. AsynchronousServerSocketChannel - 异步服务端
 * 2. AsynchronousSocketChannel - 异步客户端
 * 3. AsynchronousChannelGroup - 线程池管理
 * 4. 回调链式处理（accept -> read -> write）
 *
 * AIO 网络模型：
 * ┌─────────────────────────────────────────────────────────────┐
 * │                   AsynchronousChannelGroup                   │
 * │                      (线程池管理)                            │
 * │  ┌─────────────────────────────────────────────────────┐   │
 * │  │        AsynchronousServerSocketChannel              │   │
 * │  │                    │                                │   │
 * │  │            accept (异步)                            │   │
 * │  │                    ▼                                │   │
 * │  │        AsynchronousSocketChannel                    │   │
 * │  │            │              │                         │   │
 * │  │       read (异步)    write (异步)                   │   │
 * │  │            ▼              ▼                         │   │
 * │  │    CompletionHandler 回调处理                       │   │
 * │  └─────────────────────────────────────────────────────┘   │
 * └─────────────────────────────────────────────────────────────┘
 */
public class AIONetworkDemo {

    private static final int PORT = 8889;

    public static void main(String[] args) throws Exception {
        System.out.println("========== AIO 异步网络编程示例 ==========\n");

        // 打印概念说明
        printConcepts();

        // 使用 CountDownLatch 协调服务器和客户端
        CountDownLatch serverStarted = new CountDownLatch(1);
        CountDownLatch testComplete = new CountDownLatch(1);

        // 启动服务器
        Thread serverThread = new Thread(() -> {
            try {
                startAIOServer(serverStarted, testComplete);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        // 等待服务器启动
        serverStarted.await();
        Thread.sleep(500);

        // 启动客户端测试
        System.out.println("\n--- 客户端测试 ---");
        testAIOClient();

        // 等待测试完成
        Thread.sleep(1000);
        testComplete.countDown();

        // 打印 BIO/NIO/AIO 对比
        printComparison();
    }

    /**
     * 概念说明
     */
    public static void printConcepts() {
        System.out.println("--- AIO 网络编程核心类 ---");
        System.out.println();
        System.out.println("【AsynchronousServerSocketChannel】");
        System.out.println("- 异步服务端 Socket");
        System.out.println("- accept() 异步接收连接");
        System.out.println();
        System.out.println("【AsynchronousSocketChannel】");
        System.out.println("- 异步客户端 Socket");
        System.out.println("- connect() 异步建立连接");
        System.out.println("- read()/write() 异步读写");
        System.out.println();
        System.out.println("【AsynchronousChannelGroup】");
        System.out.println("- 管理异步通道的线程池");
        System.out.println("- 多个通道可共享一个 Group");
        System.out.println();
    }

    /**
     * AIO 服务器
     */
    public static void startAIOServer(CountDownLatch serverStarted,
                                      CountDownLatch testComplete) throws Exception {

        // 创建线程池（AsynchronousChannelGroup）
        AsynchronousChannelGroup group = AsynchronousChannelGroup.withFixedThreadPool(
                4, Executors.defaultThreadFactory()
        );

        // 创建异步服务端通道
        AsynchronousServerSocketChannel serverChannel =
                AsynchronousServerSocketChannel.open(group);

        serverChannel.bind(new InetSocketAddress(PORT));
        System.out.println("AIO Server started on port " + PORT);

        // 通知服务器已启动
        serverStarted.countDown();

        // 异步接收连接
        serverChannel.accept(serverChannel, new AcceptHandler());

        // 等待测试完成
        testComplete.await();
        serverChannel.close();
        group.shutdown();
    }

    /**
     * Accept 处理器
     */
    static class AcceptHandler implements CompletionHandler<AsynchronousSocketChannel,
            AsynchronousServerSocketChannel> {

        @Override
        public void completed(AsynchronousSocketChannel clientChannel,
                            AsynchronousServerSocketChannel serverChannel) {

            try {
                System.out.println("[Server] 新连接: " + clientChannel.getRemoteAddress());
            } catch (IOException e) {
                e.printStackTrace();
            }

            // 继续接收下一个连接（重要！否则只能处理一个连接）
            serverChannel.accept(serverChannel, this);

            // 为这个客户端分配 Buffer，开始读取
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            clientChannel.read(buffer, buffer, new ReadHandler(clientChannel));
        }

        @Override
        public void failed(Throwable exc, AsynchronousServerSocketChannel serverChannel) {
            System.out.println("[Server] Accept 失败: " + exc.getMessage());
        }
    }

    /**
     * Read 处理器
     */
    static class ReadHandler implements CompletionHandler<Integer, ByteBuffer> {

        private final AsynchronousSocketChannel clientChannel;

        public ReadHandler(AsynchronousSocketChannel clientChannel) {
            this.clientChannel = clientChannel;
        }

        @Override
        public void completed(Integer bytesRead, ByteBuffer buffer) {
            if (bytesRead == -1) {
                // 客户端关闭
                try {
                    clientChannel.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
                return;
            }

            buffer.flip();
            String message = new String(buffer.array(), 0, buffer.limit());
            System.out.println("[Server] 收到消息: " + message);

            // 回复客户端
            String response = "Server Echo: " + message;
            ByteBuffer responseBuffer = ByteBuffer.wrap(response.getBytes());

            // 异步写入
            clientChannel.write(responseBuffer, responseBuffer, new WriteHandler(clientChannel));
        }

        @Override
        public void failed(Throwable exc, ByteBuffer buffer) {
            System.out.println("[Server] Read 失败: " + exc.getMessage());
            try {
                clientChannel.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Write 处理器
     */
    static class WriteHandler implements CompletionHandler<Integer, ByteBuffer> {

        private final AsynchronousSocketChannel clientChannel;

        public WriteHandler(AsynchronousSocketChannel clientChannel) {
            this.clientChannel = clientChannel;
        }

        @Override
        public void completed(Integer bytesWritten, ByteBuffer buffer) {
            System.out.println("[Server] 响应已发送，字节数: " + bytesWritten);

            // 继续读取下一条消息
            ByteBuffer readBuffer = ByteBuffer.allocate(1024);
            clientChannel.read(readBuffer, readBuffer, new ReadHandler(clientChannel));
        }

        @Override
        public void failed(Throwable exc, ByteBuffer buffer) {
            System.out.println("[Server] Write 失败: " + exc.getMessage());
            try {
                clientChannel.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * AIO 客户端
     */
    public static void testAIOClient() {
        try {
            // 创建异步客户端通道
            AsynchronousSocketChannel clientChannel = AsynchronousSocketChannel.open();

            // 方式1：使用 Future 异步连接
            Future<Void> connectFuture = clientChannel.connect(
                    new InetSocketAddress("localhost", PORT));

            // 等待连接完成
            connectFuture.get();
            System.out.println("[Client] 连接成功");

            // 发送消息
            String message = "Hello from AIO Client!";
            ByteBuffer writeBuffer = ByteBuffer.wrap(message.getBytes());

            Future<Integer> writeFuture = clientChannel.write(writeBuffer);
            writeFuture.get();
            System.out.println("[Client] 发送消息: " + message);

            // 接收响应
            ByteBuffer readBuffer = ByteBuffer.allocate(1024);
            Future<Integer> readFuture = clientChannel.read(readBuffer);

            Integer bytesRead = readFuture.get();
            readBuffer.flip();
            String response = new String(readBuffer.array(), 0, readBuffer.limit());
            System.out.println("[Client] 收到响应: " + response);

            clientChannel.close();

        } catch (IOException | InterruptedException | ExecutionException e) {
            e.printStackTrace();
        }
    }

    /**
     * BIO/NIO/AIO 详细对比
     */
    public static void printComparison() {
        System.out.println("\n========== BIO / NIO / AIO 详细对比 ==========");
        System.out.println();

        System.out.println("【模型对比】");
        System.out.println("┌────────┬────────────┬────────────┬────────────────────────────┐");
        System.out.println("│        │    BIO     │    NIO     │           AIO              │");
        System.out.println("├────────┼────────────┼────────────┼────────────────────────────┤");
        System.out.println("│  类型  │ 同步阻塞   │ 同步非阻塞 │ 异步非阻塞                 │");
        System.out.println("│  API   │ Stream     │ Channel    │ AsynchronousChannel        │");
        System.out.println("│  就绪  │ 阻塞等待   │ Selector轮询│ 系统回调通知               │");
        System.out.println("│  线程  │ 1:1        │ N:1        │ 0:N (系统线程池)           │");
        System.out.println("│  编程  │ 简单       │ 复杂       │ 中等（回调方式）           │");
        System.out.println("└────────┴────────────┴────────────┴────────────────────────────┘");
        System.out.println();

        System.out.println("【线程模型图解】");
        System.out.println();
        System.out.println("BIO (一连接一线程):");
        System.out.println("  Client1 ──────> Thread1 ──> 阻塞等待");
        System.out.println("  Client2 ──────> Thread2 ──> 阻塞等待");
        System.out.println("  Client3 ──────> Thread3 ──> 阻塞等待");
        System.out.println();
        System.out.println("NIO (Reactor 模式):");
        System.out.println("  Client1 ─┐");
        System.out.println("  Client2 ─┼──> Selector ──> Thread (轮询检查就绪)");
        System.out.println("  Client3 ─┘");
        System.out.println();
        System.out.println("AIO (Proactor 模式):");
        System.out.println("  Client1 ─┐");
        System.out.println("  Client2 ─┼──> OS Kernel ──> 完成后回调 Thread Pool");
        System.out.println("  Client3 ─┘");
        System.out.println();

        System.out.println("【适用场景】");
        System.out.println("┌────────────────────┬────────────────────────────────────────┐");
        System.out.println("│       场景          │              推荐                      │");
        System.out.println("├────────────────────┼────────────────────────────────────────┤");
        System.out.println("│ 连接数少，数据量大  │ BIO（简单，如数据库连接）              │");
        System.out.println("│ 高并发，短连接      │ NIO（如 HTTP 服务器）                  │");
        System.out.println("│ 高并发，长连接      │ NIO（如即时通讯）                      │");
        System.out.println("│ 文件异步操作        │ AIO                                    │");
        System.out.println("│ Windows 高性能网络  │ AIO（IOCP 原生支持）                   │");
        System.out.println("└────────────────────┴────────────────────────────────────────┘");
        System.out.println();

        System.out.println("【为什么 Netty 选择 NIO 而非 AIO？】");
        System.out.println("1. Linux 的 AIO 是用 epoll 模拟的，并非真正的内核异步");
        System.out.println("2. Linux 服务器占比远高于 Windows");
        System.out.println("3. Netty 的 NIO 实现已经足够高效");
        System.out.println("4. AIO 的编程模型（回调）增加了复杂性");
        System.out.println("5. AIO 在 Linux 上性能不一定比 epoll 好");
        System.out.println();

        System.out.println("【面试常问】");
        System.out.println("Q: 同步/异步、阻塞/非阻塞的区别？");
        System.out.println("A: ");
        System.out.println("   - 同步/异步: 关注消息通知机制");
        System.out.println("     同步：调用者主动等待结果");
        System.out.println("     异步：被调用者完成后通知调用者（回调）");
        System.out.println();
        System.out.println("   - 阻塞/非阻塞: 关注等待时线程状态");
        System.out.println("     阻塞：线程挂起，不占用 CPU");
        System.out.println("     非阻塞：线程不挂起，可以做其他事");
        System.out.println();
        System.out.println("Q: 什么是 Reactor 和 Proactor 模式？");
        System.out.println("A: ");
        System.out.println("   - Reactor (反应器): NIO 使用");
        System.out.println("     当 IO 事件就绪时通知应用程序处理");
        System.out.println("     应用程序自己完成 IO 操作");
        System.out.println();
        System.out.println("   - Proactor (前摄器): AIO 使用");
        System.out.println("     应用程序发起异步 IO，内核完成 IO");
        System.out.println("     IO 完成后内核通知应用程序处理结果");
        System.out.println();
    }
}
