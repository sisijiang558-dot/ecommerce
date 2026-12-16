# 待办事项管理系统（Spring Boot 4 + MyBatis + MySQL）

一个基于 **Spring Boot 4 + MyBatis + MySQL** 的待办事项（Todo）后端，附带原生 HTML/JS 前端页面。
提供注册/登录（JWT 鉴权）、个人资料与密码修改、待办的增删改查，并按用户做数据隔离。

- 前端入口：<http://localhost:8080/login.html>
- 接口调试：Apifox 集合见 [`docs/ecommerce.apifox.json`](docs/ecommerce.apifox.json)

---

## 目录

- [技术栈](#技术栈)
- [功能特性](#功能特性)
- [目录结构](#目录结构)
- [快速开始](#快速开始)
  - [1. 环境要求](#1-环境要求)
  - [2. 初始化数据库](#2-初始化数据库)
  - [3. 设置环境变量](#3-设置环境变量)
  - [4. 启动应用](#4-启动应用)
  - [5. 验证启动](#5-验证启动)
- [配置说明](#配置说明)
- [接口文档](#接口文档)
- [接口调试](#接口调试)
- [数据库设计](#数据库设计)
- [关键实现](#关键实现)
- [测试](#测试)
- [已知问题](#已知问题)

---

## 技术栈

| 分类 | 技术 | 版本 |
| --- | --- | --- |
| 语言 | Java | 21 |
| 框架 | Spring Boot | 4.0.10 |
| Web | Spring MVC / Tomcat | 4.0.10 / 11.x |
| ORM | MyBatis Spring Boot Starter | 4.0.1 |
| 数据库 | MySQL | 8.0 |
| 连接池 | HikariCP | 随 Spring Boot |
| 鉴权 | JWT（jjwt） | 0.12.3 |
| 密码加密 | Spring Security Crypto（BCrypt） | 随 Spring Boot |
| 工具 | Lombok、DevTools、Actuator | — |
| 构建 | Maven（含 Wrapper） | 3.9+ |

---

## 功能特性

- **用户模块**：注册、登录、退出、查询/修改个人资料、修改密码
- **鉴权**：登录签发 JWT（带 `tokenVersion`），后续请求通过 `Authorization: Bearer <token>` 访问；拦截器统一校验签名、账号状态与版本号，并注入 `userId`
- **token 即时失效**：退出登录或修改密码会让 `token_version` +1，token会立刻失效
- **待办模块**：新增、列表、详情、修改、删除（逻辑删除）
- **数据隔离**：待办归属用户，访问他人数据返回 403
- **状态流转**：标记完成时自动写入 `finished_at`，撤销完成时清空
- **统一响应**：所有接口返回 `{ code, message, data }`
- **统一异常处理**：参数错误 / 未登录 / 越权 / 不存在 / 服务端异常集中转换
- **前端页面**：`login.html` + `index.html`，原生 JS + `fetch` + `localStorage` 保存 token
- **健康检查**：`/actuator/health`；数据库连通性自检 `/api/db/ping`

---

## 目录结构

```
ecommerce-backend/
├── README.md
├── docs/
│   └── ecommerce.apifox.json               # Apifox 接口集合，可直接导入
└── demo/                                   # Spring Boot 后端模块
    ├── pom.xml
    ├── mvnw / mvnw.cmd                     # Maven Wrapper
    └── src/
        ├── main/
        │   ├── java/com/example/demo/
        │   │   ├── DemoApplication.java    # 启动类
        │   │   ├── common/                 # Result、GlobalExceptionHandler、Forbidden/NotFoundException
        │   │   ├── config/                 # WebConfig：拦截器注册、跨域
        │   │   ├── controller/             # Auth / User / Todo
        │   │   ├── db/                     # DbPingController：数据库自检
        │   │   ├── dto/                    # LoginRequest
        │   │   ├── entity/                 # User、Todo
        │   │   ├── interceptor/            # AuthInterceptor：JWT 校验
        │   │   ├── mapper/                 # UserMapper、TodoMapper
        │   │   ├── service/                # 接口 + impl 实现
        │   │   └── utils/                  # JwtUtils
        │   └── resources/
        │       ├── application.yml         # 数据源、MyBatis、JWT 配置
        │       ├── db/schema.sql           # 建表脚本
        │       ├── mapper/                 # UserMapper.xml、TodoMapper.xml
        │       └── static/                 # login.html、index.html
        └── test/java/com/example/demo/
            ├── DemoApplicationTests.java   # 上下文加载
            └── TodoApiTests.java           # 接口集成测试（MockMvc）
```

---

## 快速开始

### 1. 环境要求

| 依赖 | 版本 | 校验命令 |
| --- | --- | --- |
| JDK | 21+ | `java -version` |
| MySQL | 8.0+ | `mysql --version` |
| Maven | 3.9+（可用自带 Wrapper） | `mvn -v` |

### 2. 初始化数据库

创建数据库与表（脚本可重复执行，使用 `IF NOT EXISTS`）：
```bash
mysql -u root -p --default-character-set=utf8mb4 < demo/src/main/resources/db/schema.sql
```
脚本会创建：
-如果没有库的话，会自动创建数据库。
- 数据库 `ecommerce`（utf8mb4）
- 表 `user`、`todo`（含索引与外键）

### 3. 设置环境变量

数据库账号密码通过环境变量注入

**Windows PowerShell**（在启动应用的同一个窗口执行）：

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的数据库密码"
```

**macOS / Linux**：

```bash
export DB_USERNAME=root
export DB_PASSWORD=你的数据库密码
```

**IntelliJ IDEA / VS Code**：在运行配置（Run Configuration）的 *Environment variables* 里加上同名的两项，IDE 启动时自动生效。

| 变量 | 是否必填 | 说明 |
| --- | --- | --- |
| `DB_USERNAME` | 否 | 数据库用户名，未设置时默认 `root` |
| `DB_PASSWORD` | **必填** | 数据库密码。`application.yml` 中只留了空占位，不设置该变量应用无法连接数据库 |

### 4. 启动应用

```bash
cd demo
```

**Windows PowerShell**：

```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux**：

```bash
./mvnw spring-boot:run
```

**已有本机 Maven**（Windows / Linux 通用）：

```bash
mvn spring-boot:run
```

**打包后运行**：

```bash
mvn clean package -DskipTests
java -jar target/demo-0.0.1-SNAPSHOT.jar
```

启动成功的日志末尾会出现类似输出：

```
Tomcat started on port 8080 (http) with context path '/'
Started DemoApplication in 4.845 seconds
```

按 `Ctrl + C` 停止。

### 5. 验证启动

| 地址 | 期望结果 |
| --- | --- |
| <http://localhost:8080/login.html> | 打开登录 / 注册页面 |
| <http://localhost:8080/actuator/health> | 返回 `{"status":"UP"}` |
| <http://localhost:8080/api/db/ping> | 未带 token 返回 401；带上 token 返回数据库版本（见[接口调试](#接口调试)） |

---

## 配置说明

配置位于 `demo/src/main/resources/application.yml`：

| 配置项 | 值 | 说明 |
| --- | --- | --- |
| `server.port` | `8080` | HTTP 端口 |
| `spring.datasource.url` | `jdbc:mysql://127.0.0.1:3306/ecommerce?...` | 数据源地址 |
| `spring.datasource.username` | `${DB_USERNAME:root}` | 环境变量优先 |
| `spring.datasource.password` | `${DB_PASSWORD:}` | 由环境变量注入，仓库中不含密码 |
| `spring.datasource.hikari.*` | 池大小 5~20 | 连接池参数 |
| `mybatis.mapper-locations` | `classpath*:mapper/**/*.xml` | XML 映射位置 |
| `mybatis.type-aliases-package` | `com.example.demo.entity` | 实体别名包 |
| `mybatis.configuration.map-underscore-to-camel-case` | `true` | 下划线转驼峰 |
| `jwt.secret` | 开发默认值 | HMAC 签名密钥，**上线必须更换** |
| `jwt.expiration` | `86400000` | token 有效期（毫秒，24 小时） |

---

## 接口文档

### 通用约定

- 请求/响应均为 `application/json;charset=UTF-8`
- 统一响应结构：

```json
{ "code": 200, "message": "操作成功", "data": {} }
```

| `code` | 含义 |
| --- | --- |
| 200 | 成功 |
| 400 | 参数错误 / 业务校验失败 |
| 401 | 未登录、token 无效/过期/已失效（登出或改密）、账号被禁用 |
| 403 | 越权访问（操作他人数据） |
| 404 | 资源不存在或已删除 |
| 500 | 服务端异常 |

- 鉴权：除 `/api/auth/login`、`/api/auth/register` 外，所有 `/api/**` 接口都必须携带请求头：

```
Authorization: Bearer <token>
```

- **HTTP 状态码与 body 里的 `code` 一致**：业务异常由 `GlobalExceptionHandler` 同时设置两者，例如参数错误返回 HTTP 400 + `{"code":400,...}`。

### 接口总览

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 否 | 注册 |
| POST | `/api/auth/login` | 否 | 登录，返回 JWT |
| POST | `/api/auth/logout` | 是 | 退出登录：`token_version` +1，旧 token 立即失效 |
| GET | `/api/user/info` | 是 | 获取当前用户信息 |
| PUT | `/api/user/info` | 是 | 修改昵称 |
| PUT | `/api/user/password` | 是 | 修改密码 |
| POST | `/api/todos` | 是 | 创建待办 |
| GET | `/api/todos` | 是 | 待办列表 |
| GET | `/api/todos/{id}` | 是 | 待办详情 |
| PUT | `/api/todos/{id}` | 是 | 修改待办 / 改状态 |
| DELETE | `/api/todos/{id}` | 是 | 删除待办（逻辑删除） |
| GET | `/api/db/ping` | 是 | 数据库连通性自检 |

### 认证接口

**注册** `POST /api/auth/register`

```json
{ "username": "demo", "password": "123456" }
```
规则：用户名非空且 ≤ 10 字符；密码 6~19 位；用户名不可重复。密码 BCrypt 加密入库，`nickname` 默认等于用户名。
**登录** `POST /api/auth/login`
```json
{ "username": "demo", "password": "123456" }
```
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "token": "eyJhbGciOiJIUzM4NCJ9...",
    "username": "demo",
    "nickname": "demo"
  }
}
```

登录成功会刷新 `last_login_at`；账号被禁用时返回 401。返回的 token 里带有 `tokenVersion`，与数据库中的 `token_version` 一致，登出或改密后该值变化，旧 token 随即失效。

### 用户接口

```json
// PUT /api/user/info  —— 只传需要改的字段
{ "nickname": "新昵称" }

// PUT /api/user/password
{ "oldPassword": "旧密码", "newPassword": "新密码" }
```

`GET /api/user/info` 返回的 `password` 恒为 `null`，不会泄露密码。

### 待办接口

```json
// POST /api/todos
{ "title": "写周报", "content": "本周进展", "priority": 2, "dueDate": "2026-12-20 18:00:00" }
```

创建成功返回**数据库中的完整记录**（含自增 `id`、`createdAt` 等）：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "id": 45,
    "userId": 7,
    "title": "写周报",
    "content": "本周进展",
    "status": 0,
    "priority": 2,
    "dueDate": "2026-12-20 18:00:00",
    "createdAt": "2026-12-15 22:10:03"
  }
}
```

```json
// PUT /api/todos/{id}  —— 标记完成
{ "status": 1 }
```

业务规则：

- `title` 必填（会自动去掉首尾空白后判空）
- 新建时 `status=0`、`deleted=0`；`priority` 未传默认 `2`，取值只能是 1/2/3
- 更新是**动态 SQL**：只更新请求里出现的字段，没传的字段（标题、内容、截止时间等）保持原值
- `status` 由 0 → 1 时自动写入 `finished_at`，改回 0 时清空
- 只能操作自己的待办，越权返回 403
- 删除是逻辑删除（`deleted=1`），之后查询返回 404

### 自检接口

`GET /api/db/ping`（需要 token）返回：

```json
{ "connected": true, "version": "8.0.46", "database": "ecommerce", "serverTime": "2026-12-15 22:10:03" }
```

---

## 接口调试

### 方式一：Apifox（推荐）

项目已导出接口集合 [`docs/ecommerce.apifox.json`](docs/ecommerce.apifox.json)，包含全部 11 个接口。

1. 打开 Apifox → **导入数据** → 选择该 JSON 文件，导入到新建项目。
2. 新建**环境**（如「本地」），添加环境变量：

   | 变量名 | 值 |
   | --- | --- |
   | `baseUrl` | `http://localhost:8080` |
   | `token` | 先留空，登录后填 |

3. 在项目的**目录设置 → Auth/Header** 里加一条公共请求头：

   ```
   Authorization: Bearer {{token}}
   ```

   也可以只在需要鉴权的接口上单独加。

4. 调试顺序：

   ```
   ① 调「注册」→ ② 调「登录」→ 复制返回的 data.token → ③ 粘贴到环境变量 token
   → ④ 之后所有接口直接发送即可
   ```

   `token` 有效期 24 小时，过期后重新登录再更新一次。

### 方式二：curl

```bash
# 1) 注册
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"123456"}'

# 2) 登录，拿 token
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"123456"}'

# 3) 带上 token 调用受保护接口
curl http://localhost:8080/api/todos -H "Authorization: Bearer <粘贴上一步的 token>"

# 4) 创建一条待办
curl -X POST http://localhost:8080/api/todos \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"title":"调试一下","priority":1}'

# 5) 自检数据库连接
curl http://localhost:8080/api/db/ping -H "Authorization: Bearer <token>"
```

> PowerShell 里 `curl` 是 `Invoke-WebRequest` 的别名，请改用 `curl.exe`，否则参数不兼容。

### 方式三：浏览器页面

直接用页面走完整流程，最接近真实使用：

1. 打开 <http://localhost:8080/login.html>，注册一个账号再登录；
2. 自动跳转 <http://localhost:8080/index.html>，可增删改查待办、改昵称、改密码；
3. 页面把 token 存在 `localStorage`，请求头自动带上；token 失效会弹提示并跳回登录页。

### 调试常见问题

| 现象 | 原因 |
| --- | --- |
| 401「未登录或缺少凭证」 | 没带 `Authorization` 头，或没写 `Bearer ` 前缀 |
| 401「登录已过期，请重新登录」 | token 超过 24 小时，或 `jwt.secret` 被改过导致签名校验失败 |
| 401「登录已失效，请重新登录」 | 已经登出或改过密码，`token_version` 已变化，需要重新登录 |
| 401「账号已被禁用」 | 数据库里该用户 `status != 1` |
| 401「账号不存在或已注销」 | token 里的 userId 在库里查不到（用户被删或逻辑删除） |
| 403「无权访问该数据」 | 用别人的 token 操作了不属于自己的待办 |
| 404「待办不存在或已删除」 | id 不对，或这条已被逻辑删除 |
| 500「系统内部错误，请稍后再试」 | 服务端异常，具体堆栈看控制台日志；常见原因是 `DB_PASSWORD` 没设或设错 |

---

## 数据库设计

数据库 `ecommerce`，字符集 `utf8mb4`，引擎 InnoDB。

### user 表

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | bigint unsigned | 主键，自增 |
| `username` | varchar(50) | 登录名，唯一 |
| `password` | varchar(100) | BCrypt 哈希 |
| `nickname` | varchar(50) | 昵称 |
| `avatar` | varchar(255) | 头像地址 |
| `status` | tinyint | 1 启用 / 0 禁用 |
| `token_version` | int | Token 版本号，登出 / 改密时 +1，用于让旧 token 失效 |
| `last_login_at` | datetime | 最后登录时间 |
| `created_at` / `updated_at` | datetime | 创建 / 更新时间 |
| `deleted` | tinyint | 逻辑删除标记 |

索引：`uk_user_username`、`idx_user_status`

### todo 表

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | bigint unsigned | 主键，自增 |
| `user_id` | bigint unsigned | 所属用户，外键 → `user.id` |
| `title` | varchar(120) | 标题 |
| `content` | text | 内容 |
| `status` | tinyint | 0 待办 / 1 已完成 |
| `priority` | tinyint | 1 高 / 2 中 / 3 低 |
| `due_date` | datetime | 截止时间 |
| `finished_at` | datetime | 完成时间 |
| `created_at` / `updated_at` | datetime | 创建 / 更新时间 |
| `deleted` | tinyint | 逻辑删除标记 |

索引：`idx_todo_user_status(user_id, status)`、`idx_todo_due_date(due_date)`，外键 `fk_todo_user`

**设计要点**：查询统一带 `deleted = 0`；时间字段由数据库维护；`token_version` 由数据库自增维护，登录时随 token 一起签发。`schema.sql` 末尾的增量迁移通过 `information_schema` 判断列是否已存在，因此脚本可以重复执行。

---

## 关键实现

### 请求处理链路

```
HTTP 请求
  → AuthInterceptor.preHandle      校验签名 → 查库确认账号存在、未被禁用、tokenVersion 一致
  → Controller                     取 request.getAttribute("userId")
  → Service                        业务校验（参数、权限、状态流转）
  → Mapper                         MyBatis XML 执行 SQL
  → Result 统一包装返回
        ↑ 异常时由 GlobalExceptionHandler 转换为对应 HTTP 状态 + code
```

拦截器作用于 `/api/**`，放行 `/api/auth/login`、`/api/auth/register`，并放行 `OPTIONS` 预检请求。

### 异常映射

| 异常 | HTTP / code | 场景 |
| --- | --- | --- |
| `IllegalArgumentException` | 400 | 参数校验失败、密码错误 |
| `HttpMessageNotReadableException` | 400 | 请求体不是合法 JSON |
| `MethodArgumentTypeMismatchException` | 400 | 路径参数类型不对，如 `/api/todos/abc` |
| `SecurityException` | 401 | 账号被禁用 |
| `ForbiddenException` | 403 | 越权访问他人数据 |
| `NotFoundException` | 404 | 资源不存在或已逻辑删除 |
| `RuntimeException` / `Exception` | 500 | 兜底，记录日志但只返回统一文案，不暴露内部信息 |

### JWT 与 token 失效

- **签发**：`JwtUtils.generateToken(userId, username, tokenVersion)`，`sub` 存 userId，`username` 与 `tokenVersion` 放 claim
- **校验**：拦截器先验签名，再按 `userId` 查库，确认账号存在、`status = 1`，且 token 里的 `tokenVersion` 与数据库一致
- **失效**：`/api/auth/logout` 与 `/api/user/password` 都会执行 `token_version + 1`，旧 token 因版本不匹配立即被拒
- **过期**：解析异常统一返回 401，前端清除本地 token 并跳转登录页

---

## 测试

```bash
cd demo
mvn clean test
```

- `DemoApplicationTests`：上下文加载
- `TodoApiTests`：`MockMvc` + 真实 MySQL 的集成测试，12 个用例覆盖：待办增删改查、动态更新只改传入字段、状态与优先级校验、注册登录闭环、改昵称、改密后旧 token 失效、登出后旧 token 失效、重复注册、用户不存在、未登录 / 非法 token、越权、唯一约束回滚

> 测试直连 `application.yml` 配置的数据库，运行前需保证 MySQL 已启动、库表已初始化。首次运行建议带 `clean`，避免旧构建产物残留。

---

## 已知问题

1. **`jwt.secret` 是示例值**：`application.yml` 里的签名密钥为占位串，上线前必须替换为足够随机的 256 位以上密钥。
2. **CORS 全开**：允许任意来源且 `allowCredentials(true)`，只适合本地开发，生产需收紧到具体域名。
3. **每个请求都会查一次库**：拦截器为了校验 token 版本与账号状态，会对每个 `/api/**` 请求执行一次 `selectById`。这样做能保证登出/改密即时生效，但高并发下建议加缓存，或改成只查 `id / status / token_version` 的轻量查询。

---

<sub>本文档依据仓库当前代码整理；接口、表结构或配置调整后请同步更新。</sub>