package io;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.IntBuffer;

/**
 * NIO Buffer 示例
 *
 * 面试核心考点：
 * 1. Buffer 的四个核心属性：capacity, limit, position, mark
 * 2. flip() 和 clear() 的作用和区别
 * 3. 直接缓冲区和非直接缓冲区的区别
 *
 * Buffer 状态变化示意图：
 *
 * 初始状态（写模式）:
 * [  |  |  |  |  |  |  |  |  |  ]
 *  ^                             ^
 *  position=0                    limit=capacity=10
 *
 * 写入 5 个字节后:
 * [H |e |l |l |o |  |  |  |  |  ]
 *                 ^              ^
 *                 position=5     limit=capacity=10
 *
 * 调用 flip() 后（切换为读模式）:
 * [H |e |l |l |o |  |  |  |  |  ]
 *  ^              ^
 *  position=0     limit=5        capacity=10
 *
 * 读取 3 个字节后:
 * [H |e |l |l |o |  |  |  |  |  ]
 *           ^     ^
 *           position=3  limit=5  capacity=10
 */
public class NIOBufferDemo {

    public static void main(String[] args) {
        System.out.println("========== NIO Buffer 示例 ==========\n");

        // 1. Buffer 基本操作
        testBasicOperations();

        // 2. flip(), clear(), compact() 详解
        testFlipClearCompact();

        // 3. mark() 和 reset()
        testMarkReset();

        // 4. 直接缓冲区 vs 非直接缓冲区
        testDirectBuffer();

        // 5. 不同类型的 Buffer
        testDifferentBufferTypes();

        // 6. Buffer 的只读和切片
        testReadOnlyAndSlice();
    }

    /**
     * 1. Buffer 基本操作
     */
    public static void testBasicOperations() {
        System.out.println("--- 1. Buffer 基本操作 ---");

        // 创建 Buffer（堆内存）
        ByteBuffer buffer = ByteBuffer.allocate(10);
        printBufferState("初始状态", buffer);

        // 写入数据
        buffer.put((byte) 'H');
        buffer.put((byte) 'e');
        buffer.put((byte) 'l');
        buffer.put((byte) 'l');
        buffer.put((byte) 'o');
        printBufferState("写入 'Hello' 后", buffer);

        // 切换为读模式
        buffer.flip();
        printBufferState("flip() 后（读模式）", buffer);

        // 读取数据
        System.out.print("读取内容: ");
        while (buffer.hasRemaining()) {
            System.out.print((char) buffer.get());
        }
        System.out.println();
        printBufferState("读取完成后", buffer);

        // 清空准备下次写入
        buffer.clear();
        printBufferState("clear() 后", buffer);

        System.out.println();
    }

    /**
     * 2. flip(), clear(), compact() 详解
     * 面试高频题！
     */
    public static void testFlipClearCompact() {
        System.out.println("--- 2. flip(), clear(), compact() 详解 ---");

        ByteBuffer buffer = ByteBuffer.allocate(10);

        // 写入数据
        buffer.put("ABCDE".getBytes());
        System.out.println("写入 'ABCDE'");
        printBufferState("写入后", buffer);

        // flip(): 写模式 -> 读模式
        // limit = position, position = 0
        buffer.flip();
        System.out.println("\nflip() 作用: limit=position, position=0");
        printBufferState("flip() 后", buffer);

        // 读取部分数据
        System.out.print("读取 3 个字节: ");
        for (int i = 0; i < 3; i++) {
            System.out.print((char) buffer.get());
        }
        System.out.println();
        printBufferState("读取 3 字节后", buffer);

        // compact(): 保留未读数据，将其移到开头
        // 未读数据 "DE" 移到开头，position 指向未读数据之后
        buffer.compact();
        System.out.println("\ncompact() 作用: 将未读数据移到开头");
        printBufferState("compact() 后", buffer);

        // 可以继续写入
        buffer.put((byte) 'F');
        buffer.put((byte) 'G');
        printBufferState("继续写入 'FG' 后", buffer);

        // clear(): 清空（逻辑上），position=0, limit=capacity
        // 注意：数据还在，只是被"遗忘"了
        buffer.clear();
        System.out.println("\nclear() 作用: position=0, limit=capacity（数据仍在）");
        printBufferState("clear() 后", buffer);

        // 证明数据还在
        System.out.print("clear 后读取（数据仍在）: ");
        for (int i = 0; i < 5; i++) {
            System.out.print((char) buffer.get(i));  // 绝对读取
        }
        System.out.println("\n");
    }

    /**
     * 3. mark() 和 reset()
     */
    public static void testMarkReset() {
        System.out.println("--- 3. mark() 和 reset() ---");

        ByteBuffer buffer = ByteBuffer.allocate(10);
        buffer.put("ABCDEFG".getBytes());
        buffer.flip();

        // 读取 2 个
        System.out.print("读取前 2 个: ");
        System.out.print((char) buffer.get());
        System.out.print((char) buffer.get());
        System.out.println();

        // 标记当前位置
        buffer.mark();
        System.out.println("mark() 标记位置: " + buffer.position());

        // 继续读取
        System.out.print("继续读取 3 个: ");
        System.out.print((char) buffer.get());
        System.out.print((char) buffer.get());
        System.out.print((char) buffer.get());
        System.out.println();
        System.out.println("当前位置: " + buffer.position());

        // 回到标记位置
        buffer.reset();
        System.out.println("reset() 后位置: " + buffer.position());

        // 从标记位置重新读取
        System.out.print("重新读取: ");
        while (buffer.hasRemaining()) {
            System.out.print((char) buffer.get());
        }
        System.out.println("\n");
    }

    /**
     * 4. 直接缓冲区 vs 非直接缓冲区
     * 面试题：什么时候用直接缓冲区？
     */
    public static void testDirectBuffer() {
        System.out.println("--- 4. 直接缓冲区 vs 非直接缓冲区 ---");

        // 非直接缓冲区（堆内存）
        ByteBuffer heapBuffer = ByteBuffer.allocate(1024);
        System.out.println("heapBuffer.isDirect(): " + heapBuffer.isDirect());

        // 直接缓冲区（堆外内存/直接内存）
        ByteBuffer directBuffer = ByteBuffer.allocateDirect(1024);
        System.out.println("directBuffer.isDirect(): " + directBuffer.isDirect());

        System.out.println();
        System.out.println("【对比】");
        System.out.println("┌─────────────┬──────────────────┬──────────────────┐");
        System.out.println("│   特性      │   非直接缓冲区    │   直接缓冲区      │");
        System.out.println("├─────────────┼──────────────────┼──────────────────┤");
        System.out.println("│  内存位置   │   JVM 堆内存      │   操作系统直接内存 │");
        System.out.println("│  分配速度   │   快              │   慢              │");
        System.out.println("│  IO 效率    │   需要复制到内核   │   零拷贝          │");
        System.out.println("│  GC 影响    │   受 GC 管理      │   不受 GC 管理    │");
        System.out.println("│  适用场景   │   小数据频繁操作   │   大文件 IO       │");
        System.out.println("└─────────────┴──────────────────┴──────────────────┘");
        System.out.println();

        System.out.println("最佳实践：");
        System.out.println("- 频繁分配小 buffer：用 allocate()");
        System.out.println("- 长期存在、大量 IO：用 allocateDirect()");
        System.out.println();
    }

    /**
     * 5. 不同类型的 Buffer
     */
    public static void testDifferentBufferTypes() {
        System.out.println("--- 5. 不同类型的 Buffer ---");

        // ByteBuffer
        ByteBuffer byteBuffer = ByteBuffer.allocate(16);
        byteBuffer.putInt(100);       // 占 4 字节
        byteBuffer.putDouble(3.14);   // 占 8 字节
        byteBuffer.flip();
        System.out.println("ByteBuffer: int=" + byteBuffer.getInt() +
                         ", double=" + byteBuffer.getDouble());

        // CharBuffer
        CharBuffer charBuffer = CharBuffer.allocate(10);
        charBuffer.put("Hello");
        charBuffer.flip();
        System.out.println("CharBuffer: " + charBuffer.toString());

        // IntBuffer
        IntBuffer intBuffer = IntBuffer.allocate(5);
        intBuffer.put(1).put(2).put(3);  // 链式调用
        intBuffer.flip();
        System.out.print("IntBuffer: ");
        while (intBuffer.hasRemaining()) {
            System.out.print(intBuffer.get() + " ");
        }
        System.out.println();

        // wrap() 包装现有数组
        byte[] bytes = "Wrap".getBytes();
        ByteBuffer wrappedBuffer = ByteBuffer.wrap(bytes);
        System.out.println("Wrapped Buffer: " + new String(wrappedBuffer.array()));

        System.out.println();
    }

    /**
     * 6. Buffer 的只读和切片
     */
    public static void testReadOnlyAndSlice() {
        System.out.println("--- 6. Buffer 的只读和切片 ---");

        ByteBuffer buffer = ByteBuffer.allocate(10);
        buffer.put("ABCDEFGHIJ".getBytes());
        buffer.flip();

        // 只读缓冲区
        ByteBuffer readOnlyBuffer = buffer.asReadOnlyBuffer();
        System.out.println("readOnlyBuffer.isReadOnly(): " + readOnlyBuffer.isReadOnly());
        // readOnlyBuffer.put((byte) 'X');  // 会抛出 ReadOnlyBufferException

        // 切片：共享数据，独立的 position/limit/mark
        buffer.position(2);
        buffer.limit(6);
        ByteBuffer slicedBuffer = buffer.slice();  // 切片 [2, 6) 即 "CDEF"

        System.out.print("原始 buffer 切片 [2,6): ");
        while (slicedBuffer.hasRemaining()) {
            System.out.print((char) slicedBuffer.get());
        }
        System.out.println();

        // 修改切片会影响原始 buffer（共享数据）
        slicedBuffer.clear();
        slicedBuffer.put((byte) 'X');
        buffer.clear();
        System.out.print("修改切片后原始 buffer: ");
        while (buffer.hasRemaining()) {
            System.out.print((char) buffer.get());
        }
        System.out.println(" (位置 2 变成了 X)");

        System.out.println();
    }

    /**
     * 辅助方法：打印 Buffer 状态
     */
    private static void printBufferState(String msg, Buffer buffer) {
        System.out.printf("%s: position=%d, limit=%d, capacity=%d%n",
                msg, buffer.position(), buffer.limit(), buffer.capacity());
    }
}
