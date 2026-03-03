package io;

import java.io.*;

/**
 * 装饰器模式在 Java IO 中的应用
 *
 * 面试考点：
 * 1. 什么是装饰器模式？动态地给对象添加额外职责
 * 2. 为什么 IO 使用装饰器模式？灵活组合、避免类爆炸、符合开闭原则
 * 3. FilterInputStream 是所有装饰器流的基类
 *
 * 装饰器模式结构：
 * Component（抽象组件）        -> InputStream
 * ConcreteComponent（具体组件）-> FileInputStream
 * Decorator（装饰器基类）      -> FilterInputStream
 * ConcreteDecorator（具体装饰）-> BufferedInputStream, DataInputStream...
 */
public class DecoratorPatternDemo {

    public static void main(String[] args) {
        System.out.println("========== 装饰器模式在 IO 中的应用 ==========\n");

        // 1. 演示装饰器链
        demonstrateDecoratorChain();

        // 2. 自定义装饰器实现
        demonstrateCustomDecorator();

        // 3. 常见装饰器组合
        demonstrateCommonCombinations();
    }

    /**
     * 1. 装饰器链演示
     * 体现装饰器模式的灵活组合能力
     */
    public static void demonstrateDecoratorChain() {
        System.out.println("--- 1. 装饰器链演示 ---");
        System.out.println("装饰器模式允许灵活组合功能，像套娃一样层层包装\n");

        String basePath = "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";
        new File(basePath).mkdirs();
        String filePath = basePath + "decorator_test.dat";

        // 写入：多层装饰
        // FileOutputStream -> BufferedOutputStream -> DataOutputStream
        System.out.println("写入装饰链: FileOutputStream -> BufferedOutputStream -> DataOutputStream");
        try (DataOutputStream dos = new DataOutputStream(      // 装饰器3：添加基本类型写入能力
                new BufferedOutputStream(                       // 装饰器2：添加缓冲能力
                        new FileOutputStream(filePath)))) {    // 被装饰者：基础文件输出
            dos.writeInt(100);
            dos.writeUTF("装饰器模式");
            dos.writeDouble(3.14);
            System.out.println("写入成功: int=100, string='装饰器模式', double=3.14");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取：对应的装饰链
        System.out.println("\n读取装饰链: FileInputStream -> BufferedInputStream -> DataInputStream");
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(
                        new FileInputStream(filePath)))) {
            int intVal = dis.readInt();
            String strVal = dis.readUTF();
            double doubleVal = dis.readDouble();
            System.out.println("读取成功: int=" + intVal + ", string='" + strVal + "', double=" + doubleVal);
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 2. 自定义装饰器实现
     * 面试可能会问：如何自己实现一个装饰器？
     */
    public static void demonstrateCustomDecorator() {
        System.out.println("--- 2. 自定义装饰器实现 ---");

        String content = "Hello, Custom Decorator!";
        ByteArrayInputStream bais = new ByteArrayInputStream(content.getBytes());

        // 使用自定义装饰器：统计读取字节数
        try (CountingInputStream cis = new CountingInputStream(bais)) {
            byte[] buffer = new byte[1024];
            int len = cis.read(buffer);

            System.out.println("读取内容: " + new String(buffer, 0, len));
            System.out.println("统计读取字节数: " + cis.getCount());
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 使用自定义装饰器：大写转换
        ByteArrayInputStream bais2 = new ByteArrayInputStream("hello world".getBytes());
        try (UpperCaseInputStream ucis = new UpperCaseInputStream(bais2)) {
            byte[] buffer = new byte[1024];
            int len = ucis.read(buffer);
            System.out.println("大写转换: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 3. 常见装饰器组合
     */
    public static void demonstrateCommonCombinations() {
        System.out.println("--- 3. 常见装饰器组合（面试参考）---");
        System.out.println();

        System.out.println("【最佳实践组合】");
        System.out.println();

        System.out.println("1. 高效读取文本文件：");
        System.out.println("   BufferedReader br = new BufferedReader(");
        System.out.println("       new InputStreamReader(");
        System.out.println("           new FileInputStream(path), StandardCharsets.UTF_8));");
        System.out.println();

        System.out.println("2. 高效写入文本文件：");
        System.out.println("   BufferedWriter bw = new BufferedWriter(");
        System.out.println("       new OutputStreamWriter(");
        System.out.println("           new FileOutputStream(path), StandardCharsets.UTF_8));");
        System.out.println();

        System.out.println("3. 对象序列化：");
        System.out.println("   ObjectOutputStream oos = new ObjectOutputStream(");
        System.out.println("       new BufferedOutputStream(");
        System.out.println("           new FileOutputStream(path)));");
        System.out.println();

        System.out.println("4. 读取压缩文件（GZip）：");
        System.out.println("   BufferedReader br = new BufferedReader(");
        System.out.println("       new InputStreamReader(");
        System.out.println("           new GZIPInputStream(");
        System.out.println("               new FileInputStream(path))));");
        System.out.println();

        System.out.println("【为什么用装饰器模式而不用继承？】");
        System.out.println("如果用继承实现所有组合，需要创建：");
        System.out.println("  - FileBufferedInputStream");
        System.out.println("  - FileDataInputStream");
        System.out.println("  - FileBufferedDataInputStream");
        System.out.println("  - FileGZipInputStream");
        System.out.println("  - FileBufferedGZipInputStream");
        System.out.println("  - ... 组合爆炸！");
        System.out.println();
        System.out.println("使用装饰器：只需要基础类 + 装饰器类，自由组合");
        System.out.println();
    }
}

/**
 * 自定义装饰器1：统计读取字节数
 * 继承 FilterInputStream（装饰器基类）
 */
class CountingInputStream extends FilterInputStream {
    private int count = 0;

    protected CountingInputStream(InputStream in) {
        super(in);  // 调用父类，传入被装饰的流
    }

    @Override
    public int read() throws IOException {
        int result = super.read();
        if (result != -1) {
            count++;
        }
        return result;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        int result = super.read(b, off, len);
        if (result != -1) {
            count += result;
        }
        return result;
    }

    public int getCount() {
        return count;
    }
}

/**
 * 自定义装饰器2：将读取的字节转为大写
 */
class UpperCaseInputStream extends FilterInputStream {

    protected UpperCaseInputStream(InputStream in) {
        super(in);
    }

    @Override
    public int read() throws IOException {
        int c = super.read();
        return (c == -1) ? c : Character.toUpperCase(c);
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        int result = super.read(b, off, len);
        for (int i = off; i < off + result; i++) {
            b[i] = (byte) Character.toUpperCase((char) b[i]);
        }
        return result;
    }
}
