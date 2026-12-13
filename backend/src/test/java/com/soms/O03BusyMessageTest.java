package com.soms;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.soms.entity.Category;
import com.soms.mapper.CategoryMapper;
import com.soms.mapper.UserMapper;
import com.soms.util.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O-03 定稿行为验证（契约 §0 L20）：除 /api/health、/api/db-check 外，
 * 其余业务接口未处理异常统一 500「服务器繁忙，请稍后重试」，不泄内部细节。
 *
 * <p>用 @MockBean 让 Mapper 抛运行时异常模拟服务器故障（不真实触库）；
 * 阶段一锚点旧文案回归由 HealthControllerDbDownTest 覆盖（/api/db-check →「服务器内部错误」）。</p>
 *
 * @author dev-1
 */
@SpringBootTest
@AutoConfigureMockMvc
class O03BusyMessageTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private UserMapper userMapper;

    @MockBean
    private CategoryMapper categoryMapper;

    @Test
    @DisplayName("认证路径未处理异常 → 500「服务器繁忙，请稍后重试」")
    void authPathBusyMessage() throws Exception {
        given(userMapper.selectById(any())).willThrow(new RuntimeException("模拟故障（内部细节不应外泄）"));
        String token = jwtUtil.sign(2L, "demo", "CUSTOMER");
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.msg").value("服务器繁忙，请稍后重试"));
    }

    @Test
    @DisplayName("后台路径未处理异常 → 500「服务器繁忙，请稍后重试」（O-03 定稿含 admin/user）")
    void adminPathBusyMessage() throws Exception {
        given(categoryMapper.selectList(any(Wrapper.class))).willThrow(new RuntimeException("模拟故障"));
        String token = jwtUtil.sign(1L, "admin", "ADMIN");
        mockMvc.perform(get("/api/admin/categories").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.msg").value("服务器繁忙，请稍后重试"));
    }
}