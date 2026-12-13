package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 后台分类管理测试（契约 §3：productCount/重名/引用拦截/404）
 *
 * @author dev-1
 */
class AdminCategoryApiTest extends AbstractApiTest {

    @Test
    @DisplayName("列表：4 种子分类带 productCount（含下架口径）与 createdAt")
    void listWithCount() throws Exception {
        // 造一个下架商品挂到种子分类 4，验证 productCount 含下架
        insertTestProduct("SOMSTEST-计数商品", 0, 4);
        JsonNode json = getJson("/api/admin/categories", adminToken());
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals(4, data.size());
        JsonNode cat1 = data.get(0);
        assertEquals(3, cat1.path("productCount").asLong(), "分类1种子3商品");
        assertFalseEmpty(cat1.path("createdAt").asText());
        JsonNode cat4 = data.get(3);
        assertEquals(2, cat4.path("productCount").asLong(), "分类4=种子1+下架测试1（含下架）");
    }

    private void assertFalseEmpty(String s) {
        assertTrue(s != null && !s.isEmpty(), "createdAt 不应为空");
    }

    @Test
    @DisplayName("新增：成功返回 id/name/sortOrder；sortOrder 缺省 0")
    void createSuccess() throws Exception {
        JsonNode json = postJson("/api/admin/categories", Map.of("name", "SOMSTEST-新分类"), adminToken());
        assertEquals(200, json.path("code").asInt(), json.toString());
        JsonNode data = json.path("data");
        assertTrue(data.path("id").asLong() > 0);
        assertEquals("SOMSTEST-新分类", data.path("name").asText());
        assertEquals(0, data.path("sortOrder").asInt());
    }

    @Test
    @DisplayName("新增：与种子重名 → 400「分类名已存在」；空名/超长 → 400")
    void createInvalid() throws Exception {
        JsonNode dup = postJson("/api/admin/categories", Map.of("name", "数码电子"), adminToken());
        assertEquals(400, dup.path("code").asInt());
        assertEquals("分类名已存在", dup.path("msg").asText());

        JsonNode blank = postJson("/api/admin/categories", Map.of("name", "  "), adminToken());
        assertEquals(400, blank.path("code").asInt());
        assertEquals("分类名不能为空", blank.path("msg").asText());

        JsonNode tooLong = postJson("/api/admin/categories", Map.of("name", "类".repeat(31)), adminToken());
        assertEquals(400, tooLong.path("code").asInt());
        assertEquals("分类名不能超过30个字符", tooLong.path("msg").asText());
    }

    @Test
    @DisplayName("修改：成功；404「分类不存在」；与其他分类重名 400；改回自身名允许")
    void updateCases() throws Exception {
        String token = adminToken();
        long id = postJson("/api/admin/categories", Map.of("name", "SOMSTEST-改前"), token)
                .path("data").path("id").asLong();

        JsonNode ok = putJson("/api/admin/categories/" + id, Map.of("name", "SOMSTEST-改后", "sortOrder", 5), token);
        assertEquals(200, ok.path("code").asInt());
        assertEquals("SOMSTEST-改后", ok.path("data").path("name").asText());
        assertEquals(5, ok.path("data").path("sortOrder").asInt());

        JsonNode notFound = putJson("/api/admin/categories/999999", Map.of("name", "SOMSTEST-任意"), token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("分类不存在", notFound.path("msg").asText());

        JsonNode dupOther = putJson("/api/admin/categories/" + id, Map.of("name", "数码电子"), token);
        assertEquals(400, dupOther.path("code").asInt());
        assertEquals("分类名已存在", dupOther.path("msg").asText());

        JsonNode selfName = putJson("/api/admin/categories/" + id, Map.of("name", "SOMSTEST-改后"), token);
        assertEquals(200, selfName.path("code").asInt(), "与自身重名应允许");
    }

    @Test
    @DisplayName("删除：空分类成功；有商品（含下架）400 拦截；404")
    void deleteCases() throws Exception {
        String token = adminToken();
        long emptyId = postJson("/api/admin/categories", Map.of("name", "SOMSTEST-空分类"), token)
                .path("data").path("id").asLong();
        JsonNode ok = deleteJson("/api/admin/categories/" + emptyId, token);
        assertEquals(200, ok.path("code").asInt());
        assertEquals(404, putJson("/api/admin/categories/" + emptyId, Map.of("name", "SOMSTEST-验删"), token)
                .path("code").asInt(), "删除后应 404");

        // 种子分类 1 有 3 商品 → 拦截（只读断言，不动种子）
        JsonNode blocked = deleteJson("/api/admin/categories/1", token);
        assertEquals(400, blocked.path("code").asInt());
        assertEquals("该分类下存在商品，无法删除，请先移除或转移商品", blocked.path("msg").asText());

        // 仅含下架商品的分类也拦截
        long catId = postJson("/api/admin/categories", Map.of("name", "SOMSTEST-下架分类"), token)
                .path("data").path("id").asLong();
        insertTestProduct("SOMSTEST-下架引用", 0, catId);
        JsonNode blockedDelisted = deleteJson("/api/admin/categories/" + catId, token);
        assertEquals(400, blockedDelisted.path("code").asInt(), "含下架商品同样拦截");

        JsonNode notFound = deleteJson("/api/admin/categories/999999", token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("分类不存在", notFound.path("msg").asText());
    }
}