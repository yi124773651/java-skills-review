package io;

import java.io.*;

/**
 * 字节流示例 - Java IO 基础
 *
 * 面试考点：
 * 1. InputStream/OutputStream 是所有字节流的基类
 * 2. 字节流处理单位是 byte (8 bit)
 * 3. 适用于所有类型文件（图片、音视频、二进制文件）
 * 4. 必须手动关闭资源或使用 try-with-resources
 */
public class ByteStreamDemo {

    public static void main(String[] args) {
        String basePath = "D:/sorce_code_learning/java-skills-review/Day-1/src/io/test_files/";

        // 创建测试目录
        new File(basePath).mkdirs();

        System.out.println("========== 字节流示例 ==========\n");

        // 1. FileInputStream / FileOutputStream 基础读写
        testFileStream(basePath);

        // 2. BufferedInputStream / BufferedOutputStream 缓冲流
        testBufferedStream(basePath);

        // 3. ByteArrayInputStream / ByteArrayOutputStream 内存流
        testByteArrayStream();

        // 4. DataInputStream / DataOutputStream 基本类型读写
        testDataStream(basePath);

        // 5. ObjectInputStream / ObjectOutputStream 对象序列化
        testObjectStream(basePath);
    }

    /**
     * 1. 基础文件字节流
     * 面试题：FileInputStream 读取文件的方式有哪些？
     */
    public static void testFileStream(String basePath) {
        System.out.println("--- 1. FileInputStream/FileOutputStream ---");
        String filePath = basePath + "byte_test.txt";

        // 写入数据
        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            String content = "Hello, Java IO!";
            fos.write(content.getBytes());  // 字符串转字节数组写入
            System.out.println("写入成功: " + content);
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取数据 - 方式1：逐字节读取
        try (FileInputStream fis = new FileInputStream(filePath)) {
            System.out.print("逐字节读取: ");
            int data;
            while ((data = fis.read()) != -1) {  // read() 返回 -1 表示读完
                System.out.print((char) data);
            }
            System.out.println();
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取数据 - 方式2：使用字节数组批量读取（推荐）
        try (FileInputStream fis = new FileInputStream(filePath)) {
            byte[] buffer = new byte[1024];
            int len;
            StringBuilder sb = new StringBuilder();
            while ((len = fis.read(buffer)) != -1) {
                sb.append(new String(buffer, 0, len));  // 注意：只取实际读取的长度
            }
            System.out.println("批量读取: " + sb);
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 2. 缓冲字节流
     * 面试题：为什么 BufferedInputStream 比 FileInputStream 快？
     * 答：BufferedInputStream 内部维护了 8KB 缓冲区，减少了系统调用次数
     */
    public static void testBufferedStream(String basePath) {
        System.out.println("--- 2. BufferedInputStream/BufferedOutputStream ---");
        String filePath = basePath + "buffered_test.txt";

        // 装饰器模式：BufferedOutputStream 包装 FileOutputStream
        try (BufferedOutputStream bos = new BufferedOutputStream(
                new FileOutputStream(filePath))) {
            String content = "Buffered Stream 缓冲流测试";
            bos.write(content.getBytes());
            // bos.flush();  // 可手动刷新缓冲区，close() 时会自动 flush
            System.out.println("缓冲写入成功");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取
        try (BufferedInputStream bis = new BufferedInputStream(
                new FileInputStream(filePath))) {
            byte[] buffer = new byte[1024];
            int len = bis.read(buffer);
            System.out.println("缓冲读取: " + new String(buffer, 0, len));
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 3. 内存字节流
     * 用途：在内存中操作字节数组，常用于：
     * - 深拷贝（序列化方式）
     * - 数据转换
     * - 临时存储
     */
    public static void testByteArrayStream() {
        System.out.println("--- 3. ByteArrayInputStream/ByteArrayOutputStream ---");

        // ByteArrayOutputStream：写入内存
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            baos.write("Hello ".getBytes());
            baos.write("Memory Stream".getBytes());

            // 获取写入的字节数组
            byte[] data = baos.toByteArray();
            System.out.println("写入内存: " + new String(data));

            // ByteArrayInputStream：从内存读取
            ByteArrayInputStream bais = new ByteArrayInputStream(data);
            byte[] buffer = new byte[data.length];
            bais.read(buffer);
            System.out.println("从内存读取: " + new String(buffer));

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 4. 数据流 - 读写基本数据类型
     * 特点：可以读写 int, long, double, boolean, UTF 字符串等基本类型
     */
    public static void testDataStream(String basePath) {
        System.out.println("--- 4. DataInputStream/DataOutputStream ---");
        String filePath = basePath + "data_test.dat";

        // 写入基本类型
        try (DataOutputStream dos = new DataOutputStream(
                new FileOutputStream(filePath))) {
            dos.writeInt(100);
            dos.writeDouble(3.14);
            dos.writeBoolean(true);
            dos.writeUTF("Java 数据流");  // 写入 UTF-8 字符串
            System.out.println("写入基本类型成功");
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 读取基本类型（顺序必须与写入一致！）
        try (DataInputStream dis = new DataInputStream(
                new FileInputStream(filePath))) {
            int intVal = dis.readInt();
            double doubleVal = dis.readDouble();
            boolean boolVal = dis.readBoolean();
            String strVal = dis.readUTF();

            System.out.println("读取结果: int=" + intVal +
                             ", double=" + doubleVal +
                             ", boolean=" + boolVal +
                             ", string=" + strVal);
        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println();
    }

    /**
     * 5. 对象流 - 序列化与反序列化
     * 面试题：
     * 1. 什么是序列化？将对象转换为字节序列的过程
     * 2. serialVersionUID 的作用？版本控制，反序列化时校验类版本
     * 3. transient 关键字的作用？标记的字段不参与序列化
     */
    public static void testObjectStream(String basePath) {
        System.out.println("--- 5. ObjectInputStream/ObjectOutputStream ---");
        String filePath = basePath + "object_test.dat";

        // 创建测试对象
        Person person = new Person("张三", 25, "secret_password");

        // 序列化
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(filePath))) {
            oos.writeObject(person);
            System.out.println("序列化成功: " + person);
        } catch (IOException e) {
            e.printStackTrace();
        }

        // 反序列化
        try (ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(filePath))) {
            Person readPerson = (Person) ois.readObject();
            System.out.println("反序列化成功: " + readPerson);
            System.out.println("注意：transient 字段 password = " + readPerson.getPassword());
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
        }

        System.out.println();
    }
}

/**
 * 用于测试序列化的实体类
 */
class Person implements Serializable {
    // 版本号，反序列化时校验
    private static final long serialVersionUID = 1L;

    private String name;
    private int age;
    private transient String password;  // transient 不参与序列化

    public Person(String name, int age, String password) {
        this.name = name;
        this.age = age;
        this.password = password;
    }

    public String getPassword() {
        return password;
    }

    @Override
    public String toString() {
        return "Person{name='" + name + "', age=" + age + ", password='" + password + "'}";
    }
}
