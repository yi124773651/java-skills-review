package com.example.mybatis;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.mybatis.entity.User;
import com.example.mybatis.mapper.UserMapper;
import com.example.mybatis.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MyBatis-Plus 功能演示测试
 *
 * 覆盖面试高频知识点：
 * 1. BaseMapper 通用 CRUD
 * 2. LambdaQueryWrapper 条件构造
 * 3. 分页查询
 * 4. 自动填充
 * 5. 逻辑删除
 * 6. 乐观锁
 * 7. 自定义 XML SQL
 * 8. IService 批量操作
 */
@SpringBootTest
class MybatisDemoTest {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UserService userService;

    // ==================== BaseMapper CRUD ====================

    @Test
    @DisplayName("selectById —— 按主键查询")
    void testSelectById() {
        User user = userMapper.selectById(1L);
        assertNotNull(user);
        assertEquals("Tom", user.getUserName());
        System.out.println("查询结果: " + user);
    }

    @Test
    @DisplayName("selectList —— LambdaQueryWrapper 条件查询")
    void testLambdaQuery() {
        // 演示：查询年龄 >= 25 且状态为 ACTIVE 的用户
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(User::getAge, 25)
               .eq(User::getStatus, "ACTIVE")
               .orderByAsc(User::getAge);

        List<User> users = userMapper.selectList(wrapper);
        assertFalse(users.isEmpty());
        users.forEach(u -> {
            assertTrue(u.getAge() >= 25);
            assertEquals("ACTIVE", u.getStatus());
        });
        System.out.println("条件查询结果: " + users);
    }

    @Test
    @DisplayName("selectList —— 动态条件拼接（condition 参数）")
    void testDynamicCondition() {
        // 模拟前端传参：只传了 userName，没传 age
        String userName = "Tom";
        Integer minAge = null;

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(userName != null, User::getUserName, userName)
               .ge(minAge != null, User::getAge, minAge);
        // minAge 为 null → ge 条件不拼接（等价于 MyBatis <if test="">）

        List<User> users = userMapper.selectList(wrapper);
        assertFalse(users.isEmpty());
        System.out.println("动态条件查询: " + users);
    }

    @Test
    @DisplayName("selectByIds —— 批量查询")
    void testSelectByIds() {
        List<User> users = userMapper.selectBatchIds(Arrays.asList(1L, 2L, 3L));
        assertEquals(3, users.size());
    }

    // ==================== 插入与自动填充 ====================

    @Test
    @DisplayName("insert —— 插入并验证自动填充")
    void testInsertWithAutoFill() {
        User user = new User();
        user.setUserName("NewUser");
        user.setEmail("new@example.com");
        user.setAge(20);
        user.setStatus("ACTIVE");

        int rows = userMapper.insert(user);
        assertEquals(1, rows);
        assertNotNull(user.getId(), "雪花算法应自动生成 ID");
        assertNotNull(user.getCreateTime(), "createTime 应被自动填充");
        assertNotNull(user.getUpdateTime(), "updateTime 应被自动填充");

        System.out.println("插入成功, ID=" + user.getId()
                + ", createTime=" + user.getCreateTime());
    }

    // ==================== 更新与乐观锁 ====================

    @Test
    @DisplayName("updateById —— 乐观锁演示")
    void testOptimisticLock() {
        // 1. 查询用户（获取当前 version）
        User user = userMapper.selectById(1L);
        int oldVersion = user.getVersion();

        // 2. 修改并更新
        user.setUserName("Tom_Updated");
        userMapper.updateById(user);
        // SQL: UPDATE user SET user_name='Tom_Updated', version=2
        //      WHERE id=1 AND version=1

        // 3. 验证 version 已递增
        User updated = userMapper.selectById(1L);
        assertEquals(oldVersion + 1, updated.getVersion());
        System.out.println("乐观锁更新成功, version: " + oldVersion + " → " + updated.getVersion());
    }

    @Test
    @DisplayName("LambdaUpdateWrapper —— 条件更新")
    void testUpdateWrapper() {
        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(User::getStatus, "VIP")
               .eq(User::getUserName, "Jerry");

        userMapper.update(null, wrapper);
        // SQL: UPDATE user SET status='VIP' WHERE user_name='Jerry' AND deleted=0

        User jerry = userMapper.selectOne(
            new LambdaQueryWrapper<User>().eq(User::getUserName, "Jerry")
        );
        assertEquals("VIP", jerry.getStatus());
    }

    // ==================== 逻辑删除 ====================

    @Test
    @DisplayName("deleteById —— 逻辑删除演示")
    void testLogicDelete() {
        // 插入一条测试数据
        User user = new User();
        user.setUserName("ToBeDeleted");
        user.setEmail("del@example.com");
        user.setAge(99);
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        Long userId = user.getId();

        // 逻辑删除
        userMapper.deleteById(userId);
        // 实际 SQL: UPDATE user SET deleted=1 WHERE id=? AND deleted=0

        // 查询不到（因为自动追加 deleted=0 条件）
        User deleted = userMapper.selectById(userId);
        assertNull(deleted, "逻辑删除后 selectById 应返回 null");
    }

    // ==================== 分页查询 ====================

    @Test
    @DisplayName("selectPage —— 分页查询")
    void testPagination() {
        Page<User> page = new Page<>(1, 2); // 第1页，每页2条
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getStatus, "ACTIVE");

        Page<User> result = userMapper.selectPage(page, wrapper);

        System.out.println("总记录数: " + result.getTotal());
        System.out.println("总页数: " + result.getPages());
        System.out.println("当前页数据: " + result.getRecords());

        assertTrue(result.getTotal() > 0);
        assertTrue(result.getRecords().size() <= 2);
    }

    // ==================== 自定义 XML SQL ====================

    @Test
    @DisplayName("自定义 XML —— 动态 SQL 条件查询")
    void testXmlDynamicSql() {
        // 只传 userName，不传年龄范围
        List<User> users = userMapper.selectByCondition("Tom", null, null);
        assertFalse(users.isEmpty());
        System.out.println("XML 动态查询: " + users);

        // 只传年龄范围
        List<User> users2 = userMapper.selectByCondition(null, 25, 35);
        assertFalse(users2.isEmpty());
        users2.forEach(u -> assertTrue(u.getAge() >= 25 && u.getAge() <= 35));
    }

    @Test
    @DisplayName("自定义 XML —— 分页查询")
    void testXmlPagination() {
        Page<User> page = new Page<>(1, 3);
        var result = userMapper.selectPageByStatus(page, "ACTIVE");

        System.out.println("XML 分页 - 总数: " + result.getTotal()
                + ", 数据: " + result.getRecords());
        assertTrue(result.getTotal() > 0);
    }

    // ==================== IService 批量操作 ====================

    @Test
    @DisplayName("IService —— 批量插入")
    void testBatchInsert() {
        List<User> users = List.of(
            createUser("Batch1", "b1@test.com", 21),
            createUser("Batch2", "b2@test.com", 22),
            createUser("Batch3", "b3@test.com", 23)
        );

        boolean success = userService.saveBatch(users);
        assertTrue(success);

        // 验证插入成功
        users.forEach(u -> assertNotNull(u.getId()));
        System.out.println("批量插入 " + users.size() + " 条成功");
    }

    @Test
    @DisplayName("IService —— 链式 Lambda 查询")
    void testLambdaChainQuery() {
        List<User> activeUsers = userService.lambdaQuery()
                .eq(User::getStatus, "ACTIVE")
                .ge(User::getAge, 25)
                .list();

        assertFalse(activeUsers.isEmpty());
        System.out.println("链式查询结果: " + activeUsers);
    }

    // ==================== 辅助方法 ====================

    private User createUser(String name, String email, int age) {
        User user = new User();
        user.setUserName(name);
        user.setEmail(email);
        user.setAge(age);
        user.setStatus("ACTIVE");
        return user;
    }
}
