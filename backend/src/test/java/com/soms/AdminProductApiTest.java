package com.soms;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.CartItem;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 后台商品管理测试（契约 §4：校验/编辑回显/status 幂等/删除引用拦截+购物车清理）
 *
 * @author dev-1
 */
class AdminProductApiTest extends AbstractApiTest {

    /** 合法新增请求体（可覆盖字段） */
    private Map<String, Object> validBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("categoryId", 1);
        body.put("name", "SOMSTEST-新商品");
        body.put("description", "描述");
        body.put("price", 19.90);
        body.put("stock", 5);
        body.put("imageUrl", "/assets/products/test.jpg");
        body.put("status", 1);
        return body;
    }

    @Test
    @DisplayName("列表：含下架；status 筛选；size 默认 10；status=2 → 400「状态值非法」")
    void listAndFilter() throws Exception {
        String token = adminToken();
        insertTestProduct("SOMSTEST-下架样本", 0, 1);
        JsonNode all = getJson("/api/admin/products", token).path("data");
        assertEquals(9, all.path("total").asLong(), "8 种子 + 1 下架测试");
        assertEquals(10, all.path("size").asInt(), "后台 size 默认 10");

        JsonNode off = getJson("/api/admin/products?status=0", token).path("data");
        assertEquals(1, off.path("total").asLong());
        assertEquals(0, off.path("records").get(0).path("status").asInt());
        assertTrue(off.path("records").get(0).has("updatedAt"));

        JsonNode bad = getJson("/api/admin/products?status=2", token);
        assertEquals(400, bad.path("code").asInt());
        assertEquals("状态值非法", bad.path("msg").asText());
    }

    @Test
    @DisplayName("编辑回显：下架商品可查，全字段+description；404「商品不存在」")
    void detailEcho() throws Exception {
        String token = adminToken();
        Product off = insertTestProduct("SOMSTEST-回显样本", 0, 2);
        JsonNode json = getJson("/api/admin/products/" + off.getId(), token);
        assertEquals(200, json.path("code").asInt(), "管理员视角不隐藏下架");
        JsonNode data = json.path("data");
        assertEquals(0, data.path("status").asInt());
        assertEquals("测试描述", data.path("description").asText());
        assertEquals("家居生活", data.path("categoryName").asText());

        JsonNode notFound = getJson("/api/admin/products/999999", token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("商品不存在", notFound.path("msg").asText());
    }

    @Test
    @DisplayName("新增：成功返回完整 VO（categoryName/createdAt/updatedAt）")
    void createSuccess() throws Exception {
        JsonNode json = postJson("/api/admin/products", validBody(), adminToken());
        assertEquals(200, json.path("code").asInt(), json.toString());
        JsonNode data = json.path("data");
        assertTrue(data.path("id").asLong() > 0);
        assertEquals("SOMSTEST-新商品", data.path("name").asText());
        assertEquals("数码电子", data.path("categoryName").asText());
        assertEquals(19.90, data.path("price").asDouble(), 0.001);
        assertFalse(data.path("createdAt").asText().isEmpty());
        assertFalse(data.path("updatedAt").asText().isEmpty());
    }

    @Test
    @DisplayName("新增校验：分类不存在/价格0/三位小数/负库存/空名/描述超长 → 400 定稿文案")
    void createValidation() throws Exception {
        String token = adminToken();

        Map<String, Object> noCat = validBody();
        noCat.put("categoryId", 999999);
        JsonNode r1 = postJson("/api/admin/products", noCat, token);
        assertEquals(400, r1.path("code").asInt());
        assertEquals("所选分类不存在", r1.path("msg").asText());

        Map<String, Object> zeroPrice = validBody();
        zeroPrice.put("price", 0);
        JsonNode r2 = postJson("/api/admin/products", zeroPrice, token);
        assertEquals(400, r2.path("code").asInt());
        assertEquals("价格必须大于0", r2.path("msg").asText());

        Map<String, Object> threeDecimals = validBody();
        threeDecimals.put("price", 1.234);
        JsonNode r3 = postJson("/api/admin/products", threeDecimals, token);
        assertEquals(400, r3.path("code").asInt());
        assertEquals("价格最多两位小数", r3.path("msg").asText());

        Map<String, Object> negStock = validBody();
        negStock.put("stock", -1);
        JsonNode r4 = postJson("/api/admin/products", negStock, token);
        assertEquals(400, r4.path("code").asInt());
        assertEquals("库存不能为负数", r4.path("msg").asText());

        Map<String, Object> blankName = validBody();
        blankName.put("name", "  ");
        JsonNode r5 = postJson("/api/admin/products", blankName, token);
        assertEquals(400, r5.path("code").asInt());
        assertEquals("商品名称不能为空", r5.path("msg").asText());

        Map<String, Object> longDesc = validBody();
        longDesc.put("description", "描".repeat(2001));
        JsonNode r6 = postJson("/api/admin/products", longDesc, token);
        assertEquals(400, r6.path("code").asInt());
        assertEquals("商品描述不能超过2000个字符", r6.path("msg").asText());
    }

    @Test
    @DisplayName("全量修改：未提交可选字段置缺省（description=null/imageUrl=\"\"/status=1）；404")
    void updateFullSemantics() throws Exception {
        String token = adminToken();
        Map<String, Object> body = validBody();
        body.put("status", 0);
        long id = postJson("/api/admin/products", body, token).path("data").path("id").asLong();

        // 只提交必填字段
        Map<String, Object> minimal = new HashMap<>();
        minimal.put("categoryId", 2);
        minimal.put("name", "SOMSTEST-改后");
        minimal.put("price", 29.90);
        minimal.put("stock", 8);
        JsonNode json = putJson("/api/admin/products/" + id, minimal, token);
        assertEquals(200, json.path("code").asInt(), json.toString());
        JsonNode data = json.path("data");
        assertEquals("SOMSTEST-改后", data.path("name").asText());
        assertEquals("家居生活", data.path("categoryName").asText());
        assertTrue(data.path("description").isNull(), "未提交 description 置 null");
        assertEquals("", data.path("imageUrl").asText(), "未提交 imageUrl 置空串");
        assertEquals(1, data.path("status").asInt(), "未提交 status 置默认 1");

        JsonNode notFound = putJson("/api/admin/products/999999", minimal, token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("商品不存在", notFound.path("msg").asText());
    }

    @Test
    @DisplayName("上下架：幂等（同状态 200）；下架后公开详情 404；非法值 400「状态值非法」；404")
    void statusToggleIdempotent() throws Exception {
        String token = adminToken();
        long id = postJson("/api/admin/products", validBody(), token).path("data").path("id").asLong();

        assertEquals(200, putJson("/api/admin/products/" + id + "/status", Map.of("status", 1), token)
                .path("code").asInt(), "目标=当前，幂等 200");
        assertEquals(200, putJson("/api/admin/products/" + id + "/status", Map.of("status", 0), token)
                .path("code").asInt());
        assertEquals(404, getJson("/api/products/" + id, null).path("code").asInt(), "下架后公开详情 404");
        assertEquals(200, putJson("/api/admin/products/" + id + "/status", Map.of("status", 0), token)
                .path("code").asInt(), "再次同状态仍幂等 200");

        JsonNode bad = putJson("/api/admin/products/" + id + "/status", Map.of("status", 2), token);
        assertEquals(400, bad.path("code").asInt());
        assertEquals("状态值非法", bad.path("msg").asText());

        JsonNode notFound = putJson("/api/admin/products/999999/status", Map.of("status", 1), token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("商品不存在", notFound.path("msg").asText());
    }

    @Test
    @DisplayName("删除：无引用成功并同步清理 cart_item；404")
    void deleteWithCartCleanup() throws Exception {
        String token = adminToken();
        Product product = insertTestProduct("SOMSTEST-待删商品", 1, 1);
        Long userId = insertTestUser("SOMSTEST_cartu");
        insertCartRef(userId, product.getId());
        assertTrue(cartItemMapper.selectCount(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getProductId, product.getId())) > 0, "购物车引用已构造");

        JsonNode json = deleteJson("/api/admin/products/" + product.getId(), token);
        assertEquals(200, json.path("code").asInt(), json.toString());
        assertEquals(0, productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getId, product.getId())), "商品已物理删除");
        assertEquals(0, cartItemMapper.selectCount(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getProductId, product.getId())), "cart_item 引用同步清理");

        JsonNode notFound = deleteJson("/api/admin/products/999999", token);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("商品不存在", notFound.path("msg").asText());
    }

    @Test
    @DisplayName("删除：order_item 历史引用 → 400 定稿文案（任意状态订单）")
    void deleteBlockedByOrderRef() throws Exception {
        String token = adminToken();
        Product product = insertTestProduct("SOMSTEST-订单引用", 1, 1);
        Long userId = insertTestUser("SOMSTEST_ordu");
        insertOrderRef(userId, product.getId(), "SOMSTEST-ORD-001");

        JsonNode json = deleteJson("/api/admin/products/" + product.getId(), token);
        assertEquals(400, json.path("code").asInt());
        assertEquals("该商品存在历史订单，无法删除，建议改为下架", json.path("msg").asText());
        assertTrue(productMapper.selectById(product.getId()) != null, "拦截后商品仍在");
    }

    @Test
    @DisplayName("CR-07：后台列表 keyword 通配符同样转义为字面量（含下架商品）")
    void keywordWildcardsLiteralAdmin() throws Exception {
        String token = adminToken();
        insertTestProduct("SOMSTEST-后台百分%Off", 0, 1);

        JsonNode pct = performJson(MockMvcRequestBuilders.get("/api/admin/products")
                .param("keyword", "%")
                .header("Authorization", "Bearer " + token)).path("data");
        assertEquals(1, pct.path("total").asLong(), "后台 % 按字面匹配（含下架），不得匹配全表");
        assertEquals("SOMSTEST-后台百分%Off", pct.path("records").get(0).path("name").asText());

        JsonNode und = performJson(MockMvcRequestBuilders.get("/api/admin/products")
                .param("keyword", "_")
                .header("Authorization", "Bearer " + token)).path("data");
        assertEquals(0, und.path("total").asLong(), "无字面 _ 商品时应为空");
    }

    @Test
    @DisplayName("路径参数非数字 → 400 通用提示；JSON 语法错误 → 400")
    void malformedRequests() throws Exception {
        String token = adminToken();
        JsonNode typeMismatch = getJson("/api/admin/products/abc", token);
        assertEquals(400, typeMismatch.path("code").asInt());
        assertEquals("参数类型不正确", typeMismatch.path("msg").asText());

        // 手工构造坏 JSON
        JsonNode badJson = performJson(MockMvcRequestBuilders
                .post("/api/admin/products")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": "));
        assertEquals(400, badJson.path("code").asInt());
        assertEquals("请求体格式不正确", badJson.path("msg").asText());
    }
}