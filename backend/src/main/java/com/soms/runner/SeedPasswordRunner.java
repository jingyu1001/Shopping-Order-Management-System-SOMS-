package com.soms.runner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 种子密码落地（schema.sql 注释方案 b，任务单指定）
 *
 * <p>schema.sql 中 admin/demo 的 password_hash 为占位符（含 PLACEHOLDER、长度≠60）。
 * 应用启动时检测：若为占位符则用 BCryptPasswordEncoder 编码约定密码并 UPDATE 为真实哈希；
 * 已是合法哈希（60 字符且不含 PLACEHOLDER）则跳过 —— 幂等，保证 schema.sql 可重复执行。</p>
 *
 * <p>说明：admin123/demo123 是 schema.sql 与架构文档公开约定的实训演示账号种子密码，
 * 并非生产秘密；库内存储的始终是 BCrypt 哈希，绝不明文。</p>
 *
 * @author dev-1
 */
@Component
public class SeedPasswordRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedPasswordRunner.class);

    /** 合法 BCrypt 哈希长度 */
    private static final int BCRYPT_HASH_LENGTH = 60;

    /** 种子账号 → 约定明文密码（仅用于启动时编码，不落库、不外泄） */
    private static final Map<String, String> SEED_ACCOUNTS = new LinkedHashMap<>();

    static {
        SEED_ACCOUNTS.put("admin", "admin123");
        SEED_ACCOUNTS.put("demo", "demo123");
    }

    private final JdbcTemplate jdbcTemplate;

    /** BCrypt 编码器（阶段二 AuthService 可复用同款配置） */
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public SeedPasswordRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        SEED_ACCOUNTS.forEach(this::resetIfPlaceholder);
    }

    /** 检测单个种子账号：占位符则重置，合法哈希则跳过（幂等） */
    private void resetIfPlaceholder(String username, String rawPassword) {
        // 预编译查询，避免 SQL 拼接
        List<String> hashes = jdbcTemplate.queryForList(
                "SELECT password_hash FROM user WHERE username = ?", String.class, username);
        if (hashes.isEmpty()) {
            log.warn("种子密码检查：用户 {} 不存在（请先执行 backend/sql/schema.sql），跳过", username);
            return;
        }
        String hash = hashes.get(0);
        boolean placeholder = hash == null || hash.contains("PLACEHOLDER") || hash.length() != BCRYPT_HASH_LENGTH;
        if (placeholder) {
            String encoded = passwordEncoder.encode(rawPassword);
            int rows = jdbcTemplate.update(
                    "UPDATE user SET password_hash = ? WHERE username = ?", encoded, username);
            log.info("种子密码重置：用户 {} 检测到占位符，已重置为真实 BCrypt 哈希（影响 {} 行）", username, rows);
        } else {
            log.info("种子密码检查：用户 {} 已是合法 BCrypt 哈希，跳过重置（幂等）", username);
        }
    }
}