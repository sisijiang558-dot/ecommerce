package com.example.demo;

import com.example.demo.entity.Todo;
import com.example.demo.entity.User;
import com.example.demo.mapper.TodoMapper;
import com.example.demo.mapper.UserMapper;
import com.example.demo.utils.JwtUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 接口集成测试（MockMvc + 真实 MySQL）。
 * <p>
 * 与当前实现保持一致的行为约定：
 * <ul>
 *   <li>业务异常统一走 GlobalExceptionHandler，同时设置 HTTP 状态码（400/401/403/404/500）与 body 里的 code</li>
 *   <li>JWT 带 tokenVersion，登出 / 改密会让旧 token 立即失效（拦截器每次请求比对数据库）</li>
 *   <li>待办更新是动态 SQL，只更新传入的字段</li>
 *   <li>创建待办后返回数据库中的完整记录（含 id、createdAt）</li>
 * </ul>
 *
 * 类上的 @Transactional 保证每个用例结束后回滚，不污染数据库。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class TodoApiTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserMapper userMapper;
    @Autowired private TodoMapper todoMapper;
    @Autowired private JwtUtils jwtUtils;

    // Spring Boot 4 已切到 Jackson 3（tools.jackson），容器里没有 com.fasterxml 的 ObjectMapper，
    // 这里直接 new 一个用于解析响应 JSON（仅测试使用，不影响应用的序列化）。
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private static final String RAW_PASSWORD = "123456";

    private User user1, user2;
    private String token1, token2;
    private Todo todo1;

    @BeforeEach
    void setUp() {
        // 用户名上限 10 字符，这里必须用短用户名，否则注册校验会先因长度报错
        user1 = newUser("u1_" + (System.nanoTime() % 100000), RAW_PASSWORD);
        user2 = newUser("u2_" + (System.nanoTime() % 100000), RAW_PASSWORD);

        // 用带 tokenVersion 的签法，和登录接口签发的 token 结构一致
        token1 = jwtUtils.generateToken(user1.getId(), user1.getUsername(), user1.getTokenVersion());
        token2 = jwtUtils.generateToken(user2.getId(), user2.getUsername(), user2.getTokenVersion());

        todo1 = new Todo();
        todo1.setUserId(user1.getId());
        todo1.setTitle("初始待办");
        todo1.setContent("初始内容");
        todo1.setStatus(0);
        todo1.setPriority(2);
        todo1.setDeleted(0);
        todoMapper.insert(todo1);
    }

    // ==================== 工具方法 ====================

    private User newUser(String username, String rawPassword) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(rawPassword));
        u.setNickname(username);
        u.setStatus(1);
        u.setDeleted(0);
        userMapper.insert(u);
        return u;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private long createTodo(String token, String payload) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/todos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return json(res).path("data").path("id").asLong();
    }

    // ==================== 考点 1：待办的增删改查与参数校验 ====================

    @Test
    @DisplayName("1.1 增删改查闭环：创建返回完整记录、完成后写入完成时间、删除后查不到")
    void testTodoCRUD() throws Exception {
        long id = createTodo(token1, "{\"title\":\"新待办\",\"priority\":2}");

        mockMvc.perform(get("/api/todos/" + id).header("Authorization", bearer(token1)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("新待办"));

        mockMvc.perform(put("/api/todos/" + id).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":1}"))
                .andExpect(jsonPath("$.data.status").value(1))
                .andExpect(jsonPath("$.data.finishedAt").isNotEmpty());

        mockMvc.perform(delete("/api/todos/" + id).header("Authorization", bearer(token1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 逻辑删除后按 id 查不到，返回 404
        mockMvc.perform(get("/api/todos/" + id).header("Authorization", bearer(token1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("1.2 创建待办：标题为空 / 优先级越界都返回 400")
    void testCreateTodo_InvalidParam() throws Exception {
        mockMvc.perform(post("/api/todos").header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("标题不能为空"));

        mockMvc.perform(post("/api/todos").header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\",\"priority\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // 不传 priority 时默认 2
        long id = createTodo(token1, "{\"title\":\"不传优先级\"}");
        mockMvc.perform(get("/api/todos/" + id).header("Authorization", bearer(token1)))
                .andExpect(jsonPath("$.data.priority").value(2));
    }

    @Test
    @DisplayName("1.3 修改待办：动态更新只改传入字段，不覆盖标题")
    void testUpdateTodo_PartialUpdate() throws Exception {
        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":1}"))
                .andExpect(jsonPath("$.data.title").value("初始待办"))
                .andExpect(jsonPath("$.data.content").value("初始内容"))
                .andExpect(jsonPath("$.data.priority").value(2))
                .andExpect(jsonPath("$.data.status").value(1));

        assertNotNull(todoMapper.selectById(todo1.getId()).getFinishedAt(), "标记完成应写入 finished_at");

        // 撤销完成：finished_at 应被清空
        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":0}"))
                .andExpect(jsonPath("$.data.status").value(0));

        assertNull(todoMapper.selectById(todo1.getId()).getFinishedAt(), "撤销完成应清空 finished_at");
    }

    @Test
    @DisplayName("1.4 修改待办：状态/优先级非法值、空标题都返回 400")
    void testUpdateTodo_InvalidParam() throws Exception {
        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"priority\":9}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== 考点 2：注册、登录、资料、改密 ====================

    @Test
    @DisplayName("2.1 注册 → 登录 → 查资料 → 改昵称 → 改密 → 用新密码登录")
    void testUserFlow() throws Exception {
        String uname = "flow_" + (System.nanoTime() % 100000);

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + uname + "\",\"password\":\"pwd123\"}"))
                .andExpect(jsonPath("$.code").value(200));

        String loginRes = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + uname + "\",\"password\":\"pwd123\"}"))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginRes).path("data").path("token").asText();

        // 查资料：密码不返回
        mockMvc.perform(get("/api/user/info").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value(uname))
                .andExpect(jsonPath("$.data.password").doesNotExist());

        // 改昵称
        mockMvc.perform(put("/api/user/info").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"nick-new\"}"))
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(get("/api/user/info").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.nickname").value("nick-new"));

        // 改密
        mockMvc.perform(put("/api/user/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"pwd123\",\"newPassword\":\"newpwd123\"}"))
                .andExpect(jsonPath("$.code").value(200));

        // 用新密码能登录
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + uname + "\",\"password\":\"newpwd123\"}"))
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("2.2 改密后：旧 token 立即失效")
    void testChangePassword_InvalidatesOldToken() throws Exception {
        mockMvc.perform(put("/api/user/password").header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"" + RAW_PASSWORD + "\",\"newPassword\":\"newpwd123\"}"))
                .andExpect(jsonPath("$.code").value(200));

        // token_version 已 +1，旧 token 里的版本对不上
        mockMvc.perform(get("/api/todos").header("Authorization", bearer(token1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("2.3 改密：原密码错误 / 新密码过短都返回 400")
    void testChangePassword_InvalidParam() throws Exception {
        mockMvc.perform(put("/api/user/password").header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"wrong-pwd\",\"newPassword\":\"newpwd123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(put("/api/user/password").header("Authorization", bearer(token1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"" + RAW_PASSWORD + "\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ==================== 考点 3：登录异常与未授权访问 ====================

    @Test
    @DisplayName("3.1 重复注册、密码错误、用户不存在都返回 400")
    void testAuthExceptions() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user1.getUsername() + "\",\"password\":\"123456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user1.getUsername() + "\",\"password\":\"wrong-pwd\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        // 用户不存在时不应抛 NPE / 500，与密码错误同样提示
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nosuchuser\",\"password\":\"123456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("账号或密码错误"));
    }

    @Test
    @DisplayName("3.2 未登录 / 非法 token 访问受保护接口都返回 401")
    void testAccess_WithoutToken() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        mockMvc.perform(get("/api/todos").header("Authorization", "Bearer fake.invalid.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        // 只有 "Bearer " 前缀但内容为空
        mockMvc.perform(get("/api/todos").header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    // ==================== 考点 4：越权 ====================

    @Test
    @DisplayName("4.1 操作他人待办：查 / 改 / 删都返回 403")
    void testForbidden() throws Exception {
        mockMvc.perform(get("/api/todos/" + todo1.getId()).header("Authorization", bearer(token2)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(put("/api/todos/" + todo1.getId()).header("Authorization", bearer(token2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"篡改\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(delete("/api/todos/" + todo1.getId()).header("Authorization", bearer(token2)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 列表只返回自己的数据
        mockMvc.perform(get("/api/todos").header("Authorization", bearer(token2)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    // ==================== 考点 5：登出 / token 失效 ====================

    @Test
    @DisplayName("5.1 退出登录后：旧 token 立即失效")
    void testLogout_InvalidatesToken() throws Exception {
        mockMvc.perform(post("/api/auth/logout").header("Authorization", bearer(token1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(get("/api/todos").header("Authorization", bearer(token1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));

        // 重新登录拿到的新 token 版本一致，可以继续用
        String loginRes = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user1.getUsername() + "\",\"password\":\"" + RAW_PASSWORD + "\"}"))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        String newToken = objectMapper.readTree(loginRes).path("data").path("token").asText();

        mockMvc.perform(get("/api/todos").header("Authorization", bearer(newToken)))
                .andExpect(jsonPath("$.code").value(200));
    }

    // ==================== 考点 6：数据库异常不留脏数据 ====================

    @Test
    @DisplayName("6.1 唯一约束冲突：插入失败且不留脏数据")
    void testDBFailure() throws Exception {
        long before = userMapper.selectByUsername(user1.getUsername()) == null ? 0 : 1;

        User dup = new User();
        dup.setUsername(user1.getUsername());
        dup.setPassword("abc");
        dup.setStatus(1);
        dup.setDeleted(0);

        assertThrows(Exception.class, () -> userMapper.insert(dup), "重复用户名应触发唯一约束异常");

        long after = userMapper.selectByUsername(user1.getUsername()) == null ? 0 : 1;
        assertEquals(before, after, "插入失败后不应留下脏数据");
    }
}