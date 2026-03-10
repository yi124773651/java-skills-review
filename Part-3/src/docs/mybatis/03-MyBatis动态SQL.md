# MyBatis 动态 SQL

## 一、动态 SQL 概述

MyBatis 最强大的特性之一——根据条件动态拼接 SQL，避免手写字符串拼接的繁琐和错误。

---

## 二、核心标签

### 1. if

```xml
<select id="selectByCondition" resultType="User">
    SELECT * FROM user
    WHERE status = 'ACTIVE'
    <if test="userName != null and userName != ''">
        AND user_name LIKE CONCAT('%', #{userName}, '%')
    </if>
    <if test="email != null">
        AND email = #{email}
    </if>
</select>
```

### 2. where

自动处理第一个条件前的 `AND`/`OR`，避免 `WHERE AND ...` 语法错误：

```xml
<select id="selectByCondition" resultType="User">
    SELECT * FROM user
    <where>
        <if test="userName != null">
            AND user_name = #{userName}  <!-- 自动去掉开头的 AND -->
        </if>
        <if test="email != null">
            AND email = #{email}
        </if>
    </where>
    <!-- 所有条件都为 null 时，WHERE 子句整体不生成 -->
</select>
```

### 3. choose / when / otherwise（类似 switch-case）

```xml
<select id="selectByPriority" resultType="User">
    SELECT * FROM user
    <where>
        <choose>
            <when test="id != null">
                id = #{id}
            </when>
            <when test="userName != null">
                user_name = #{userName}
            </when>
            <otherwise>
                status = 'ACTIVE'
            </otherwise>
        </choose>
    </where>
</select>
```

### 4. set

用于 UPDATE 语句，自动处理末尾多余的逗号：

```xml
<update id="updateSelective">
    UPDATE user
    <set>
        <if test="userName != null">user_name = #{userName},</if>
        <if test="email != null">email = #{email},</if>
        <if test="age != null">age = #{age},</if>
    </set>
    WHERE id = #{id}
</update>
```

### 5. foreach

用于 IN 查询和批量操作：

```xml
<!-- IN 查询 -->
<select id="selectByIds" resultType="User">
    SELECT * FROM user WHERE id IN
    <foreach collection="ids" item="id" open="(" separator="," close=")">
        #{id}
    </foreach>
</select>
<!-- 生成: SELECT * FROM user WHERE id IN (1, 2, 3) -->

<!-- 批量插入 -->
<insert id="batchInsert">
    INSERT INTO user (user_name, email) VALUES
    <foreach collection="users" item="user" separator=",">
        (#{user.userName}, #{user.email})
    </foreach>
</insert>
<!-- 生成: INSERT INTO user (user_name, email) VALUES ('Tom','a@b.com'),('Jerry','c@d.com') -->
```

**foreach 属性说明**：

| 属性 | 说明 |
|------|------|
| collection | 集合参数名（List→"list"，数组→"array"，或 @Param 指定） |
| item | 迭代变量名 |
| index | 索引变量名（List 是下标，Map 是 key） |
| open | 开始符号 |
| close | 结束符号 |
| separator | 分隔符 |

### 6. trim

最灵活的标签，可以自定义前缀/后缀及需要去除的内容：

```xml
<!-- trim 实现 where 的效果 -->
<trim prefix="WHERE" prefixOverrides="AND |OR ">
    <if test="userName != null">AND user_name = #{userName}</if>
    <if test="email != null">AND email = #{email}</if>
</trim>

<!-- trim 实现 set 的效果 -->
<trim prefix="SET" suffixOverrides=",">
    <if test="userName != null">user_name = #{userName},</if>
    <if test="email != null">email = #{email},</if>
</trim>
```

### 7. sql / include（SQL 片段复用）

```xml
<sql id="baseColumns">
    id, user_name, email, age, status, create_time
</sql>

<select id="selectById" resultType="User">
    SELECT <include refid="baseColumns"/> FROM user WHERE id = #{id}
</select>

<select id="selectAll" resultType="User">
    SELECT <include refid="baseColumns"/> FROM user
</select>
```

---

## 三、动态 SQL 的实现原理

MyBatis 使用 **OGNL 表达式** 解析 `test` 属性中的条件：

```xml
<!-- OGNL 表达式示例 -->
<if test="userName != null">              <!-- 判空 -->
<if test="userName != null and userName != ''"> <!-- 判空和空串 -->
<if test="age > 18">                      <!-- 比较 -->
<if test="list != null and list.size() > 0"> <!-- 集合 -->
<if test="type == 'admin'">               <!-- 字符串比较 -->
```

### 底层实现

```
XML 标签解析为 SqlNode 树：
  MixedSqlNode
    ├── StaticTextSqlNode（静态 SQL）
    ├── IfSqlNode（条件判断）
    ├── ForEachSqlNode（循环）
    ├── WhereSqlNode / SetSqlNode / TrimSqlNode
    └── ChooseSqlNode
        ↓
运行时遍历 SqlNode 树，根据参数动态拼接 SQL
        ↓
生成最终的 BoundSql（含完整 SQL 和参数列表）
```

---

## 四、注解方式的动态 SQL

除了 XML，也可以用 `@Select` + `<script>` 或 Provider 实现动态 SQL：

```java
// 方式 1：<script> 标签
@Select("<script>" +
        "SELECT * FROM user" +
        "<where>" +
        "  <if test='userName != null'>AND user_name = #{userName}</if>" +
        "  <if test='email != null'>AND email = #{email}</if>" +
        "</where>" +
        "</script>")
List<User> selectByCondition(@Param("userName") String userName,
                             @Param("email") String email);

// 方式 2：@SelectProvider（适合复杂动态 SQL）
@SelectProvider(type = UserSqlProvider.class, method = "selectByCondition")
List<User> selectByCondition(UserQuery query);

public class UserSqlProvider {
    public String selectByCondition(UserQuery query) {
        return new SQL() {{
            SELECT("*");
            FROM("user");
            if (query.getUserName() != null) {
                WHERE("user_name = #{userName}");
            }
            if (query.getEmail() != null) {
                WHERE("email = #{email}");
            }
        }}.toString();
    }
}
```

---

## 五、常见面试题

1. **MyBatis 的动态 SQL 有哪些标签？**
   - if、where、set、choose/when/otherwise、foreach、trim、sql/include

2. **foreach 标签的 collection 属性怎么写？**
   - 使用 @Param 注解指定名称；无注解时 List→"list"，数组→"array"

3. **动态 SQL 的实现原理？**
   - XML 标签解析为 SqlNode 树，运行时根据 OGNL 表达式求值，动态拼接为 BoundSql

4. **如何防止 `${}` 导致的 SQL 注入？**
   - 优先用 `#{}`；必须用 `${}` 时做白名单校验
