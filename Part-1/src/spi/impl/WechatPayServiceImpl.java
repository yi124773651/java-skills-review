package spi.impl;

import spi.PaymentService;

/**
 * 微信支付实现
 */
public class WechatPayServiceImpl implements PaymentService {

    @Override
    public String getName() {
        return "微信支付";
    }

    @Override
    public boolean pay(double amount) {
        System.out.println("【微信支付】正在处理支付...");
        System.out.println("【微信支付】成功支付: ¥" + amount);
        return true;
    }
}
