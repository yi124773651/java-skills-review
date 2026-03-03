package spi;

/**
 * SPI 服务接口 - 支付服务
 * 定义支付的标准接口，具体实现由第三方提供
 */
public interface PaymentService {

    /**
     * 获取支付方式名称
     */
    String getName();

    /**
     * 执行支付
     * @param amount 支付金额
     * @return 是否支付成功
     */
    boolean pay(double amount);
}
