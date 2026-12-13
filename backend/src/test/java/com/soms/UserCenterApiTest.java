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
 * 个人中心测试（契约 §5：部分更新语义/改密校验链）
 *
 * <p>资料修改/改密一律用 SOMSTEST 用户，种子账号只读，保基线。</p>
 *
 * @author dev-1
 */
class UserCenterApiTest extends AbstractApiTest {

    @Test
    @DisplayName("profile GET：完整字段不含哈希；未登录 401")
    void profileGet() throws Exception {
        String token = loginToken("demo", "demo123");
        JsonNode json = getJson("/api/user/profile", token);
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals("demo", data.path("username").asText());
        assertEquals("CUSTOMER", data.path("role").asText());
        assertTrue(data.has("phone"));
        assertTrue(data.has("email"));
        assertFalse(data.has("passwordHash"));

        JsonNode noToken = getJson("/api/user/profile", null);
        assertEquals(401, noToken.path("code").asInt());
        assertEquals("登录已失效，请重新登录", noToken.path("msg").asText());
    }

    @Test
    @DisplayName("部分更新：null=不改；空串清空 phone/email；nickname 空串=不改")
    void profilePartialUpdate() throws Exception {
        registerOk("SOMSTEST_prof1", "pass123456");
        String token = loginToken("SOMSTEST_prof1", "pass123456");

        // 先置满三个字段
        JsonNode full = putJson("/api/user/profile",
                Map.of("nickname", "新昵称", "phone", "13812345678", "email", "test@example.com"), token);
        assertEquals(200, full.path("code").asInt(), full.toString());
        assertEquals("新昵称", full.path("data").path("nickname").asText());
        assertEquals("13812345678", full.path("data").path("phone").asText());
        assertEquals("test@example.com", full.path("data").path("email").asText());

        // 空串清空 phone/email；nickname 空串不改
        JsonNode cleared = putJson("/api/user/profile", Map.of("nickname", "", "phone", "", "email", ""), token);
        assertEquals(200, cleared.path("code").asInt());
        assertEquals("新昵称", cleared.path("data").path("nickname").asText(), "nickname 空串视为不修改");
        assertTrue(cleared.path("data").path("phone").isNull(), "phone 空串清空为 null");
        assertTrue(cleared.path("data").path("email").isNull(), "email 空串清空为 null");

        // 空 body：全部不改
        JsonNode noop = putJson("/api/user/profile", Map.of(), token);
        assertEquals(200, noop.path("code").asInt());
        assertEquals("新昵称", noop.path("data").path("nickname").asText());

        // 只改 nickname：phone/email 不动（保持 null）
        JsonNode nickOnly = putJson("/api/user/profile", Map.of("nickname", "再改昵称"), token);
        assertEquals("再改昵称", nickOnly.path("data").path("nickname").asText());
        assertTrue(nickOnly.path("data").path("phone").isNull());
    }

    @Test
    @DisplayName("资料校验：手机号/邮箱格式非法、昵称超长 → 400 字段消息")
    void profileValidation() throws Exception {
        registerOk("SOMSTEST_prof2", "pass123456");
        String token = loginToken("SOMSTEST_prof2", "pass123456");

        JsonNode badPhone = putJson("/api/user/profile", Map.of("phone", "12345"), token);
        assertEquals(400, badPhone.path("code").asInt());
        assertEquals("手机号格式不正确", badPhone.path("msg").asText());

        JsonNode badEmail = putJson("/api/user/profile", Map.of("email", "not-an-email"), token);
        assertEquals(400, badEmail.path("code").asInt());
        assertEquals("邮箱格式不正确", badEmail.path("msg").asText());

        JsonNode longNick = putJson("/api/user/profile", Map.of("nickname", "昵".repeat(31)), token);
        assertEquals(400, longNick.path("code").asInt());
        assertEquals("昵称不能超过30个字符", longNick.path("msg").asText());
    }

    @Test
    @DisplayName("改密成功：新密码可登录、旧密码失效（防枚举文案）")
    void passwordChangeSuccess() throws Exception {
        registerOk("SOMSTEST_pwd1", "pass123456");
        String token = loginToken("SOMSTEST_pwd1", "pass123456");
        JsonNode json = putJson("/api/user/password",
                Map.of("oldPassword", "pass123456", "newPassword", "newpass123456", "confirmPassword", "newpass123456"), token);
        assertEquals(200, json.path("code").asInt(), json.toString());

        // 新密码可登录
        assertEquals(200, postJson("/api/auth/login",
                Map.of("username", "SOMSTEST_pwd1", "password", "newpass123456"), null).path("code").asInt());
        // 旧密码失效
        JsonNode oldLogin = postJson("/api/auth/login",
                Map.of("username", "SOMSTEST_pwd1", "password", "pass123456"), null);
        assertEquals(400, oldLogin.path("code").asInt());
        assertEquals("用户名或密码错误", oldLogin.path("msg").asText());
    }

    @Test
    @DisplayName("改密校验：旧密码错误/新旧相同/confirm 不一致/首尾空白 → 400 定稿文案")
    void passwordChangeValidation() throws Exception {
        registerOk("SOMSTEST_pwd2", "pass123456");
        String token = loginToken("SOMSTEST_pwd2", "pass123456");

        JsonNode wrongOld = putJson("/api/user/password",
                Map.of("oldPassword", "wrong123456", "newPassword", "newpass123456", "confirmPassword", "newpass123456"), token);
        assertEquals(400, wrongOld.path("code").asInt());
        assertEquals("旧密码错误", wrongOld.path("msg").asText());

        JsonNode same = putJson("/api/user/password",
                Map.of("oldPassword", "pass123456", "newPassword", "pass123456", "confirmPassword", "pass123456"), token);
        assertEquals(400, same.path("code").asInt());
        assertEquals("新密码不能与旧密码相同", same.path("msg").asText());

        JsonNode mismatch = putJson("/api/user/password",
                Map.of("oldPassword", "pass123456", "newPassword", "newpass123456", "confirmPassword", "other123456"), token);
        assertEquals(400, mismatch.path("code").asInt());
        assertEquals("两次输入的密码不一致", mismatch.path("msg").asText());

        JsonNode space = putJson("/api/user/password",
                Map.of("oldPassword", "pass123456", "newPassword", " newpass123456 ", "confirmPassword", " newpass123456 "), token);
        assertEquals(400, space.path("code").asInt());
        assertEquals("新密码不能包含首尾空白", space.path("msg").asText());

        // 未登录
        JsonNode noToken = putJson("/api/user/password",
                Map.of("oldPassword", "pass123456", "newPassword", "newpass123456", "confirmPassword", "newpass123456"), null);
        assertEquals(401, noToken.path("code").asInt());
    }
}