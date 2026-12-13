package com.soms;

import com.soms.mapper.HealthMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * db-check 故障路径测试：Mapper 抛异常时走 GlobalExceptionHandler，
 * HTTP 保持 200、业务 code=500、响应不泄露内部细节（架构 §1/§9）。
 *
 * <p>用 @MockBean 替换 HealthMapper 模拟数据库故障，不真实触库；
 * 与 HealthControllerTest 一起构成 health/db-check 核心路径（含异常分支）的 JaCoCo 覆盖证据。</p>
 *
 * @author dev-1
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerDbDownTest {

    @Autowired
    private MockMvc mockMvc;

    /** 模拟数据库不可用 */
    @MockBean
    private HealthMapper healthMapper;

    @Test
    @DisplayName("GET /api/db-check 数据库故障 → HTTP 200，code=500，通用提示不泄内部细节")
    void dbCheckShouldReturn500WhenDbDown() throws Exception {
        given(healthMapper.ping()).willThrow(new RuntimeException("模拟数据库连接故障（内部细节不应外泄）"));

        mockMvc.perform(get("/api/db-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.msg").value("服务器内部错误"));
    }
}