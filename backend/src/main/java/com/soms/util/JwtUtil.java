package com.soms.util;

import com.soms.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * JWT 工具（契约 §0.1：jjwt 0.12.6，HS256，claims sub/username/role/iat/exp，24h）
 *
 * <p>sub=userId（字符串承载）；role 为字符串 CUSTOMER/ADMIN（签发出口映射）。</p>
 *
 * @author dev-1
 */
@Component
public class JwtUtil {

    private final JwtProperties properties;

    /** HS256 密钥（Base64 解码后 ≥256bit） */
    private final SecretKey key;

    public JwtUtil(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.getSecret()));
    }

    /** 签发 token：sub=userId，username/role 入 claims，有效期 expireSeconds */
    public String sign(Long userId, String username, String role) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .issuedAt(new Date(now))
                .expiration(new Date(now + properties.getExpireSeconds() * 1000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 解析并验签 token。
     *
     * @return claims；缺失/过期/伪造/格式非法一律抛 JwtException 或 IllegalArgumentException，由拦截器转 401
     */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 有效期秒数（登录响应 expiresIn） */
    public long getExpireSeconds() {
        return properties.getExpireSeconds();
    }
}