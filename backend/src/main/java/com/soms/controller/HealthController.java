package com.soms.controller;

import com.soms.common.Result;
import com.soms.mapper.HealthMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 阶段一验收锚点接口（架构 §8.1 正式契约）
 *
 * <p>GET /api/health  → {app:"soms", status:"up", time}（服务存活）</p>
 * <p>GET /api/db-check → Mapper 执行 SELECT 1 与 SELECT VERSION()，成功 {db:"up", product:"MySQL", version}；
 * 数据库异常不在本层捕获，交由 GlobalExceptionHandler 统一返回 code=500。</p>
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private final HealthMapper healthMapper;

    /** 构造器注入（便于测试替换） */
    public HealthController(HealthMapper healthMapper) {
        this.healthMapper = healthMapper;
    }

    /** 服务存活探针：无需数据库 */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("app", "soms");
        data.put("status", "up");
        // LocalDateTime 经 JacksonConfig 全局序列化为 yyyy-MM-dd HH:mm:ss
        data.put("time", LocalDateTime.now());
        return Result.ok(data);
    }

    /** 数据库连通探针：真实执行 SELECT 1 / SELECT VERSION() */
    @GetMapping("/db-check")
    public Result<Map<String, Object>> dbCheck() {
        // 任一查询失败（如数据库停机）将抛出异常，走全局处理 code=500
        healthMapper.ping();
        String version = healthMapper.version();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("db", "up");
        data.put("product", "MySQL");
        data.put("version", version);
        return Result.ok(data);
    }
}