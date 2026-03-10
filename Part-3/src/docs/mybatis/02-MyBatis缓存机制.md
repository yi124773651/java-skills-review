# MyBatis 缓存机制

## 一、缓存体系概览

```
┌──────────────────────────────────────────┐
│             二级缓存（Mapper 级别）         │
│        多个 SqlSession 共享                │
│  ┌────────────────────────────────────┐  │
│  │       一级缓存（SqlSession 级别）    │  │
│  │       单个 SqlSession 内有效        │  │
│  │  ┌──────────────────────────────┐  │  │
│  │  │        数据库                  │  │  │
│  │  └──────────────────────────────┘  │  │
│  └────────────────────────────────────┘  │
└──────────────────────────────────────────┘

查询顺序：二级缓存 → 一级缓存 → 数据库
```

---

## 二、一级缓存（Local Cache）

### 基本特性

- **作用域**：SqlSession 级别（默认开启，无法关闭）
- **数据结构**：HashMap（`PerpetualCache`）
- **生命周期**：与 SqlSession 相同

### 缓存命中条件

以下条件全部满足才命中：
1. 同一个 SqlSession
2. 同一个 MappedStatement（namespace + id）
3. 相同的 SQL 和参数
4. 相同的 RowBounds（分页参数）
5. 没有执行 flushCache 的操作

### 缓存失效场景

```java
SqlSession session = sqlSessionFactory.openSession();
UserMapper mapper = session.getMapper(UserMapper.class);

// 第一次查询：查数据库，放入一级缓存
User user1 = mapper.selectById(1L);

// 第二次查询：命中一级缓存，不查数据库
User user2 = mapper.selectById(1L);
// user1 == user2  → true（同一个对象引用！）

// --------- 以下操作会清空一级缓存 ---------

// 1. 执行 INSERT/UPDATE/DELETE
mapper.updateById(someUser);
User user3 = mapper.selectById(1L); // 重新查库

// 2. 手动清空
session.clearCache();

// 3. 调用 commit() / close()
session.commit();
```

### Spring 整合时的一级缓存

> **重要**：Spring 整合 MyBatis 后，默认每次 Mapper 调用都创建新的 SqlSession，一级缓存几乎失效！

```java
@Service
public class UserService {
    @Autowired
    private UserMapper userMapper;

    public void test() {
        // 两次调用使用不同的 SqlSession → 一级缓存不生效
        User u1 = userMapper.selectById(1L); // SqlSession A
        User u2 = userMapper.selectById(1L); // SqlSession B（新建）
        // u1 != u2
    }

    @Transactional // 在同一个事务内复用 SqlSession
    public void testWithTx() {
        User u1 = userMapper.selectById(1L); // SqlSession A
        User u2 = userMapper.selectById(1L); // SqlSession A（复用）
        // u1 == u2 → 一级缓存生效
    }
}
```

---

## 三、二级缓存（Global Cache）

### 基本特性

- **作用域**：Mapper（namespace）级别，多个 SqlSession 共享
- **默认关闭**，需要手动开启
- **存储**：序列化后的数据副本（非对象引用）
- **生效时机**：SqlSession **关闭或提交后**，数据才从一级缓存写入二级缓存

### 开启方式

```yaml
# 全局开关（默认 true，一般不需要改）
mybatis-plus:
  configuration:
    cache-enabled: true
```

```xml
<!-- 在 Mapper XML 中启用 -->
<mapper namespace="com.example.mapper.UserMapper">
    <cache
        eviction="LRU"           <!-- 淘汰策略 -->
        flushInterval="60000"    <!-- 刷新间隔 60s -->
        size="1024"              <!-- 缓存数量上限 -->
        readOnly="false"         <!-- false=可读写(安全)，true=只读(快) -->
    />
</mapper>
```

```java
// 实体类必须实现 Serializable（readOnly=false 时）
public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    // ...
}
```

### 淘汰策略

| 策略 | 说明 |
|------|------|
| **LRU**（默认） | 最近最少使用 |
| FIFO | 先进先出 |
| SOFT | 软引用（内存不足时回收） |
| WEAK | 弱引用（GC 时回收） |

### 二级缓存的问题

#### 多表关联查询导致脏数据

```java
// UserMapper namespace 下的查询关联了 order 表
@Select("SELECT u.*, o.amount FROM user u JOIN order o ON u.id = o.user_id WHERE u.id = #{id}")
User selectWithOrder(Long id);

// OrderMapper 更新了 order 表
// 但 UserMapper 的二级缓存不会失效！→ 读到旧数据
```

**解决方案**：
```xml
<!-- 引用其他 namespace 的缓存，保证同一个缓存空间 -->
<cache-ref namespace="com.example.mapper.OrderMapper"/>
```

---

## 四、缓存执行流程

```
查询请求
    ↓
CachingExecutor（装饰器）
    ↓
二级缓存命中？ ── 是 → 返回缓存数据
    │ 否
    ↓
BaseExecutor
    ↓
一级缓存命中？ ── 是 → 返回缓存数据
    │ 否
    ↓
查询数据库
    ↓
结果放入一级缓存
    ↓
SqlSession close/commit 时
    ↓
一级缓存数据写入二级缓存
```

---

## 五、实际项目中的缓存建议

| 场景 | 建议 |
|------|------|
| 一级缓存 | 默认开启即可，注意 Spring 环境下需要 @Transactional 才能复用 |
| 二级缓存 | **生产环境一般不用**，推荐 Redis 等外部缓存替代 |
| 分页查询 | 缓存效果差，不建议用 MyBatis 缓存 |
| 频繁更新的表 | 缓存命中率低，不适合 |
| 读多写少的字典表 | 适合开启二级缓存 |

```java
// 实际项目推荐：Spring Cache + Redis 替代 MyBatis 二级缓存
@Cacheable(value = "users", key = "#id")
public User findById(Long id) {
    return userMapper.selectById(id);
}
```

---

## 六、常见面试题

1. **MyBatis 的一级缓存和二级缓存的区别？**
   - 一级缓存 SqlSession 级别/默认开启/同一对象引用；二级缓存 Mapper 级别/手动开启/序列化副本

2. **Spring 整合 MyBatis 后一级缓存还有效吗？**
   - 无事务时每次创建新 SqlSession，一级缓存几乎失效；开启 @Transactional 后有效

3. **二级缓存有什么问题？实际用吗？**
   - 多表关联时有脏数据风险；生产环境推荐用 Redis 替代

4. **一级缓存什么时候会失效？**
   - 执行增删改、手动 clearCache()、commit/close、不同 SqlSession
