package com.example.mybatis.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置类 —— 注册插件
 *
 * 面试考点：
 * 1. 分页插件原理 → 拦截 Executor#query，自动改写 SQL 添加 LIMIT
 * 2. 乐观锁原理 → 更新时自动在 WHERE 条件中添加 version 判断
 * 3. 插件注册顺序 → 多个插件按添加顺序形成拦截链
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 乐观锁插件（建议放在分页之前）
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());

        // 分页插件（指定数据库类型以生成正确的分页语句）
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.H2));

        return interceptor;
    }
}
