package io;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

/**
 * 零拷贝（Zero-Copy）示例
 *
 * 面试核心考点：
 * 1. 什么是零拷贝？减少 CPU 拷贝次数的技术
 * 2. 传统 IO 的数据拷贝流程
 * 3. Java 中实现零拷贝的方式：transferTo/transferFrom、mmap
 * 4. 零拷贝的应用场景：Kafka、RocketMQ、Netty
 *
 * 传统 IO 复制流程（4次拷贝 + 4次上下文切换）：
 * ┌─────────┐                    ┌─────────┐
 * │  磁盘   │ ──DMA拷贝──>      │ 内核缓冲 │
 * └─────────┘                    └────┬────┘
 *                                     │ CPU拷贝
 *                                     ▼
 * ┌─────────┐                    ┌─────────┐
 * │  网卡   │ <──DMA拷贝──       │Socket缓冲│
 * └─────────┘                    └────┬────┘
 *                                     │ CPU拷贝
 *                                     ▼
 *                                ┌─────────┐
 *                                │ 用户缓冲 │
 *                                └─────────┘
 *
 * 零拷贝流程（2次拷贝 + 2次上下文切换）：
 * ┌─────────┐                    ┌─────────┐                    ┌─────────┐
 * │  磁盘   │ ──DMA拷贝──>      │ 内核缓冲 │ ──DMA拷贝──>      │  网卡   │
 * └─────────┘                    └─────────┘                    └─────────┘
 *                                     (sendfile 系统调用)
 */
public class ZeroCopyDemo {

    private static final String BASE_PATH =
            "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";

    // 测试文件大小：10MB
    private static final int FILE_SIZE = 10 * 1024 * 1024;

    public static void main(String[] args) throws IOException {
        new File(BASE_PATH).mkdirs();

        System.out.println("========== 零拷贝（Zero-Copy）示例 ==========\n");

        // 0. 创建测试文件
        createTestFile();

        // 1. 传统 IO 方式复制
        testTraditionalCopy();

        // 2. 使用 transferTo 零拷贝
        testTransferTo();

        // 3. 使用 mmap 内存映射
        testMmap();

        // 4. 性能对比总结
        printPerformanceSummary();

        // 5. 面试要点
        printInterviewPoints();
    }

    /**
     * 创建测试文件
     */
    public static void createTestFile() throws IOException {
        String srcFile = BASE_PATH + "zero_copy_src.dat";
        File file = new File(srcFile);

        if (file.exists() && file.length() == FILE_SIZE) {
            System.out.println("测试文件已存在，跳过创建\n");
            return;
        }

        System.out.println("创建 " + (FILE_SIZE / 1024 / 1024) + "MB 测试文件...");
        try (FileOutputStream fos = new FileOutputStream(srcFile)) {
            byte[] buffer = new byte[1024];
            for (int i = 0; i < FILE_SIZE / buffer.length; i++) {
                fos.write(buffer);
            }
        }
        System.out.println("测试文件创建完成\n");
    }

    /**
     * 1. 传统 IO 方式复制（4次拷贝）
     */
    public static void testTraditionalCopy() throws IOException {
        System.out.println("--- 1. 传统 IO 复制（4次拷贝）---");
        String srcFile = BASE_PATH + "zero_copy_src.dat";
        String destFile = BASE_PATH + "traditional_copy.dat";

        long startTime = System.currentTimeMillis();

        try (FileInputStream fis = new FileInputStream(srcFile);
             FileOutputStream fos = new FileOutputStream(destFile)) {

            byte[] buffer = new byte[8192];  // 8KB 缓冲区
            int len;
            while ((len = fis.read(buffer)) != -1) {
                fos.write(buffer, 0, len);
            }
        }

        long endTime = System.currentTimeMillis();
        System.out.println("传统 IO 复制耗时: " + (endTime - startTime) + " ms");
        System.out.println("数据流: 磁盘 -> 内核缓冲 -> 用户缓冲 -> 内核缓冲 -> 磁盘");
        System.out.println();
    }

    /**
     * 2. transferTo 零拷贝（基于 sendfile 系统调用）
     */
    public static void testTransferTo() throws IOException {
        System.out.println("--- 2. transferTo 零拷贝（2次拷贝）---");
        String srcFile = BASE_PATH + "zero_copy_src.dat";
        String destFile = BASE_PATH + "transfer_copy.dat";

        long startTime = System.currentTimeMillis();

        try (FileChannel srcChannel = new FileInputStream(srcFile).getChannel();
             FileChannel destChannel = new FileOutputStream(destFile).getChannel()) {

            long size = srcChannel.size();
            long transferred = 0;

            // transferTo 可能无法一次传输所有数据，需要循环
            while (transferred < size) {
                transferred += srcChannel.transferTo(transferred, size - transferred, destChannel);
            }
        }

        long endTime = System.currentTimeMillis();
        System.out.println("transferTo 复制耗时: " + (endTime - startTime) + " ms");
        System.out.println("数据流: 磁盘 -> 内核缓冲 -> 磁盘（不经过用户空间）");
        System.out.println("底层调用: Linux sendfile(), Windows TransmitFile()");
        System.out.println();
    }

    /**
     * 3. mmap 内存映射复制
     */
    public static void testMmap() throws IOException {
        System.out.println("--- 3. mmap 内存映射复制 ---");
        String srcFile = BASE_PATH + "zero_copy_src.dat";
        String destFile = BASE_PATH + "mmap_copy.dat";

        long startTime = System.currentTimeMillis();

        try (RandomAccessFile srcRaf = new RandomAccessFile(srcFile, "r");
             RandomAccessFile destRaf = new RandomAccessFile(destFile, "rw");
             FileChannel srcChannel = srcRaf.getChannel();
             FileChannel destChannel = destRaf.getChannel()) {

            long size = srcChannel.size();

            // 将源文件映射到内存
            MappedByteBuffer srcBuffer = srcChannel.map(
                    FileChannel.MapMode.READ_ONLY, 0, size);

            // 将目标文件映射到内存
            MappedByteBuffer destBuffer = destChannel.map(
                    FileChannel.MapMode.READ_WRITE, 0, size);

            // 直接在内存中复制
            destBuffer.put(srcBuffer);

            // 强制刷新到磁盘
            destBuffer.force();
        }

        long endTime = System.currentTimeMillis();
        System.out.println("mmap 复制耗时: " + (endTime - startTime) + " ms");
        System.out.println("特点: 文件映射到进程地址空间，操作内存即操作文件");
        System.out.println("适用: 随机访问大文件，频繁读写同一区域");
        System.out.println();
    }

    /**
     * 4. 性能对比
     */
    public static void printPerformanceSummary() {
        System.out.println("--- 4. 性能对比总结 ---");
        System.out.println();
        System.out.println("┌──────────────────┬──────────┬──────────┬──────────────────────┐");
        System.out.println("│      方式        │ CPU拷贝  │ 上下文切换│     适用场景          │");
        System.out.println("├──────────────────┼──────────┼──────────┼──────────────────────┤");
        System.out.println("│ 传统 IO          │   2次    │   4次    │ 小文件、简单场景      │");
        System.out.println("│ mmap             │   1次    │   4次    │ 随机访问、频繁读写    │");
        System.out.println("│ sendfile         │   0次*   │   2次    │ 大文件传输、网络发送  │");
        System.out.println("└──────────────────┴──────────┴──────────┴──────────────────────┘");
        System.out.println("* Linux 2.4+ 配合 DMA gather copy，可实现真正的零 CPU 拷贝");
        System.out.println();
    }

    /**
     * 5. 面试要点
     */
    public static void printInterviewPoints() {
        System.out.println("========== 面试要点 ==========");
        System.out.println();

        System.out.println("【什么是零拷贝？】");
        System.out.println("零拷贝是指在数据传输过程中，减少或避免 CPU 参与数据拷贝的技术。");
        System.out.println("'零'不是指没有拷贝，而是指没有 CPU 参与的拷贝（DMA 拷贝还是有的）。");
        System.out.println();

        System.out.println("【Java 中实现零拷贝的方式】");
        System.out.println("1. FileChannel.transferTo() / transferFrom()");
        System.out.println("   - 底层使用 sendfile 系统调用");
        System.out.println("   - 适合大文件传输到 Socket");
        System.out.println();
        System.out.println("2. MappedByteBuffer (mmap)");
        System.out.println("   - 底层使用 mmap 系统调用");
        System.out.println("   - 将文件映射到进程地址空间");
        System.out.println("   - 适合随机访问大文件");
        System.out.println();

        System.out.println("【零拷贝的实际应用】");
        System.out.println("┌────────────────┬──────────────────────────────────┐");
        System.out.println("│    项目        │            使用方式               │");
        System.out.println("├────────────────┼──────────────────────────────────┤");
        System.out.println("│ Kafka          │ sendfile 发送消息到消费者        │");
        System.out.println("│ RocketMQ       │ mmap 读写 CommitLog              │");
        System.out.println("│ Netty          │ FileRegion 封装 transferTo       │");
        System.out.println("│ Nginx          │ sendfile 指令发送静态文件        │");
        System.out.println("└────────────────┴──────────────────────────────────┘");
        System.out.println();

        System.out.println("【面试常见问题】");
        System.out.println("Q: Kafka 为什么快？");
        System.out.println("A: 1) 顺序写入磁盘");
        System.out.println("   2) Page Cache（操作系统页缓存）");
        System.out.println("   3) 零拷贝（sendfile）发送给消费者");
        System.out.println("   4) 批量发送、压缩");
        System.out.println();

        System.out.println("Q: mmap 和 sendfile 的区别？");
        System.out.println("A: mmap: 将文件映射到用户空间，适合需要修改文件内容的场景");
        System.out.println("   sendfile: 数据不经过用户空间，适合纯粹的数据传输");
        System.out.println();

        System.out.println("Q: 零拷贝有什么限制？");
        System.out.println("A: 1) 数据不能在用户空间处理（如加密、压缩）");
        System.out.println("   2) 需要操作系统支持");
        System.out.println("   3) mmap 占用虚拟地址空间，32位系统有限制");
        System.out.println();
    }
}
