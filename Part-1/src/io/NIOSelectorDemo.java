package io;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.Iterator;
import java.util.Set;

/**
 * NIO Selector 多路复用示例
 *
 * 面试核心考点：
 * 1. Selector 是什么？多路复用器，一个线程管理多个 Channel
 * 2. SelectionKey 的四种事件：ACCEPT, CONNECT, READ, WRITE
 * 3. select() 方法的阻塞/非阻塞形式
 * 4. 为什么 NIO 比 BIO 更适合高并发？（线程模型）
 *
 * BIO vs NIO 线程模型：
 *
 * BIO:                          NIO:
 * Client1 ──> Thread1           Client1 ─┐
 * Client2 ──> Thread2           Client2 ─┼──> Selector ──> Thread
 * Client3 ──> Thread3           Client3 ─┘
 * (N个连接 = N个线程)           (N个连接 = 1个线程)
 */
public class NIOSelectorDemo {

    public static void main(String[] args) {
        System.out.println("========== NIO Selector 多路复用示例 ==========\n");

        // 1. Selector 基本概念
        printSelectorConcepts();

        // 2. SelectionKey 事件类型
        printSelectionKeyTypes();

        // 3. 演示简单的 NIO 服务器
        System.out.println("--- 3. NIO 服务器示例代码 ---");
        System.out.println("启动服务器...");

        // 在新线程中启动服务器
        Thread serverThread = new Thread(() -> {
            try {
                startNIOServer(8888);
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        // 等待服务器启动
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        // 4. 演示客户端连接
        System.out.println("\n--- 4. NIO 客户端连接测试 ---");
        testNIOClient(8888);

        // 5. 打印面试要点总结
        printInterviewSummary();
    }

    /**
     * 1. Selector 基本概念
     */
    public static void printSelectorConcepts() {
        System.out.println("--- 1. Selector 核心概念 ---");
        System.out.println();
        System.out.println("【什么是 Selector？】");
        System.out.println("Selector 是 NIO 的多路复用器，可以用一个线程管理多个 Channel。");
        System.out.println("底层基于操作系统的 IO 多路复用机制：");
        System.out.println("  - Linux: epoll");
        System.out.println("  - MacOS: kqueue");
        System.out.println("  - Windows: IOCP (但 Java NIO 在 Windows 用 select)");
        System.out.println();
        System.out.println("【核心组件关系】");
        System.out.println("  Channel ──注册──> Selector");
        System.out.println("     │                 │");
        System.out.println("     │            SelectionKey (表示注册关系)");
        System.out.println("     │                 │");
        System.out.println("  Buffer <──读写──> Channel");
        System.out.println();
    }

    /**
     * 2. SelectionKey 事件类型
     */
    public static void printSelectionKeyTypes() {
        System.out.println("--- 2. SelectionKey 四种事件 ---");
        System.out.println();
        System.out.println("┌──────────────────┬────────────────────────────────────────┐");
        System.out.println("│     事件类型      │              说明                       │");
        System.out.println("├──────────────────┼────────────────────────────────────────┤");
        System.out.println("│ OP_ACCEPT (16)   │ 服务端接收到新连接（ServerSocketChannel）│");
        System.out.println("│ OP_CONNECT (8)   │ 客户端连接建立完成（SocketChannel）     │");
        System.out.println("│ OP_READ (1)      │ 通道可读（有数据到达）                  │");
        System.out.println("│ OP_WRITE (4)     │ 通道可写（可以发送数据）                │");
        System.out.println("└──────────────────┴────────────────────────────────────────┘");
        System.out.println();
        System.out.println("注册多个事件：int ops = SelectionKey.OP_READ | SelectionKey.OP_WRITE;");
        System.out.println();
    }

    /**
     * 3. NIO 服务器示例
     */
    public static void startNIOServer(int port) throws IOException {
        // 1. 创建 Selector
        Selector selector = Selector.open();

        // 2. 创建 ServerSocketChannel
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        serverChannel.bind(new InetSocketAddress(port));
        serverChannel.configureBlocking(false);  // 必须设置非阻塞

        // 3. 注册到 Selector，监听 ACCEPT 事件
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);

        System.out.println("NIO Server started on port " + port);

        // 4. 事件循环
        while (true) {
            // select() 阻塞直到有事件发生
            // select(timeout) 阻塞指定时间
            // selectNow() 非阻塞，立即返回
            int readyChannels = selector.select(5000);  // 5秒超时

            if (readyChannels == 0) {
                System.out.println("Server: 等待连接中...(5秒超时)");
                continue;
            }

            // 5. 获取就绪的 SelectionKey
            Set<SelectionKey> selectedKeys = selector.selectedKeys();
            Iterator<SelectionKey> iterator = selectedKeys.iterator();

            while (iterator.hasNext()) {
                SelectionKey key = iterator.next();

                try {
                    // 6. 处理不同事件
                    if (key.isAcceptable()) {
                        handleAccept(key, selector);
                    } else if (key.isReadable()) {
                        handleRead(key);
                    }
                } catch (IOException e) {
                    System.out.println("Server: 客户端断开连接");
                    key.cancel();
                    key.channel().close();
                }

                // 7. 必须手动移除已处理的 key
                iterator.remove();
            }
        }
    }

    /**
     * 处理新连接
     */
    private static void handleAccept(SelectionKey key, Selector selector) throws IOException {
        ServerSocketChannel serverChannel = (ServerSocketChannel) key.channel();
        SocketChannel clientChannel = serverChannel.accept();
        clientChannel.configureBlocking(false);

        // 注册读事件
        clientChannel.register(selector, SelectionKey.OP_READ);

        System.out.println("Server: 新客户端连接 - " + clientChannel.getRemoteAddress());
    }

    /**
     * 处理读事件
     */
    private static void handleRead(SelectionKey key) throws IOException {
        SocketChannel channel = (SocketChannel) key.channel();
        ByteBuffer buffer = ByteBuffer.allocate(1024);

        int bytesRead = channel.read(buffer);
        if (bytesRead == -1) {
            // 客户端关闭连接
            channel.close();
            key.cancel();
            return;
        }

        buffer.flip();
        String message = new String(buffer.array(), 0, buffer.limit());
        System.out.println("Server: 收到消息 - " + message);

        // 回复客户端
        String response = "Server received: " + message;
        channel.write(ByteBuffer.wrap(response.getBytes()));
    }

    /**
     * 4. NIO 客户端测试
     */
    public static void testNIOClient(int port) {
        try (SocketChannel clientChannel = SocketChannel.open()) {
            clientChannel.configureBlocking(false);

            // 非阻塞连接
            clientChannel.connect(new InetSocketAddress("localhost", port));

            // 等待连接完成
            while (!clientChannel.finishConnect()) {
                System.out.println("Client: 连接中...");
            }

            System.out.println("Client: 连接成功");

            // 发送消息
            String message = "Hello from NIO Client!";
            clientChannel.write(ByteBuffer.wrap(message.getBytes()));
            System.out.println("Client: 发送消息 - " + message);

            // 接收响应
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            Thread.sleep(100);  // 等待服务器响应
            int bytesRead = clientChannel.read(buffer);
            if (bytesRead > 0) {
                buffer.flip();
                String response = new String(buffer.array(), 0, buffer.limit());
                System.out.println("Client: 收到响应 - " + response);
            }

        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * 5. 面试要点总结
     */
    public static void printInterviewSummary() {
        System.out.println("\n========== 面试要点总结 ==========");
        System.out.println();
        System.out.println("【BIO vs NIO vs AIO】");
        System.out.println("┌──────┬──────────────┬──────────────┬────────────────┐");
        System.out.println("│      │    BIO       │    NIO       │     AIO        │");
        System.out.println("├──────┼──────────────┼──────────────┼────────────────┤");
        System.out.println("│ 模型 │ 同步阻塞     │ 同步非阻塞   │ 异步非阻塞     │");
        System.out.println("│ 线程 │ 1连接1线程   │ 1线程N连接   │ 系统回调       │");
        System.out.println("│ 复杂 │ 简单         │ 较复杂       │ 最复杂         │");
        System.out.println("│ 吞吐 │ 低           │ 高           │ 高             │");
        System.out.println("│ 场景 │ 连接少、长连接│ 高并发、短连接│ 文件异步操作   │");
        System.out.println("└──────┴──────────────┴──────────────┴────────────────┘");
        System.out.println();
        System.out.println("【Selector 关键方法】");
        System.out.println("- Selector.open(): 创建 Selector");
        System.out.println("- channel.register(selector, ops): 注册 Channel");
        System.out.println("- selector.select(): 阻塞等待事件");
        System.out.println("- selector.selectedKeys(): 获取就绪的 Key");
        System.out.println("- iterator.remove(): 必须手动移除已处理的 Key！");
        System.out.println();
        System.out.println("【为什么 Netty 比原生 NIO 好？】");
        System.out.println("1. 解决了 NIO 的 epoll bug（空轮询导致 CPU 100%）");
        System.out.println("2. API 更简洁，屏蔽了底层复杂性");
        System.out.println("3. 内置了很多协议编解码器");
        System.out.println("4. 更好的内存管理（ByteBuf vs ByteBuffer）");
        System.out.println("5. 更灵活的线程模型");
        System.out.println();
        System.out.println("【select vs poll vs epoll】");
        System.out.println("- select: fd 数量有限制(1024)，每次调用需要拷贝 fd 集合");
        System.out.println("- poll: 无 fd 数量限制，但仍需要遍历所有 fd");
        System.out.println("- epoll: 事件驱动，只返回就绪的 fd，性能最优");
        System.out.println();
    }
}
