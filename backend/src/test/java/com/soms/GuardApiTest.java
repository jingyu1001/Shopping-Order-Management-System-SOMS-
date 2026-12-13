package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import javax.crypto.SecretKey;
import java.security.SecureRandom;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 认证守卫测试（契约 §0：白名单/401/403/伪造/过期）
 *
 * @author dev-1
 */
class GuardApiTest extends AbstractApiTest {

    /** 用当前密钥构造已过期 token（测试专用） */
    private String expiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.getSecret()));
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject("2").claim("username", "demo").claim("role", "CUSTOMER")
                .issuedAt(new Date(now - 172_800_000L))
                .expiration(new Date(now - 86_400_000L))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 用另一把随机密钥伪造 token（测试专用） */
    private String forgedToken() {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        SecretKey otherKey = Keys.hmacShaKeyFor(random);
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject("1").claim("username", "admin").claim("role", "ADMIN")
                .issuedAt(new Date(now))
                .expiration(new Date(now + 86_400_000L))
                .signWith(otherKey, Jwts.SIG.HS256)
                .compact();
    }

    @Test
    @DisplayName("白名单：health/db-check/categories/products 无 token 可访问")
    void whitelistAccessible() throws Exception {
        assertEquals(200, getJson("/api/health", null).path("code").asInt());
        assertEquals(200, getJson("/api/db-check", null).path("code").asInt());
        assertEquals(200, getJson("/api/categories", null).path("code").asInt());
        assertEquals(200, getJson("/api/products", null).path("code").asInt());
        assertEquals(200, getJson("/api/products/1", null).path("code").asInt());
    }

    @Test
    @DisplayName("未登录访问受保护接口 → 401 定稿文案")
    void noToken401() throws Exception {
        JsonNode json = getJson("/api/user/profile", null);
        assertEquals(401, json.path("code").asInt());
        assertEquals("登录已失效，请重新登录", json.path("msg").asText());
    }

    @Test
    @DisplayName("顾客 token 访问 /api/admin/** → 403「无管理员权限」")
    void customerAdmin403() throws Exception {
        String token = loginToken("demo", "demo123");
        JsonNode categories = getJson("/api/admin/categories", token);
        assertEquals(403, categories.path("code").asInt());
        assertEquals("无管理员权限", categories.path("msg").asText());

        JsonNode products = getJson("/api/admin/products", token);
        assertEquals(403, products.path("code").asInt());
        assertEquals("无管理员权限", products.path("msg").asText());
    }

    @Test
    @DisplayName("伪造/过期/垃圾 token → 401 同文案")
    void invalidTokens401() throws Exception {
        JsonNode forged = getJson("/api/auth/me", forgedToken());
        assertEquals(401, forged.path("code").asInt());
        assertEquals("登录已失效，请重新登录", forged.path("msg").asText());

        JsonNode expired = getJson("/api/auth/me", expiredToken());
        assertEquals(401, expired.path("code").asInt());
        assertEquals("登录已失效，请重新登录", expired.path("msg").asText());

        JsonNode garbage = getJson("/api/auth/me", "abc.def.ghi");
        assertEquals(401, garbage.path("code").asInt());
        assertEquals("登录已失效，请重新登录", garbage.path("msg").asText());
    }

    @Test
    @DisplayName("Authorization 头缺 Bearer 前缀 → 401")
    void missingBearerPrefix() throws Exception {
        String token = loginToken("demo", "demo123");
        JsonNode json = performJson(MockMvcRequestBuilders
                .get("/api/auth/me").header("Authorization", token));
        assertEquals(401, json.path("code").asInt());
    }

    @Test
    @DisplayName("管理员 token 访问后台 → 200（角色放行）")
    void adminAllowed() throws Exception {
        assertEquals(200, getJson("/api/admin/categories", adminToken()).path("code").asInt());
    }
}