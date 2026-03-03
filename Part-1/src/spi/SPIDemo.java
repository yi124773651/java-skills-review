package spi;

import java.util.ServiceLoader;

/**
 * SPI 机制演示
 *
 * SPI (Service Provider Interface) 是 Java 提供的一种服务发现机制
 *
 * 核心三要素：
 * 1. 服务接口：定义标准 (PaymentService)
 * 2. 服务实现：第三方提供的具体实现 (AlipayServiceImpl, WechatPayServiceImpl...)
 * 3. 配置文件：META-INF/services/接口全限定名，内容为实现类全限定名
 *
 * 典型应用场景：
 * - JDBC Driver 加载
 * - SLF4J 日志门面绑定
 * - Dubbo 扩展点机制
 * - Spring Boot 自动装配 (spring.factories)
 */
public class SPIDemo {

    public static void main(String[] args) {
        System.out.println("============ Java SPI 机制演示 ============\n");

        // 1. 基本使用：加载所有实现
        System.out.println("【示例1】ServiceLoader 加载所有支付服务实现：");
        System.out.println("-".repeat(45));

        // ServiceLoader 会扫描 META-INF/services/ 目录下的配置文件
        // 配置文件名为接口全限定名：spi.PaymentService
        ServiceLoader<PaymentService> serviceLoader = ServiceLoader.load(PaymentService.class);

        // 遍历所有实现（懒加载，迭代时才实例化）
        for (PaymentService service : serviceLoader) {
            System.out.println("发现支付服务: " + service.getName());
            System.out.println("  实现类: " + service.getClass().getName());
        }

        // 2. 调用具体服务
        System.out.println("\n【示例2】调用各支付服务进行支付：");
        System.out.println("-".repeat(45));

        double amount = 99.9;
        for (PaymentService service : serviceLoader) {
            service.pay(amount);
            System.out.println();
        }

        // 3. 按条件选择服务（模拟按需加载）
        System.out.println("【示例3】按名称选择特定支付服务：");
        System.out.println("-".repeat(45));

        PaymentService targetService = findServiceByName(serviceLoader, "微信支付");
        if (targetService != null) {
            System.out.println("找到目标服务: " + targetService.getName());
            targetService.pay(199.9);
        }

        // 4. 演示 SPI 的缺点
        System.out.println("\n【SPI 机制的局限性】");
        System.out.println("-".repeat(45));
        System.out.println("1. 全量加载：无法只加载需要的实现类");
        System.out.println("2. 无法传参：只能通过无参构造器创建实例");
        System.out.println("3. 无 IOC/AOP：不支持依赖注入和切面");
        System.out.println("4. 线程安全：ServiceLoader 非线程安全");
        System.out.println("\n=> Dubbo SPI 针对这些问题进行了增强！");
    }

    /**
     * 按名称查找支付服务
     * 演示：Java SPI 不支持按 key 获取，需要自己遍历
     */
    private static PaymentService findServiceByName(ServiceLoader<PaymentService> loader, String name) {
        // 重新加载，因为 ServiceLoader 的迭代器是一次性的
        loader.reload();
        for (PaymentService service : loader) {
            if (service.getName().equals(name)) {
                return service;
            }
        }
        return null;
    }
}
