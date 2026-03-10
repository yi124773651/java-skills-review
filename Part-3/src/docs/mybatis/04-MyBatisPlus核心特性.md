# MyBatis-Plus 核心特性

## 一、MyBatis-Plus 是什么

MyBatis-Plus（简称 MP）是 MyBatis 的增强工具，**只做增强不做改变**。核心价值：

- 内置通用 CRUD，不用写 XML 即可完成单表操作
- 内置代码生成器、分页插件、性能分析等
- 支持 Lambda 表达式构建条件，编译期检查字段名

```
MyBatis-Plus = MyBatis + 通用 Mapper + 条件构造器 + 分页插件 + 代码生成器
```

---

## 二、核心注解

### @TableName

```java
@TableName("sys_user")  // 指定表名（默认类名驼峰转下划线）
public class User {
    // ...
}
```

### @TableId

```java
@TableId(value = "id", type = IdType.ASSIGN_ID)  // 主键策略
private Long id;

// IdType 枚举：
// AUTO        → 数据库自增
// ASSIGN_ID   → 雪花算法（默认，分布式唯一 ID）
// ASSIGN_UUID → UUID
// INPUT       → 手动输入
// NONE        → 无策略
```

### @TableField

```java
@TableField("user_name")           // 指定列名
private String userName;

@TableField(exist = false)         // 非数据库字段
private String roleNames;

@TableField(fill = FieldFill.INSERT) // 自动填充
private LocalDateTime createTime;

@TableField(fill = FieldFill.INSERT_UPDATE)
private LocalDateTime updateTime;

@TableLogic                         // 逻辑删除字段
@TableField("is_deleted")
private Integer deleted;
```

---

## 三、BaseMapper 通用 CRUD

继承 `BaseMapper<T>` 即可获得 17+ 个通用方法，无需写 SQL：

```java
public interface UserMapper extends BaseMapper<User> {
    // 自动拥有以下方法，无需任何实现
}
```

### 常用方法一览

```java
@Autowired
private UserMapper userMapper;

// ===== 增 =====
userMapper.insert(user);                        // 插入一条

// ===== 删 =====
userMapper.deleteById(1L);                      // 按 ID 删
userMapper.deleteByIds(Arrays.asList(1L, 2L));  // 批量删
userMapper.deleteByMap(map);                    // 按条件 Map 删
userMapper.delete(wrapper);                     // 按条件构造器删

// ===== 改 =====
userMapper.updateById(user);                    // 按 ID 更新（null 字段不更新）
userMapper.update(user, wrapper);               // 按条件更新

// ===== 查 =====
userMapper.selectById(1L);                      // 按 ID 查
userMapper.selectByIds(Arrays.asList(1L, 2L));  // 批量查
userMapper.selectOne(wrapper);                  // 查一条
userMapper.selectList(wrapper);                 // 查列表
userMapper.selectCount(wrapper);                // 查数量
userMapper.selectPage(page, wrapper);           // 分页查询
```

---

## 四、条件构造器 Wrapper（高频考点）

### QueryWrapper

```java
// 字符串方式（有字段名拼错风险）
QueryWrapper<User> wrapper = new QueryWrapper<>();
wrapper.eq("status", "ACTIVE")
       .like("user_name", "Tom")
       .between("age", 18, 30)
       .orderByDesc("create_time");
List<User> users = userMapper.selectList(wrapper);
```

### LambdaQueryWrapper（推荐）

```java
// Lambda 方式（编译期检查，不会写错字段名）
LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
wrapper.eq(User::getStatus, "ACTIVE")
       .like(User::getUserName, "Tom")
       .between(User::getAge, 18, 30)
       .orderByDesc(User::getCreateTime);

// 链式写法
List<User> users = userMapper.selectList(
    new LambdaQueryWrapper<User>()
        .select(User::getId, User::getUserName, User::getEmail) // 指定查询字段
        .eq(User::getStatus, "ACTIVE")
        .last("LIMIT 10")  // 拼接到 SQL 末尾（慎用，有注入风险）
);
```

### 条件拼接（动态条件）

```java
// condition 参数：为 true 时才拼接该条件
String userName = request.getParameter("userName");
Integer age = request.getParameter("age");

LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
wrapper.like(StringUtils.isNotBlank(userName), User::getUserName, userName)
       .eq(age != null, User::getAge, age);
// 等价于 MyBatis XML 的 <if test="userName != null">
```

### UpdateWrapper

```java
// 更新指定字段
LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<>();
wrapper.set(User::getStatus, "INACTIVE")
       .set(User::getUpdateTime, LocalDateTime.now())
       .eq(User::getId, 1L);
userMapper.update(null, wrapper);
// UPDATE user SET status='INACTIVE', update_time='...' WHERE id=1
```

### 常用条件方法

| 方法 | SQL | 示例 |
|------|-----|------|
| eq | = | eq("name", "Tom") |
| ne | != | ne("status", "DELETED") |
| gt / ge | > / >= | gt("age", 18) |
| lt / le | < / <= | lt("age", 60) |
| like | LIKE '%x%' | like("name", "Tom") |
| likeLeft | LIKE '%x' | likeLeft("name", "Tom") |
| likeRight | LIKE 'x%' | likeRight("name", "Tom") |
| between | BETWEEN a AND b | between("age", 18, 30) |
| in | IN (a, b, c) | in("id", 1, 2, 3) |
| isNull | IS NULL | isNull("email") |
| orderByDesc | ORDER BY x DESC | orderByDesc("create_time") |
| groupBy | GROUP BY | groupBy("status") |
| having | HAVING | having("count(id) > 5") |
| or | OR | or().eq("status", "VIP") |
| apply | 自定义 SQL 片段 | apply("date(create_time) = {0}", "2024-01-01") |

---

## 五、IService 服务层封装

```java
// Service 接口
public interface UserService extends IService<User> {
    // 自定义业务方法
}

// Service 实现
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User>
                             implements UserService {
    // 自动拥有 IService 的所有方法
}
```

### IService 扩展方法

```java
@Autowired
private UserService userService;

// 批量操作（IService 独有，BaseMapper 没有）
userService.saveBatch(userList);                    // 批量插入
userService.saveBatch(userList, 500);               // 批量插入，每500条一批
userService.saveOrUpdateBatch(userList);            // 批量插入或更新
userService.updateBatchById(userList);              // 批量按 ID 更新
userService.removeBatchByIds(idList);               // 批量删除

// 链式查询
userService.lambdaQuery()
    .eq(User::getStatus, "ACTIVE")
    .list();                                        // 返回 List

userService.lambdaQuery()
    .eq(User::getId, 1L)
    .one();                                         // 返回单个

// 链式更新
userService.lambdaUpdate()
    .set(User::getStatus, "INACTIVE")
    .eq(User::getId, 1L)
    .update();
```

---

## 六、分页插件

### 配置

```java
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 分页插件
        interceptor.addInnerInterceptor(
            new PaginationInnerInterceptor(DbType.MYSQL)
        );
        return interceptor;
    }
}
```

### 使用

```java
// 基本分页
Page<User> page = new Page<>(1, 10);  // 第1页，每页10条
Page<User> result = userMapper.selectPage(page,
    new LambdaQueryWrapper<User>().eq(User::getStatus, "ACTIVE")
);

result.getRecords();    // 数据列表
result.getTotal();      // 总记录数
result.getPages();      // 总页数
result.getCurrent();    // 当前页码
result.getSize();       // 每页大小

// 自定义 SQL 分页
// Mapper 接口
IPage<User> selectUserPage(Page<User> page, @Param("status") String status);

// Mapper XML
<select id="selectUserPage" resultType="User">
    SELECT * FROM user WHERE status = #{status}
</select>
<!-- 分页插件自动添加 LIMIT -->
```

---

## 七、自动填充

```java
// 1. 实体类标注填充策略
@TableField(fill = FieldFill.INSERT)
private LocalDateTime createTime;

@TableField(fill = FieldFill.INSERT_UPDATE)
private LocalDateTime updateTime;

// 2. 实现 MetaObjectHandler
@Component
public class AutoFillHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        this.strictInsertFill(metaObject, "createTime",
            LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updateTime",
            LocalDateTime.class, LocalDateTime.now());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime",
            LocalDateTime.class, LocalDateTime.now());
    }
}
```

---

## 八、逻辑删除

```yaml
# application.yml 全局配置
mybatis-plus:
  global-config:
    db-config:
      logic-delete-field: deleted    # 全局逻辑删除字段名
      logic-delete-value: 1          # 已删除值
      logic-not-delete-value: 0      # 未删除值
```

```java
// 实体类
@TableLogic
private Integer deleted;

// 调用 delete 方法 → 实际执行 UPDATE
userMapper.deleteById(1L);
// SQL: UPDATE user SET is_deleted = 1 WHERE id = 1

// 调用 select 方法 → 自动追加条件
userMapper.selectList(null);
// SQL: SELECT * FROM user WHERE is_deleted = 0
```

---

## 九、乐观锁插件

```java
// 1. 配置插件
@Bean
public MybatisPlusInterceptor mybatisPlusInterceptor() {
    MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
    interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
    interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
    return interceptor;
}

// 2. 实体类添加版本号字段
@Version
private Integer version;

// 3. 使用
User user = userMapper.selectById(1L);   // version=1
user.setUserName("newName");
userMapper.updateById(user);
// SQL: UPDATE user SET user_name='newName', version=2
//      WHERE id=1 AND version=1
// 如果 version 不匹配（被其他线程修改），更新行数为 0
```

---

## 十、常见面试题

1. **MyBatis-Plus 和 MyBatis 的关系？**
   - MP 是 MyBatis 的增强，不做修改；引入 MP 后仍可正常使用 MyBatis 的 XML 和注解

2. **LambdaQueryWrapper 相比 QueryWrapper 的优势？**
   - 编译期检查字段名，重构时自动同步，不会因拼错字段名导致运行时错误

3. **MP 的分页原理？**
   - 基于 MyBatis 插件机制，拦截 Executor#query，自动拼接 LIMIT/OFFSET 并执行 COUNT 查询

4. **逻辑删除后 SELECT 查询怎么处理的？**
   - MP 自动在所有查询 SQL 后追加 `WHERE deleted = 0` 条件

5. **MP 的 ID 生成策略有哪些？默认是什么？**
   - AUTO/ASSIGN_ID/ASSIGN_UUID/INPUT/NONE；默认 ASSIGN_ID（雪花算法）
