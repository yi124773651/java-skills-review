# Spring MVC 工作原理

## 一、Spring MVC 请求处理流程

这是面试中 **必问** 的知识点，需要能完整描述：

```
客户端请求
    ↓
┌──────────────────────┐
│   DispatcherServlet  │  ← 前端控制器（核心）
│   （统一入口）         │
└──────────┬───────────┘
           ↓
┌──────────────────────┐
│   HandlerMapping     │  ← 处理器映射器
│ 根据 URL 找到 Handler │
└──────────┬───────────┘
           ↓
    HandlerExecutionChain（Handler + 拦截器链）
           ↓
┌──────────────────────┐
│   HandlerAdapter     │  ← 处理器适配器
│ 适配并调用 Handler    │
└──────────┬───────────┘
           ↓
┌──────────────────────┐
│   Controller 方法     │  ← 业务处理
│   （Handler）         │
└──────────┬───────────┘
           ↓
      ModelAndView（或直接返回数据 @ResponseBody）
           ↓
┌──────────────────────┐
│   ViewResolver       │  ← 视图解析器（前后端分离时不走这步）
│ 解析视图名称为 View   │
└──────────┬───────────┘
           ↓
      View 渲染响应
           ↓
      返回客户端
```

### 详细步骤（9 步）

1. 客户端发送 HTTP 请求到 **DispatcherServlet**
2. DispatcherServlet 调用 **HandlerMapping** 查找匹配的 Handler
3. HandlerMapping 返回 **HandlerExecutionChain**（包含 Handler 和拦截器列表）
4. DispatcherServlet 根据 Handler 找到对应的 **HandlerAdapter**
5. HandlerAdapter 执行**拦截器的 preHandle**
6. HandlerAdapter 调用 Handler（**Controller 方法**）
7. Controller 处理完返回 **ModelAndView**（@ResponseBody 场景直接写入响应）
8. DispatcherServlet 调用 **ViewResolver** 解析视图
9. View **渲染**并返回响应，执行拦截器的 **afterCompletion**

---

## 二、核心组件

### 1. DispatcherServlet

- Spring MVC 的核心，本质是一个 Servlet
- 继承关系：`DispatcherServlet → FrameworkServlet → HttpServletBean → HttpServlet`
- 负责统一调度，协调各组件工作

### 2. HandlerMapping（处理器映射器）

常用实现：
- `RequestMappingHandlerMapping`：处理 @RequestMapping 注解
- `SimpleUrlHandlerMapping`：URL → Handler 的简单映射

### 3. HandlerAdapter（处理器适配器）

适配器模式的应用，让 DispatcherServlet 不关心具体 Handler 的类型：
- `RequestMappingHandlerAdapter`：处理 @RequestMapping 标注的方法
- `HttpRequestHandlerAdapter`：处理 HttpRequestHandler
- `SimpleControllerHandlerAdapter`：处理 Controller 接口

### 4. ViewResolver（视图解析器）

前后端分离项目中很少使用，了解即可：
- `InternalResourceViewResolver`：JSP 视图
- `ThymeleafViewResolver`：Thymeleaf 模板

---

## 三、@ResponseBody 处理流程

前后端分离项目中，Controller 返回 JSON 数据的流程：

```
Controller 方法标注 @ResponseBody
    ↓
HandlerAdapter 检测到 @ResponseBody
    ↓
使用 HttpMessageConverter 进行序列化
    ↓
MappingJackson2HttpMessageConverter（JSON）
    ↓
直接写入 HttpServletResponse（不经过 ViewResolver）
```

```java
@RestController // = @Controller + @ResponseBody
@RequestMapping("/api/users")
public class UserController {

    @GetMapping("/{id}")
    public User getUser(@PathVariable Long id) {
        return userService.findById(id); // 自动序列化为 JSON
    }

    @PostMapping
    public ResponseEntity<User> createUser(@RequestBody @Valid User user) {
        User saved = userService.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}
```

---

## 四、拦截器 vs 过滤器

| 特性 | Filter（过滤器） | Interceptor（拦截器） |
|------|-----------------|---------------------|
| 规范 | Servlet 规范 | Spring MVC 规范 |
| 作用范围 | 所有请求（包括静态资源） | 仅 DispatcherServlet 处理的请求 |
| 执行时机 | 在 Servlet 前后 | 在 Handler 前后 |
| 获取 Bean | 不方便 | 可以直接注入 |
| 典型用途 | 编码、跨域、压缩 | 权限校验、日志、登录检查 |

### 拦截器实现

```java
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request,
                            HttpServletResponse response,
                            Object handler) {
        // Controller 方法执行前
        String token = request.getHeader("Authorization");
        if (token == null) {
            response.setStatus(401);
            return false; // 中断请求
        }
        return true; // 继续执行
    }

    @Override
    public void postHandle(HttpServletRequest request,
                          HttpServletResponse response,
                          Object handler, ModelAndView modelAndView) {
        // Controller 方法执行后，视图渲染前
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                               HttpServletResponse response,
                               Object handler, Exception ex) {
        // 请求完成后（视图渲染后），用于资源清理
    }
}

// 注册拦截器
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Autowired
    private AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/login", "/api/register");
    }
}
```

### 执行顺序

```
Filter#doFilter (前)
  → Interceptor#preHandle
    → Controller 方法
  → Interceptor#postHandle
  → View 渲染
  → Interceptor#afterCompletion
Filter#doFilter (后)
```

---

## 五、参数绑定与数据校验

### 常用参数注解

```java
@GetMapping("/search")
public List<User> search(
    @RequestParam String keyword,           // ?keyword=xxx
    @RequestParam(defaultValue = "1") int page,
    @RequestHeader("User-Agent") String ua, // 请求头
    @CookieValue("JSESSIONID") String sid   // Cookie
) { }

@PostMapping("/{id}")
public User update(
    @PathVariable Long id,                  // 路径变量
    @RequestBody @Valid UserDTO dto          // JSON 请求体
) { }
```

### 数据校验

```java
public class UserDTO {
    @NotBlank(message = "用户名不能为空")
    private String username;

    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(min = 6, max = 20, message = "密码长度6-20位")
    private String password;
}

// Controller 中使用
@PostMapping
public User create(@RequestBody @Valid UserDTO dto, BindingResult result) {
    if (result.hasErrors()) {
        // 处理校验错误
    }
}
```

---

## 六、全局异常处理

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e ->
            errors.put(e.getField(), e.getDefaultMessage())
        );
        return ResponseEntity.badRequest().body(errors);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleAll(Exception ex) {
        return ResponseEntity.status(500).body("服务器内部错误");
    }
}
```

---

## 七、常见面试题

1. **Spring MVC 的请求处理流程？**
   - DispatcherServlet → HandlerMapping → HandlerAdapter → Controller → ViewResolver → 渲染

2. **@Controller 和 @RestController 的区别？**
   - @RestController = @Controller + @ResponseBody，方法返回值直接序列化为 JSON

3. **拦截器和过滤器的区别？**
   - Filter 是 Servlet 规范，Interceptor 是 Spring MVC 规范；拦截器可以获取 Spring Bean

4. **如何实现全局异常处理？**
   - @RestControllerAdvice + @ExceptionHandler
