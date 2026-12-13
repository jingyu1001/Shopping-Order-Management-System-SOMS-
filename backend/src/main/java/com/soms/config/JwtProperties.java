package com.soms.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置（契约 §0.1）
 *
 * <p>secret：Base64 编码的 ≥32 字节随机密钥，支持环境变量 SOMS_JWT_SECRET 覆盖；
 * expireSeconds：有效期秒数，契约固定 86400（24h）。</p>
 *
 * @author dev-1
 */
@Component
@ConfigurationProperties(prefix = "jwt")
@Getter
@Setter
public class JwtProperties {

    /** Base64 密钥（application.yml 注入，环境变量可覆盖） */
    private String secret;

    /** 有效期（秒） */
    private long expireSeconds = 86400;
}