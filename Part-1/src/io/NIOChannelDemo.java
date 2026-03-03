package io;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;

/**
 * NIO Channel 示例
 *
 * 面试核心考点：
 * 1. Channel 是双向的，Stream 是单向的
 * 2. Channel 必须配合 Buffer 使用
 * 3. FileChannel 不能设置为非阻塞模式
 * 4. 重要方法：read(), write(), transferTo(), transferFrom()
 *
 * 常用 Channel：
 * - FileChannel：文件读写
 * - SocketChannel：TCP 客户端
 * - ServerSocketChannel：TCP 服务端
 * - DatagramChannel：UDP
 */
public class NIOChannelDemo {

    private static final String BASE_PATH =
            "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";

    public static void main(String[] args) {
        new File(BASE_PATH).mkdirs();

        System.out.println("========== NIO Channel 示例 ==========\n");

        // 1. FileChannel 基本读写
        testFileChannelBasic();

        // 2. FileChannel 的多种获取方式
        testGetFileChannel();

        // 3. 分散读取和聚集写入
        testScatterGather();

        // 4. Channel 间传输（零拷贝）
        testTransfer();

        // 5. 内存映射文件
        testMappedByteBuffer();

        // 6. 文件锁
        testFileLock();
    }

    /**
     * 1. FileChannel 基本读写
     */
    public static void testFileChannelBasic() {
        System.out.println("--- 1. FileChannel 基本读写 ---");
        String filePath = BASE_PATH + "channel_basic.txt";

        // 写入
        try (FileOutputStream fos = new FileOutputStream(filePath);
             FileChannel channel = fos.getChannel()) {

            String content = "Hello NIO Channel!";
            ByteBuffer buffer = ByteBuffer.wrap(content.getBytes());

            // channel.write() 从 buffer 读取数据写入文件
            int bytesWritten = channel.write(buffer);
            System.out.println("写入字节数: " + bytesWritten);

        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取
        try (FileInputStream fis = new FileInputStream(filePath);
             FileChannel channel = fis.getChannel()) {

            ByteBuffer buffer = ByteBuffer.allocate(1024);

            // channel.read() 从文件读取数据写入 buffer
            int bytesRead = channel.read(buffer);
            System.out.println("读取字节数: " + bytesRead);

            buffer.flip();  // 切换为读模式
            String content = new String(buffer.array(), 0, buffer.limit());
            System.out.println("读取内容: " + content);

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 2. 获取 FileChannel 的多种方式
     */
    public static void testGetFileChannel() {
        System.out.println("--- 2. 获取 FileChannel 的方式 ---");
        String filePath = BASE_PATH + "channel_ways.txt";

        System.out.println("方式1: FileInputStream/FileOutputStream.getChannel()");
        System.out.println("       - FileInputStream 只读");
        System.out.println("       - FileOutputStream 只写");

        System.out.println("\n方式2: RandomAccessFile.getChannel()");
        System.out.println("       - 支持读写，取决于打开模式(\"r\", \"rw\")");

        System.out.println("\n方式3: FileChannel.open() (推荐，Java 7+)");

        // 使用 RandomAccessFile
        try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw");
             FileChannel channel = raf.getChannel()) {

            // 写入
            ByteBuffer writeBuffer = ByteBuffer.wrap("RandomAccessFile Channel".getBytes());
            channel.write(writeBuffer);

            // 重置位置到开头
            channel.position(0);

            // 读取
            ByteBuffer readBuffer = ByteBuffer.allocate(1024);
            channel.read(readBuffer);
            readBuffer.flip();

            System.out.println("\n使用 RandomAccessFile 读写: " +
                    new String(readBuffer.array(), 0, readBuffer.limit()));

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 3. 分散读取(Scatter) 和 聚集写入(Gather)
     * 面试题：什么是 Scatter/Gather？
     * 答：将一个 Channel 的数据分散到多个 Buffer，或将多个 Buffer 聚集写入一个 Channel
     */
    public static void testScatterGather() {
        System.out.println("--- 3. 分散读取(Scatter) / 聚集写入(Gather) ---");
        String filePath = BASE_PATH + "scatter_gather.txt";

        // 聚集写入：多个 Buffer -> 一个 Channel
        try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw");
             FileChannel channel = raf.getChannel()) {

            ByteBuffer header = ByteBuffer.wrap("HEADER|".getBytes());
            ByteBuffer body = ByteBuffer.wrap("This is body|".getBytes());
            ByteBuffer footer = ByteBuffer.wrap("FOOTER".getBytes());

            ByteBuffer[] buffers = {header, body, footer};

            // 聚集写入
            channel.write(buffers);
            System.out.println("聚集写入完成");

        } catch (IOException e) {
            e.printStackTrace();
        }

        // 分散读取：一个 Channel -> 多个 Buffer
        try (RandomAccessFile raf = new RandomAccessFile(filePath, "r");
             FileChannel channel = raf.getChannel()) {

            ByteBuffer headerBuf = ByteBuffer.allocate(7);   // "HEADER|"
            ByteBuffer bodyBuf = ByteBuffer.allocate(13);    // "This is body|"
            ByteBuffer footerBuf = ByteBuffer.allocate(6);   // "FOOTER"

            ByteBuffer[] buffers = {headerBuf, bodyBuf, footerBuf};

            // 分散读取（按顺序填满每个 buffer）
            channel.read(buffers);

            headerBuf.flip();
            bodyBuf.flip();
            footerBuf.flip();

            System.out.println("分散读取结果:");
            System.out.println("  Header: " + new String(headerBuf.array(), 0, headerBuf.limit()));
            System.out.println("  Body:   " + new String(bodyBuf.array(), 0, bodyBuf.limit()));
            System.out.println("  Footer: " + new String(footerBuf.array(), 0, footerBuf.limit()));

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 4. Channel 间数据传输（零拷贝实现）
     * 面试重点：transferTo / transferFrom 实现零拷贝
     */
    public static void testTransfer() {
        System.out.println("--- 4. Channel 间传输（零拷贝）---");
        String srcPath = BASE_PATH + "transfer_src.txt";
        String destPath = BASE_PATH + "transfer_dest.txt";

        // 创建源文件
        try (FileOutputStream fos = new FileOutputStream(srcPath)) {
            fos.write("This is source file for transfer test.".getBytes());
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 使用 transferTo 复制文件
        try (FileChannel srcChannel = new FileInputStream(srcPath).getChannel();
             FileChannel destChannel = new FileOutputStream(destPath).getChannel()) {

            long size = srcChannel.size();

            // transferTo: 从源 Channel 传输到目标 Channel
            // 底层使用 sendfile 系统调用，实现零拷贝
            long transferred = srcChannel.transferTo(0, size, destChannel);

            System.out.println("transferTo 传输字节数: " + transferred);

        } catch (IOException e) {
            e.printStackTrace();
        }

        // 验证
        try (FileChannel channel = new FileInputStream(destPath).getChannel()) {
            ByteBuffer buffer = ByteBuffer.allocate(1024);
            channel.read(buffer);
            buffer.flip();
            System.out.println("目标文件内容: " + new String(buffer.array(), 0, buffer.limit()));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
        System.out.println("【零拷贝原理】");
        System.out.println("传统复制: 磁盘 -> 内核缓冲 -> 用户缓冲 -> Socket缓冲 -> 网卡 (4次拷贝)");
        System.out.println("零拷贝:   磁盘 -> 内核缓冲 ---------> 网卡 (2次拷贝，通过DMA)");
        System.out.println();
    }

    /**
     * 5. 内存映射文件 MappedByteBuffer
     * 面试题：MappedByteBuffer 的优势？
     * 答：直接将文件映射到内存，读写时不需要系统调用，适合大文件处理
     */
    public static void testMappedByteBuffer() {
        System.out.println("--- 5. 内存映射文件 MappedByteBuffer ---");
        String filePath = BASE_PATH + "mapped_file.txt";

        try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw");
             FileChannel channel = raf.getChannel()) {

            // 将文件映射到内存
            // MapMode.READ_WRITE: 可读可写，修改会同步到文件
            // MapMode.READ_ONLY: 只读
            // MapMode.PRIVATE: 写时复制，修改不会同步到文件
            MappedByteBuffer mappedBuffer = channel.map(
                    FileChannel.MapMode.READ_WRITE, 0, 1024);

            // 直接在内存中写入
            mappedBuffer.put("Hello, MappedByteBuffer!".getBytes(StandardCharsets.UTF_8));

            // 读取
            mappedBuffer.flip();
            byte[] bytes = new byte[mappedBuffer.limit()];
            mappedBuffer.get(bytes);
            System.out.println("MappedByteBuffer 内容: " + new String(bytes).trim());

            // 强制刷新到磁盘
            mappedBuffer.force();

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
        System.out.println("【MappedByteBuffer 特点】");
        System.out.println("- 直接操作内存，无需系统调用");
        System.out.println("- 适合随机访问大文件");
        System.out.println("- 修改自动同步到文件（READ_WRITE 模式）");
        System.out.println("- 注意：资源释放依赖 GC，无法主动关闭");
        System.out.println();
    }

    /**
     * 6. 文件锁 FileLock
     */
    public static void testFileLock() {
        System.out.println("--- 6. 文件锁 FileLock ---");
        String filePath = BASE_PATH + "lock_test.txt";

        try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw");
             FileChannel channel = raf.getChannel()) {

            // 获取独占锁（写锁）
            // lock(): 阻塞等待获取锁
            // tryLock(): 非阻塞，获取不到返回 null
            var lock = channel.tryLock();  // 独占锁

            if (lock != null) {
                System.out.println("获取到文件锁");
                System.out.println("是否共享锁: " + lock.isShared());
                System.out.println("锁定范围: position=" + lock.position() + ", size=" + lock.size());

                // 在锁保护下写入
                channel.write(ByteBuffer.wrap("Locked content".getBytes()));

                // 释放锁
                lock.release();
                System.out.println("释放文件锁");
            }

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
        System.out.println("【文件锁类型】");
        System.out.println("- lock() / tryLock(): 独占锁（写锁）");
        System.out.println("- lock(pos, size, true): 共享锁（读锁）");
        System.out.println("- 注意：Java 文件锁是进程级别的，同一 JVM 内多个线程无法用文件锁互斥");
        System.out.println();
    }
}
