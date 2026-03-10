package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.mybatis.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户 Mapper 接口 —— 演示 BaseMapper 通用 CRUD + 自定义 SQL
 */
public interface UserMapper extends BaseMapper<User> {

    /**
     * 注解方式的自定义查询
     */
    @Select("SELECT * FROM `user` WHERE status = #{status} AND deleted = 0")
    List<User> selectByStatus(@Param("status") String status);

    /**
     * XML 方式的条件查询（对应 mapper/UserMapper.xml）
     */
    List<User> selectByCondition(@Param("userName") String userName,
                                 @Param("minAge") Integer minAge,
                                 @Param("maxAge") Integer maxAge);

    /**
     * 自定义 SQL + 分页（MP 分页插件自动追加 LIMIT）
     */
    IPage<User> selectPageByStatus(Page<User> page, @Param("status") String status);
}
