package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.CartItem;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 购物车测试（契约 §2：累加/库存上限/种类上限 50/下架拒绝/valid 联查/归属 404）
 *
 * @author dev-1
 */
class CartApiTest extends AbstractApiTest {

    @Test
    @DisplayName("列表联查：现价/库存/上架实时 + valid 三口径（下架/缺货/库存不足仍 valid）")
    void listJoinAndValid() throws Exception {
        Long userId = insertTestUser("SOMSTEST_cart1");
        String token = loginToken("SOMSTEST_cart1", "test123456");
        Product normal = insertTestProduct("SOMSTEST-正常品", 1, 1);
        Product delisted = insertTestProduct("SOMSTEST-下架品", 0, 1);
        Product zeroStock = insertTestProduct("SOMSTEST-缺货品", 1, 1);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, zeroStock.getId()).set(Product::getStock, 0));
        // 库存不足但 valid 仍 true 的条目：库存 2 数量 5 直接入库（绕过加购校验构造边界）
        Product lowStock = insertTestProduct("SOMSTEST-紧张品", 1, 1);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, lowStock.getId()).set(Product::getStock, 2));
        insertCartRef(userId, normal.getId());
        insertCartRef(userId, delisted.getId());
        insertCartRef(userId, zeroStock.getId());
        CartItem low = new CartItem();
        low.setUserId(userId);
        low.setProductId(lowStock.getId());
        low.setQuantity(5);
        cartItemMapper.insert(low);

        JsonNode list = getJson("/api/cart/items", token);
        assertEquals(200, list.path("code").asInt());
        assertEquals(4, list.path("data").size());
        for (JsonNode item : list.path("data")) {
            long pid = item.path("productId").asLong();
            if (pid == normal.getId()) {
                assertTrue(item.path("valid").asBoolean());
                assertEquals(9.99, item.path("unitPrice").asDouble(), 0.001, "实时现价");
                assertTrue(item.path("productName").asText().contains("正常品"));
            } else if (pid == delisted.getId()) {
                assertFalse(item.path("valid").asBoolean(), "下架 valid=false");
                assertEquals(0, item.path("productStatus").asInt());
            } else if (pid == zeroStock.getId()) {
                assertFalse(item.path("valid").asBoolean(), "缺货 valid=false");
            } else if (pid == lowStock.getId()) {
                assertTrue(item.path("valid").asBoolean(), "库存不足 valid 仍 true（前端标灰文案口径）");
                assertEquals(2, item.path("stock").asInt());
                assertEquals(5, item.path("quantity").asInt());
            }
        }
    }

    @Test
    @DisplayName("加购：新增→同品累加；累加后超库存 → 400 带当前库存")
    void addAndMerge() throws Exception {
        insertTestUser("SOMSTEST_cart2");
        String token = loginToken("SOMSTEST_cart2", "test123456");
        Product product = insertTestProduct("SOMSTEST-累加品", 1, 1);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, product.getId()).set(Product::getStock, 5));

        JsonNode first = postJson("/api/cart/items", Map.of("productId", product.getId(), "quantity", 2), token);
        assertEquals(200, first.path("code").asInt());
        assertEquals(2, first.path("data").path("quantity").asInt());
        long itemId = first.path("data").path("id").asLong();

        JsonNode merged = postJson("/api/cart/items", Map.of("productId", product.getId(), "quantity", 3), token);
        assertEquals(200, merged.path("code").asInt());
        assertEquals(itemId, merged.path("data").path("id").asLong(), "同品合并同一条目");
        assertEquals(5, merged.path("data").path("quantity").asInt(), "2+3 累加");

        JsonNode over = postJson("/api/cart/items", Map.of("productId", product.getId(), "quantity", 1), token);
        assertEquals(400, over.path("code").asInt());
        assertEquals("超出库存上限（当前库存5）", over.path("msg").asText());
    }

    @Test
    @DisplayName("加购：不存在/下架 → 400「商品不存在或已下架」；quantity=0 → 400")
    void addInvalid() throws Exception {
        insertTestUser("SOMSTEST_cart3");
        String token = loginToken("SOMSTEST_cart3", "test123456");
        Product delisted = insertTestProduct("SOMSTEST-下架加购", 0, 1);
        JsonNode r1 = postJson("/api/cart/items", Map.of("productId", delisted.getId()), token);
        assertEquals(400, r1.path("code").asInt());
        assertEquals("商品不存在或已下架", r1.path("msg").asText());

        JsonNode r2 = postJson("/api/cart/items", Map.of("productId", 999999), token);
        assertEquals(400, r2.path("code").asInt());
        assertEquals("商品不存在或已下架", r2.path("msg").asText());

        Product ok = insertTestProduct("SOMSTEST-正常加购", 1, 1);
        assertEquals(400, postJson("/api/cart/items", Map.of("productId", ok.getId(), "quantity", 0), token)
                .path("code").asInt());
    }

    @Test
    @DisplayName("种类上限 50：第 51 种拒绝，已有品类累加不受限")
    void kindsCap50() throws Exception {
        Long userId = insertTestUser("SOMSTEST_cart4");
        String token = loginToken("SOMSTEST_cart4", "test123456");
        // 直接入库 50 种（各 1 件），避免 50 次 API
        for (int i = 1; i <= 50; i++) {
            Product p = insertTestProduct("SOMSTEST-种类" + i, 1, 1);
            insertCartRef(userId, p.getId());
        }
        Product extra = insertTestProduct("SOMSTEST-第51种", 1, 1);
        JsonNode rejected = postJson("/api/cart/items", Map.of("productId", extra.getId()), token);
        assertEquals(400, rejected.path("code").asInt());
        assertEquals("购物车商品种类已达上限（50种）", rejected.path("msg").asText());

        // 已有品类累加仍允许
        Product first = productMapper.selectOne(com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaQuery()
                .eq(Product::getName, "SOMSTEST-种类1"));
        assertEquals(200, postJson("/api/cart/items", Map.of("productId", first.getId(), "quantity", 1), token)
                .path("code").asInt());
    }

    @Test
    @DisplayName("改数量：成功/超库存/下架提示删除/他人 404")
    void updateQuantity() throws Exception {
        Long userId = insertTestUser("SOMSTEST_cart5");
        String token = loginToken("SOMSTEST_cart5", "test123456");
        Product product = insertTestProduct("SOMSTEST-改量品", 1, 1);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, product.getId()).set(Product::getStock, 10));
        Long itemId = addToCart(token, product.getId(), 1);

        JsonNode ok = putJson("/api/cart/items/" + itemId, Map.of("quantity", 10), token);
        assertEquals(200, ok.path("code").asInt());
        assertEquals(10, ok.path("data").path("quantity").asInt());

        JsonNode over = putJson("/api/cart/items/" + itemId, Map.of("quantity", 11), token);
        assertEquals(400, over.path("code").asInt());
        assertEquals("超出库存上限（当前库存10）", over.path("msg").asText());

        // 下架后改数量拒绝
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, product.getId()).set(Product::getStatus, 0));
        JsonNode delisted = putJson("/api/cart/items/" + itemId, Map.of("quantity", 2), token);
        assertEquals(400, delisted.path("code").asInt());
        assertEquals("商品已下架，请删除该条目", delisted.path("msg").asText());

        // 他人条目 404
        insertTestUser("SOMSTEST_cart6");
        String otherToken = loginToken("SOMSTEST_cart6", "test123456");
        JsonNode other = putJson("/api/cart/items/" + itemId, Map.of("quantity", 2), otherToken);
        assertEquals(404, other.path("code").asInt());
        assertEquals("购物车条目不存在", other.path("msg").asText());
    }

    @Test
    @DisplayName("删除：成功/他人 404/重复 404")
    void deleteItem() throws Exception {
        Long userId = insertTestUser("SOMSTEST_cart7");
        String token = loginToken("SOMSTEST_cart7", "test123456");
        Product product = insertTestProduct("SOMSTEST-删除品", 1, 1);
        Long itemId = addToCart(token, product.getId(), 1);
        assertEquals(200, deleteJson("/api/cart/items/" + itemId, token).path("code").asInt());
        assertEquals(404, deleteJson("/api/cart/items/" + itemId, token).path("code").asInt());

        insertTestUser("SOMSTEST_cart8");
        String otherToken = loginToken("SOMSTEST_cart8", "test123456");
        Long itemId2 = addToCart(token, product.getId(), 1);
        assertEquals(404, deleteJson("/api/cart/items/" + itemId2, otherToken).path("code").asInt());
    }
}