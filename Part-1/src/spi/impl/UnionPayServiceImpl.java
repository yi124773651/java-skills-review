package spi.impl;

import spi.PaymentService;

/**
 * 银联支付实现
 */
public class UnionPayServiceImpl implements PaymentService {

    @Override
    public String getName() {
        return "银联云闪付";
    }

    @Override
    public boolean pay(double amount) {
        System.out.println("【银联云闪付】正在处理支付...");
        System.out.println("【银联云闪付】成功支付: ¥" + amount);
        return true;
    }
}
