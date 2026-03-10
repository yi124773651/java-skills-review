package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.mybatis.entity.User;
import com.example.mybatis.mapper.UserMapper;
import com.example.mybatis.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 用户 Service 实现 —— 继承 ServiceImpl 自动获得通用实现
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User>
                             implements UserService {

    @Override
    public List<User> findByStatus(String status) {
        // 使用 BaseMapper 的自定义注解方法
        return baseMapper.selectByStatus(status);
    }

    @Override
    public List<User> search(String userName, Integer minAge, Integer maxAge) {
        // 演示 LambdaQueryWrapper 动态条件拼接
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(userName), User::getUserName, userName)
               .ge(minAge != null, User::getAge, minAge)
               .le(maxAge != null, User::getAge, maxAge)
               .eq(User::getDeleted, 0)
               .orderByDesc(User::getCreateTime);
        return list(wrapper);
    }
}
