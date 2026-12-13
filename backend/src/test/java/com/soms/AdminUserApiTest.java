package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 后台用户管理测试（契约 §1：筛选/role 字符串映射/密码不外泄/守卫顺序全矩阵/幂等/无 DELETE）
 *
 * @author dev-1
 */
class AdminUserApiTest extends AbstractApiTest {

    @Test
    @DisplayName("列表：字段齐全 role 字符串/updatedAt，绝不回传 passwordHash")
    void listFields() throws Exception {
        JsonNode json = getJson("/api/admin/users", adminToken());
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals(1, data.path("page").asInt());
        assertEquals(10, data.path("size").asInt());
        assertTrue(data.path("total").asLong() >= 2, "种子 admin/demo 在列");
        for (JsonNode r : data.path("records")) {
            assertFalse(r.has("passwordHash"), "任何接口不回传密码哈希");
            assertTrue(r.path("role").asText().equals("CUSTOMER") || r.path("role").asText().equals("ADMIN"));
            assertTrue(r.has("updatedAt"));
            assertTrue(r.has("phone"));
            assertTrue(r.has("email"));
        }
    }

    @Test
    @DisplayName("keyword：username OR nickname 模糊；CR-07 通配符字面转义；超 20 → 400")
    void keywordFilter() throws Exception {
        String admin = adminToken();
        Long userId = insertTestUser("SOMSTEST_kwuser");
        userMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId).set(User::getNickname, "独特昵称甲"));

        JsonNode byName = getJson("/api/admin/users?keyword=SOMSTEST_kw", admin).path("data");
        assertEquals(1, byName.path("total").asLong());
        JsonNode byNick = getJson("/api/admin/users?keyword=独特昵称", admin).path("data");
        assertEquals(1, byNick.path("total").asLong(), "nickname 分支命中（OR）");

        // % 字面转义（MockMvc 不解码 URL 百分号，用 .param 直传原值）：种子与测试用户名/昵称均无字面 %
        JsonNode pct = performJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/admin/users").param("keyword", "%")
                .header("Authorization", "Bearer " + admin)).path("data");
        assertEquals(0, pct.path("total").asLong(), "% 按字面匹配不得全表");

        JsonNode tooLong = getJson("/api/admin/users?keyword=" + "关".repeat(21), admin);
        assertEquals(400, tooLong.path("code").asInt());
        assertEquals("搜索关键词不能超过20个字符", tooLong.path("msg").asText());
    }

    @Test
    @DisplayName("role 字符串筛选：ADMIN/CUSTOMER 映射 DB；非法 → 400「角色值非法」")
    void roleFilter() throws Exception {
        String admin = adminToken();
        JsonNode admins = getJson("/api/admin/users?role=ADMIN", admin).path("data");
        assertTrue(admins.path("total").asLong() >= 1);
        for (JsonNode r : admins.path("records")) {
            assertEquals("ADMIN", r.path("role").asText());
        }
        JsonNode customers = getJson("/api/admin/users?role=CUSTOMER&size=50", admin).path("data");
        for (JsonNode r : customers.path("records")) {
            assertEquals("CUSTOMER", r.path("role").asText());
        }
        JsonNode bad = getJson("/api/admin/users?role=BOSS", admin);
        assertEquals(400, bad.path("code").asInt());
        assertEquals("角色值非法", bad.path("msg").asText());
    }

    @Test
    @DisplayName("status 筛选与非法值；分页边界")
    void statusFilterAndBounds() throws Exception {
        String admin = adminToken();
        Long userId = insertTestUser("SOMSTEST_stuser");
        userMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId).set(User::getStatus, 0));
        JsonNode disabled = getJson("/api/admin/users?status=0", admin).path("data");
        assertTrue(disabled.path("total").asLong() >= 1);
        for (JsonNode r : disabled.path("records")) {
            assertEquals(0, r.path("status").asInt());
        }
        JsonNode bad = getJson("/api/admin/users?status=2", admin);
        assertEquals(400, bad.path("code").asInt());
        assertEquals("状态值非法", bad.path("msg").asText());
        assertEquals(400, getJson("/api/admin/users?page=0", admin).path("code").asInt());
        assertEquals(400, getJson("/api/admin/users?size=51", admin).path("code").asInt());
    }

    @Test
    @DisplayName("禁用/启用闭环：禁用后登录 403 文案，启用恢复；同状态幂等 200")
    void disableEnableFlow() throws Exception {
        String admin = adminToken();
        registerOk("SOMSTEST_flow1", "pass123456");
        Long userId = userMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, "SOMSTEST_flow1")).getId();

        assertEquals(200, putJson("/api/admin/users/" + userId + "/status", Map.of("status", 0), admin).path("code").asInt());
        JsonNode loginDisabled = postJson("/api/auth/login", Map.of("username", "SOMSTEST_flow1", "password", "pass123456"), null);
        assertEquals(403, loginDisabled.path("code").asInt());
        assertEquals("账号已被禁用，请联系管理员", loginDisabled.path("msg").asText());
        // 幂等：再次禁用同状态 200
        assertEquals(200, putJson("/api/admin/users/" + userId + "/status", Map.of("status", 0), admin).path("code").asInt());

        assertEquals(200, putJson("/api/admin/users/" + userId + "/status", Map.of("status", 1), admin).path("code").asInt());
        assertEquals(200, postJson("/api/auth/login", Map.of("username", "SOMSTEST_flow1", "password", "pass123456"), null)
                .path("code").asInt(), "启用后恢复登录");
        assertEquals(200, putJson("/api/admin/users/" + userId + "/status", Map.of("status", 1), admin).path("code").asInt(), "启用幂等");
    }

    @Test
    @DisplayName("管理员守卫：自身/他人管理员禁用与启用均 400「管理员账号不可禁用」")
    void adminTargetGuard() throws Exception {
        String admin = adminToken();
        // 自身（admin 种子 id=1）
        JsonNode selfDisable = putJson("/api/admin/users/1/status", Map.of("status", 0), admin);
        assertEquals(400, selfDisable.path("code").asInt());
        assertEquals("管理员账号不可禁用", selfDisable.path("msg").asText());
        JsonNode selfEnable = putJson("/api/admin/users/1/status", Map.of("status", 1), admin);
        assertEquals(400, selfEnable.path("code").asInt(), "启用管理员同样拒绝");
        assertEquals("管理员账号不可禁用", selfEnable.path("msg").asText());

        // 他人管理员（SOMSTEST 造 role=1）
        Long otherAdmin = insertTestUser("SOMSTEST_adm9");
        userMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<User>lambdaUpdate()
                .eq(User::getId, otherAdmin).set(User::getRole, 1));
        assertEquals(400, putJson("/api/admin/users/" + otherAdmin + "/status", Map.of("status", 0), admin).path("code").asInt());
        assertEquals(400, putJson("/api/admin/users/" + otherAdmin + "/status", Map.of("status", 1), admin).path("code").asInt());
        // 管理员状态恒 1 未被改动
        assertEquals(1, userMapper.selectById(otherAdmin).getStatus());
        assertEquals(1, userMapper.selectById(1).getStatus());
    }

    @Test
    @DisplayName("守卫顺序：id 非法 400「用户ID非法」/不存在 404「用户不存在」/status 非法 400")
    void guardOrder() throws Exception {
        String admin = adminToken();
        JsonNode zero = putJson("/api/admin/users/0/status", Map.of("status", 0), admin);
        assertEquals(400, zero.path("code").asInt());
        assertEquals("用户ID非法", zero.path("msg").asText());
        JsonNode abc = putJson("/api/admin/users/abc/status", Map.of("status", 0), admin);
        assertEquals(400, abc.path("code").asInt());
        assertEquals("用户ID非法", abc.path("msg").asText());
        JsonNode missing = putJson("/api/admin/users/999999/status", Map.of("status", 0), admin);
        assertEquals(404, missing.path("code").asInt());
        assertEquals("用户不存在", missing.path("msg").asText());
        Long userId = insertTestUser("SOMSTEST_guard1");
        JsonNode badStatus = putJson("/api/admin/users/" + userId + "/status", Map.of("status", 2), admin);
        assertEquals(400, badStatus.path("code").asInt());
        assertEquals("状态值非法", badStatus.path("msg").asText());
    }

    @Test
    @DisplayName("权限：顾客 403「无管理员权限」；未登录 401")
    void permission() throws Exception {
        String customer = loginToken("demo", "demo123");
        JsonNode forbidden = getJson("/api/admin/users", customer);
        assertEquals(403, forbidden.path("code").asInt());
        assertEquals("无管理员权限", forbidden.path("msg").asText());
        assertEquals(403, putJson("/api/admin/users/2/status", Map.of("status", 0), customer).path("code").asInt());
        assertEquals(401, getJson("/api/admin/users", null).path("code").asInt());
    }
}