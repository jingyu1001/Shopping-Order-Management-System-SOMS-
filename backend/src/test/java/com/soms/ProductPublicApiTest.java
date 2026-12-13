package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 公开商品模块测试（契约 §2：分类全量/分页边界/搜索/分类容错/详情 404 语义）
 *
 * <p>基线断言基于种子 4 分类 8 商品（每测试后 SOMSTEST 清理保证隔离）。</p>
 *
 * @author dev-1
 */
class ProductPublicApiTest extends AbstractApiTest {

    @Test
    @DisplayName("分类列表：4 个种子分类，sortOrder 升序，字段 id/name/sortOrder")
    void categoriesList() throws Exception {
        JsonNode json = getJson("/api/categories", null);
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals(4, data.size());
        assertEquals("数码电子", data.get(0).path("name").asText());
        assertTrue(data.get(0).path("sortOrder").asInt() <= data.get(1).path("sortOrder").asInt());
        assertTrue(data.get(0).has("id"));
    }

    @Test
    @DisplayName("商品分页默认：page=1 size=12，种子 8 商品全上架，含 categoryName/createdAt")
    void productsDefaultPage() throws Exception {
        JsonNode json = getJson("/api/products", null);
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals(8, data.path("total").asLong());
        assertEquals(1, data.path("page").asInt());
        assertEquals(12, data.path("size").asInt());
        assertEquals(8, data.path("records").size());
        JsonNode first = data.path("records").get(0);
        assertFalse(first.path("categoryName").asText().isEmpty(), "categoryName 联查装配");
        assertFalse(first.path("createdAt").asText().isEmpty());
        assertTrue(first.path("price").isNumber(), "金额为 number");
    }

    @Test
    @DisplayName("分页翻页：size=3 两页不重复")
    void productsPaging() throws Exception {
        JsonNode p1 = getJson("/api/products?page=1&size=3", null).path("data");
        JsonNode p2 = getJson("/api/products?page=2&size=3", null).path("data");
        assertEquals(3, p1.path("records").size());
        assertEquals(3, p2.path("records").size());
        assertEquals(8, p1.path("total").asLong());
        long id1 = p1.path("records").get(0).path("id").asLong();
        long id2 = p2.path("records").get(0).path("id").asLong();
        assertTrue(id1 != id2, "两页首条不应重复");
    }

    @Test
    @DisplayName("分页边界：page=0 / size=0 / size=51 → 400 字段校验消息")
    void productsParamBounds() throws Exception {
        assertEquals(400, getJson("/api/products?page=0", null).path("code").asInt());
        assertEquals(400, getJson("/api/products?size=0", null).path("code").asInt());
        JsonNode over = getJson("/api/products?size=51", null);
        assertEquals(400, over.path("code").asInt());
        assertEquals("每页条数须在1~50之间", over.path("msg").asText());
    }

    @Test
    @DisplayName("搜索：keyword=耳机 命中 1；trim 生效；空串不筛选")
    void productsKeyword() throws Exception {
        JsonNode hit = getJson("/api/products?keyword=耳机", null).path("data");
        assertEquals(1, hit.path("total").asLong());
        assertEquals("无线蓝牙耳机", hit.path("records").get(0).path("name").asText());

        // MockMvc 不解码 URL 中的 %20，trim 场景用 .param 直接传含空格原值
        JsonNode trimmed = performJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/products").param("keyword", " 耳机 ")).path("data");
        assertEquals(1, trimmed.path("total").asLong(), "trim 后等效");

        JsonNode empty = performJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/products").param("keyword", "  ")).path("data");
        assertEquals(8, empty.path("total").asLong(), "空串视为不筛选");
    }

    @Test
    @DisplayName("搜索：keyword trim 后超 50 → 400")
    void productsKeywordTooLong() throws Exception {
        String longKeyword = "关".repeat(51);
        JsonNode json = getJson("/api/products?keyword=" + longKeyword, null);
        assertEquals(400, json.path("code").asInt());
        assertEquals("搜索关键词不能超过50个字符", json.path("msg").asText());
    }

    @Test
    @DisplayName("分类筛选：categoryId=1 → 3 件；不存在分类 → 空 records 不报错")
    void productsCategoryFilter() throws Exception {
        JsonNode filtered = getJson("/api/products?categoryId=1", null).path("data");
        assertEquals(3, filtered.path("total").asLong());

        JsonNode missing = getJson("/api/products?categoryId=999999", null);
        assertEquals(200, missing.path("code").asInt(), "分类不存在不报错（前端导航容错）");
        assertEquals(0, missing.path("data").path("total").asLong());
        assertEquals(0, missing.path("data").path("records").size());
    }

    @Test
    @DisplayName("详情：id=1 全字段（description/status=1/updatedAt）")
    void detailSuccess() throws Exception {
        JsonNode json = getJson("/api/products/1", null);
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals("无线蓝牙耳机", data.path("name").asText());
        assertEquals(1, data.path("status").asInt());
        assertTrue(data.has("description"));
        assertFalse(data.path("updatedAt").asText().isEmpty());
        assertFalse(data.path("categoryName").asText().isEmpty());
    }

    @Test
    @DisplayName("详情：id=0 / 非数字 → 400「商品ID非法」")
    void detailInvalidId() throws Exception {
        JsonNode zero = getJson("/api/products/0", null);
        assertEquals(400, zero.path("code").asInt());
        assertEquals("商品ID非法", zero.path("msg").asText());

        JsonNode abc = getJson("/api/products/abc", null);
        assertEquals(400, abc.path("code").asInt());
        assertEquals("商品ID非法", abc.path("msg").asText());
    }

    @Test
    @DisplayName("详情：不存在 → 404「商品不存在或已下架」")
    void detailNotFound() throws Exception {
        JsonNode json = getJson("/api/products/999999", null);
        assertEquals(404, json.path("code").asInt());
        assertEquals("商品不存在或已下架", json.path("msg").asText());
    }

    @Test
    @DisplayName("详情：下架商品与不存在同文案 404（防探测）；公开列表不含下架")
    void detailDelistedUnified404() throws Exception {
        Product delisted = insertTestProduct("SOMSTEST-下架商品", 0, 1);
        JsonNode json = getJson("/api/products/" + delisted.getId(), null);
        assertEquals(404, json.path("code").asInt());
        assertEquals("商品不存在或已下架", json.path("msg").asText());

        JsonNode list = getJson("/api/products?size=50", null).path("data");
        assertEquals(8, list.path("total").asLong(), "公开列表仅上架，下架不入列");
    }

    @Test
    @DisplayName("CR-07：keyword 通配符 %/_ 转义为字面量，不匹配全表")
    void keywordWildcardsLiteral() throws Exception {
        insertTestProduct("SOMSTEST-百分50%Off", 1, 1);
        insertTestProduct("SOMSTEST-下划线_Name", 1, 1);

        // 搜 % 只命中名字含字面 % 的商品（种子 8 商品名无 %/_）
        JsonNode pct = performJson(MockMvcRequestBuilders.get("/api/products").param("keyword", "%")).path("data");
        assertEquals(1, pct.path("total").asLong(), "% 应按字面匹配，不得匹配全表");
        assertEquals("SOMSTEST-百分50%Off", pct.path("records").get(0).path("name").asText());

        // 搜 _ 只命中名字含字面 _ 的商品
        JsonNode und = performJson(MockMvcRequestBuilders.get("/api/products").param("keyword", "_")).path("data");
        assertEquals(1, und.path("total").asLong(), "_ 应按字面匹配");
        assertEquals("SOMSTEST-下划线_Name", und.path("records").get(0).path("name").asText());

        // 组合子串 50% 仍按字面匹配
        JsonNode combo = performJson(MockMvcRequestBuilders.get("/api/products").param("keyword", "50%")).path("data");
        assertEquals(1, combo.path("total").asLong());
    }
}