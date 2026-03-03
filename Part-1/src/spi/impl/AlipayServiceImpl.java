package spi.impl;

import spi.PaymentService;

/**
 * 支付宝支付实现
 */
public class AlipayServiceImpl implements PaymentService {

    @Override
    public String getName() {
        return "支付宝";
    }

    @Override
    public boolean pay(double amount) {
        System.out.println("【支付宝】正在处理支付...");
        System.out.println("【支付宝】成功支付: ¥" + amount);
        return true;
    }
}
