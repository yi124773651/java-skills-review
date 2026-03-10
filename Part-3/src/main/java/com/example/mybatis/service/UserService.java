package com.example.mybatis.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.User;

import java.util.List;

/**
 * 用户 Service 接口 —— 继承 IService 获得丰富的服务层方法
 */
public interface UserService extends IService<User> {

    /**
     * 根据状态查询用户（自定义业务方法）
     */
    List<User> findByStatus(String status);

    /**
     * 条件查询（演示 LambdaQueryWrapper）
     */
    List<User> search(String userName, Integer minAge, Integer maxAge);
}
