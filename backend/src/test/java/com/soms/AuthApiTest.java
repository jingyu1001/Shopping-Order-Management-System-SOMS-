package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 认证模块测试（契约 §1：注册校验/查重/登录防枚举/禁用/me）
 *
 * @author dev-1
 */
class AuthApiTest extends AbstractApiTest {

    @Test
    @DisplayName("注册成功：返回 userId/username，不发 token")
    void registerSuccess() throws Exception {
        JsonNode json = postJson("/api/auth/register", Map.of(
                "username", "SOMSTEST_reg1", "password", "pass123456",
                "confirmPassword", "pass123456", "nickname", "注册测试"), null);
        assertEquals(200, json.path("code").asInt(), json.toString());
        assertTrue(json.path("data").path("userId").asLong() > 0);
        assertEquals("SOMSTEST_reg1", json.path("data").path("username").asText());
        assertFalse(json.path("data").has("token"), "注册成功不应发 token");
    }

    @Test
    @DisplayName("注册：用户名过短/非法字符 → 400 定稿文案")
    void registerUsernameInvalid() throws Exception {
        JsonNode shortName = postJson("/api/auth/register", Map.of(
                "username", "ab", "password", "pass123456", "confirmPassword", "pass123456"), null);
        assertEquals(400, shortName.path("code").asInt());
        assertEquals("用户名须为4~20位字母、数字或下划线", shortName.path("msg").asText());

        JsonNode hyphen = postJson("/api/auth/register", Map.of(
                "username", "SOMSTEST-bad", "password", "pass123456", "confirmPassword", "pass123456"), null);
        assertEquals(400, hyphen.path("code").asInt());
        assertEquals("用户名须为4~20位字母、数字或下划线", hyphen.path("msg").asText());
    }

    @Test
    @DisplayName("注册：密码过短 → 400；首尾空白 → 400")
    void registerPasswordInvalid() throws Exception {
        JsonNode shortPwd = postJson("/api/auth/register", Map.of(
                "username", "SOMSTEST_reg2", "password", "123", "confirmPassword", "123"), null);
        assertEquals(400, shortPwd.path("code").asInt());
        assertEquals("密码须为6~20位", shortPwd.path("msg").asText());

        JsonNode spacePwd = postJson("/api/auth/register", Map.of(
                "username", "SOMSTEST_reg3", "password", " pass123456 ", "confirmPassword", " pass123456 "), null);
        assertEquals(400, spacePwd.path("code").asInt());
        assertEquals("密码不能包含首尾空白", spacePwd.path("msg").asText());
    }

    @Test
    @DisplayName("注册：两次密码不一致 → 400")
    void registerConfirmMismatch() throws Exception {
        JsonNode json = postJson("/api/auth/register", Map.of(
                "username", "SOMSTEST_reg4", "password", "pass123456", "confirmPassword", "pass654321"), null);
        assertEquals(400, json.path("code").asInt());
        assertEquals("两次输入的密码不一致", json.path("msg").asText());
    }

    @Test
    @DisplayName("注册：重复用户名 → 400「用户名已被注册」")
    void registerDuplicate() throws Exception {
        JsonNode json = postJson("/api/auth/register", Map.of(
                "username", "admin", "password", "pass123456", "confirmPassword", "pass123456"), null);
        assertEquals(400, json.path("code").asInt());
        assertEquals("用户名已被注册", json.path("msg").asText());
    }

    @Test
    @DisplayName("注册：昵称缺省取 username")
    void registerNicknameDefault() throws Exception {
        registerOk("SOMSTEST_reg5", "pass123456");
        JsonNode login = postJson("/api/auth/login", Map.of(
                "username", "SOMSTEST_reg5", "password", "pass123456"), null);
        assertEquals("SOMSTEST_reg5", login.path("data").path("user").path("nickname").asText());
    }

    @Test
    @DisplayName("登录：admin → role=ADMIN，token/expiresIn=86400/user 摘要")
    void loginAdminSuccess() throws Exception {
        JsonNode json = postJson("/api/auth/login", Map.of("username", "admin", "password", "admin123"), null);
        assertEquals(200, json.path("code").asInt(), json.toString());
        assertFalse(json.path("data").path("token").asText().isEmpty());
        assertEquals(86400, json.path("data").path("expiresIn").asLong());
        JsonNode user = json.path("data").path("user");
        assertEquals("admin", user.path("username").asText());
        assertEquals("ADMIN", user.path("role").asText());
        assertTrue(user.path("userId").asLong() > 0);
        assertFalse(user.has("passwordHash"), "绝不外泄密码哈希");
    }

    @Test
    @DisplayName("登录：demo → role=CUSTOMER")
    void loginDemoSuccess() throws Exception {
        JsonNode json = postJson("/api/auth/login", Map.of("username", "demo", "password", "demo123"), null);
        assertEquals(200, json.path("code").asInt());
        assertEquals("CUSTOMER", json.path("data").path("user").path("role").asText());
    }

    @Test
    @DisplayName("登录防枚举：密码错误与用户不存在同文案「用户名或密码错误」")
    void loginAntiEnumeration() throws Exception {
        JsonNode wrongPwd = postJson("/api/auth/login", Map.of("username", "demo", "password", "wrong123456"), null);
        assertEquals(400, wrongPwd.path("code").asInt());
        assertEquals("用户名或密码错误", wrongPwd.path("msg").asText());

        JsonNode noUser = postJson("/api/auth/login", Map.of("username", "SOMSTEST_nouser", "password", "wrong123456"), null);
        assertEquals(400, noUser.path("code").asInt());
        assertEquals("用户名或密码错误", noUser.path("msg").asText(), "防枚举：与密码错误同文案");
    }

    @Test
    @DisplayName("登录：禁用账号（密码校验通过后）→ 403 定稿文案")
    void loginDisabled() throws Exception {
        registerOk("SOMSTEST_dis1", "pass123456");
        disableUser("SOMSTEST_dis1");
        JsonNode json = postJson("/api/auth/login", Map.of("username", "SOMSTEST_dis1", "password", "pass123456"), null);
        assertEquals(403, json.path("code").asInt());
        assertEquals("账号已被禁用，请联系管理员", json.path("msg").asText());
    }

    @Test
    @DisplayName("me：带 token 返回完整资料；无 token → 401 定稿文案")
    void meWithAndWithoutToken() throws Exception {
        String token = loginToken("demo", "demo123");
        JsonNode me = getJson("/api/auth/me", token);
        assertEquals(200, me.path("code").asInt());
        JsonNode data = me.path("data");
        assertEquals("demo", data.path("username").asText());
        assertEquals("CUSTOMER", data.path("role").asText());
        assertTrue(data.has("phone"), "phone 字段须存在（可 null）");
        assertTrue(data.has("email"), "email 字段须存在（可 null）");
        assertFalse(data.path("createdAt").asText().isEmpty());
        assertFalse(data.has("passwordHash"));

        JsonNode noToken = getJson("/api/auth/me", null);
        assertEquals(401, noToken.path("code").asInt());
        assertEquals("登录已失效，请重新登录", noToken.path("msg").asText());
    }

    @Test
    @DisplayName("注册：昵称超长 → 400")
    void registerNicknameTooLong() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("username", "SOMSTEST_reg6");
        body.put("password", "pass123456");
        body.put("confirmPassword", "pass123456");
        body.put("nickname", "昵".repeat(31));
        JsonNode json = postJson("/api/auth/register", body, null);
        assertEquals(400, json.path("code").asInt());
        assertEquals("昵称不能超过30个字符", json.path("msg").asText());
    }
}