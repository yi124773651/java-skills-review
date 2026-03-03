package io;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 字符流示例 - Java IO 基础
 *
 * 面试考点：
 * 1. Reader/Writer 是所有字符流的基类
 * 2. 字符流处理单位是 char (16 bit)
 * 3. 只适用于文本文件，涉及字符编码
 * 4. InputStreamReader/OutputStreamWriter 是字节流和字符流的桥梁
 *
 * 面试题：字节流和字符流的区别？
 * - 处理单位不同：byte vs char
 * - 适用场景不同：所有文件 vs 纯文本
 * - 字符流内部有缓冲，字节流需要手动包装
 * - 字符流涉及编码问题
 */
public class CharStreamDemo {

    public static void main(String[] args) {
        String basePath = "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";
        new File(basePath).mkdirs();

        System.out.println("========== 字符流示例 ==========\n");

        // 1. FileReader / FileWriter
        testFileReaderWriter(basePath);

        // 2. BufferedReader / BufferedWriter
        testBufferedReaderWriter(basePath);

        // 3. InputStreamReader / OutputStreamWriter（桥接流）
        testBridgeStream(basePath);

        // 4. PrintWriter
        testPrintWriter(basePath);

        // 5. StringReader / StringWriter
        testStringReaderWriter();

        // 6. 编码问题演示
        testEncodingIssue(basePath);
    }

    /**
     * 1. 基础字符流
     * 注意：FileReader 使用系统默认编码，可能导致乱码
     */
    public static void testFileReaderWriter(String basePath) {
        System.out.println("--- 1. FileReader/FileWriter ---");
        String filePath = basePath + "char_test.txt";

        // 写入
        try (FileWriter fw = new FileWriter(filePath)) {
            fw.write("Hello, 字符流！");
            fw.write('\n');  // 写入单个字符
            fw.write("第二行内容");
            System.out.println("FileWriter 写入成功");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取 - 逐字符
        try (FileReader fr = new FileReader(filePath)) {
            System.out.print("逐字符读取: ");
            int ch;
            while ((ch = fr.read()) != -1) {
                System.out.print((char) ch);
            }
            System.out.println();
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取 - 使用字符数组
        try (FileReader fr = new FileReader(filePath)) {
            char[] buffer = new char[1024];
            int len = fr.read(buffer);
            System.out.println("数组读取: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 2. 缓冲字符流
     * 面试题：BufferedReader 的 readLine() 方法为什么高效？
     * 答：内部维护 8KB 缓冲区，减少 IO 次数；readLine() 一次读取一行
     */
    public static void testBufferedReaderWriter(String basePath) {
        System.out.println("--- 2. BufferedReader/BufferedWriter ---");
        String filePath = basePath + "buffered_char.txt";

        // 写入
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filePath))) {
            bw.write("第一行：BufferedWriter 测试");
            bw.newLine();  // 跨平台换行符
            bw.write("第二行：使用 newLine() 换行");
            bw.newLine();
            bw.write("第三行：结束");
            System.out.println("BufferedWriter 写入成功");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取 - readLine() 逐行读取（最常用）
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            System.out.println("逐行读取:");
            String line;
            int lineNum = 1;
            while ((line = br.readLine()) != null) {  // 返回 null 表示读完
                System.out.println("  Line " + lineNum++ + ": " + line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        // Java 8+ 使用 Stream API 读取
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            System.out.println("Stream API 读取:");
            br.lines().forEach(line -> System.out.println("  > " + line));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 3. 桥接流 - 字节流转字符流
     * 面试题：如何解决读取文件乱码问题？
     * 答：使用 InputStreamReader 指定正确的编码
     *
     * 这是装饰器模式的典型应用
     */
    public static void testBridgeStream(String basePath) {
        System.out.println("--- 3. InputStreamReader/OutputStreamWriter（桥接流）---");
        String filePath = basePath + "bridge_utf8.txt";

        // 写入 UTF-8 编码文件
        try (OutputStreamWriter osw = new OutputStreamWriter(
                new FileOutputStream(filePath),
                StandardCharsets.UTF_8)) {  // 指定编码
            osw.write("UTF-8 编码的中文内容");
            System.out.println("OutputStreamWriter UTF-8 写入成功");
            System.out.println("当前编码: " + osw.getEncoding());
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取 UTF-8 编码文件
        try (InputStreamReader isr = new InputStreamReader(
                new FileInputStream(filePath),
                StandardCharsets.UTF_8)) {
            char[] buffer = new char[1024];
            int len = isr.read(buffer);
            System.out.println("InputStreamReader 读取: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 使用 BufferedReader 包装（最佳实践）
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(
                        new FileInputStream(filePath),
                        StandardCharsets.UTF_8))) {
            System.out.println("最佳实践读取: " + br.readLine());
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 4. PrintWriter - 便捷的文本输出
     * 特点：
     * - 自动刷新（可选）
     * - 不抛出 IOException
     * - 支持 printf 格式化
     */
    public static void testPrintWriter(String basePath) {
        System.out.println("--- 4. PrintWriter ---");
        String filePath = basePath + "print_writer.txt";

        // autoFlush=true 表示每次 println 后自动刷新
        try (PrintWriter pw = new PrintWriter(
                new BufferedWriter(new FileWriter(filePath)), true)) {

            pw.println("PrintWriter 第一行");
            pw.printf("格式化输出: name=%s, age=%d%n", "张三", 25);
            pw.print("不换行内容");
            pw.println(" - 补充内容");

            // 检查是否有错误
            if (pw.checkError()) {
                System.out.println("PrintWriter 发生错误");
            } else {
                System.out.println("PrintWriter 写入成功");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取验证
        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            System.out.println("读取 PrintWriter 文件:");
            br.lines().forEach(line -> System.out.println("  " + line));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 5. 内存字符流
     * 用途：在内存中操作字符串
     */
    public static void testStringReaderWriter() {
        System.out.println("--- 5. StringReader/StringWriter ---");

        // StringWriter
        StringWriter sw = new StringWriter();
        sw.write("Hello ");
        sw.write("StringWriter!");

        String result = sw.toString();
        System.out.println("StringWriter 结果: " + result);

        // StringReader
        StringReader sr = new StringReader(result);
        try {
            char[] buffer = new char[1024];
            int len = sr.read(buffer);
            System.out.println("StringReader 读取: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 6. 编码问题演示
     * 面试重点：理解乱码产生的原因
     */
    public static void testEncodingIssue(String basePath) {
        System.out.println("--- 6. 编码问题演示 ---");
        String filePath = basePath + "encoding_test.txt";
        String content = "中文内容 Chinese";

        // 用 GBK 编码写入
        try (OutputStreamWriter osw = new OutputStreamWriter(
                new FileOutputStream(filePath), "GBK")) {
            osw.write(content);
            System.out.println("GBK 编码写入: " + content);
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 用 UTF-8 编码读取（会乱码！）
        try (InputStreamReader isr = new InputStreamReader(
                new FileInputStream(filePath), StandardCharsets.UTF_8)) {
            char[] buffer = new char[1024];
            int len = isr.read(buffer);
            System.out.println("UTF-8 错误读取（乱码）: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 用 GBK 编码读取（正确）
        try (InputStreamReader isr = new InputStreamReader(
                new FileInputStream(filePath), "GBK")) {
            char[] buffer = new char[1024];
            int len = isr.read(buffer);
            System.out.println("GBK 正确读取: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println("\n结论：编码和解码必须使用相同的字符集！");
        System.out.println("常用编码: " + Charset.defaultCharset() + " (系统默认)");
        System.out.println();
    }
}
