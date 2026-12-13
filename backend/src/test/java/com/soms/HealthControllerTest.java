package com.soms;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 阶段一验收锚点测试（任务单 §2）：真实触库，供 JaCoCo 核心路径覆盖证据。
 *
 * <p>前置条件：本机 MySQL 已启动且 soms 库已按 backend/sql/schema.sql 建好；
 * 运行 mvn test 属触库操作，须包含在 resource-mgr 批准的 DQ 窗口内。</p>
 *
 * <p>说明：@SpringBootTest 默认 MOCK 环境不占 8080 端口，与运行中的应用互不冲突；
 * CommandLineRunner（SeedPasswordRunner）不在测试上下文执行，种子重置由应用启动完成。</p>
 *
 * @author dev-1
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/health → HTTP 200，code=200，data.app=soms 且 data.status=up")
    void healthShouldReturnUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.msg").value("成功"))
                .andExpect(jsonPath("$.data.app").value("soms"))
                .andExpect(jsonPath("$.data.status").value("up"))
                .andExpect(jsonPath("$.data.time").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/db-check → HTTP 200，code=200，data.db=up（真实 SELECT 1 / VERSION()）")
    void dbCheckShouldReturnUp() throws Exception {
        mockMvc.perform(get("/api/db-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.db").value("up"))
                .andExpect(jsonPath("$.data.product").value("MySQL"))
                .andExpect(jsonPath("$.data.version").isNotEmpty());
    }
}