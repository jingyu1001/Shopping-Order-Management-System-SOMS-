package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 订单测试（契约 §3：七步事务/双快照/当前价总额/取消回补/归属 404/列表详情结构）
 *
 * @author dev-1
 */
class OrderApiTest extends AbstractApiTest {

    @Test
    @DisplayName("下单全链路：响应结构/库存扣减/购物车清理/明细快照/列表装配/详情时间线")
    void createOrderFullChain() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord1", "SOMSTEST-下单品A", 10, 2);
        Product before = productMapper.selectById(f.productId());
        assertEquals(10, before.getStock());

        JsonNode json = postJson("/api/orders",
                Map.of("addressId", f.addressId(), "cartItemIds", List.of(f.cartItemId()), "remark", "测试备注"), f.token());
        assertEquals(200, json.path("code").asInt(), json.toString());
        JsonNode data = json.path("data");
        long orderId = data.path("orderId").asLong();
        assertTrue(orderId > 0);
        assertEquals(20, data.path("orderNo").asText().length(), "订单号=14位时间+6位随机");
        assertTrue(data.path("orderNo").asText().matches("\\d{20}"));
        assertEquals(19.98, data.path("totalAmount").asDouble(), 0.001, "9.99×2 当前价");
        assertEquals(0, data.path("status").asInt());
        assertFalse(data.path("createdAt").asText().isEmpty());

        // 库存扣减 + 购物车项删除
        assertEquals(8, productMapper.selectById(f.productId()).getStock());
        assertEquals(0, cartItemMapper.selectCount(com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.soms.entity.CartItem>lambdaQuery()
                .eq(com.soms.entity.CartItem::getId, f.cartItemId())));

        // 详情：地址快照/明细快照/时间线
        JsonNode detail = getJson("/api/orders/" + orderId, f.token()).path("data");
        assertEquals("测试收货人", detail.path("addressSnapshot").path("receiverName").asText());
        assertEquals("广东省", detail.path("addressSnapshot").path("province").asText());
        assertEquals(1, detail.path("items").size());
        JsonNode item = detail.path("items").get(0);
        assertEquals("SOMSTEST-下单品A", item.path("productName").asText());
        assertEquals(9.99, item.path("unitPrice").asDouble(), 0.001);
        assertEquals(2, item.path("quantity").asInt());
        assertEquals(19.98, item.path("subtotal").asDouble(), 0.001);
        assertEquals("测试备注", detail.path("remark").asText());
        assertFalse(detail.path("timeline").path("createdAt").asText().isEmpty());
        assertTrue(detail.path("timeline").path("payTime").isNull(), "未发生为 null");
        assertTrue(detail.path("timeline").path("cancelTime").isNull());

        // 列表：itemCount/itemKinds/首件快照
        JsonNode list = getJson("/api/orders", f.token()).path("data");
        assertEquals(1, list.path("total").asLong());
        JsonNode record = list.path("records").get(0);
        assertEquals(2, record.path("itemCount").asInt());
        assertEquals(1, record.path("itemKinds").asInt());
        assertEquals("SOMSTEST-下单品A", record.path("firstItemName").asText());

        // 支付后时间线更新
        assertEquals(200, postJson("/api/orders/" + orderId + "/pay", Map.of(), f.token()).path("code").asInt());
        JsonNode paid = getJson("/api/orders/" + orderId, f.token()).path("data");
        assertEquals(10, paid.path("status").asInt());
        assertFalse(paid.path("timeline").path("payTime").asText().isEmpty());
    }

    @Test
    @DisplayName("下单校验：空/超50/他人地址/他人购物车项/不存在条目 → 400 定稿文案")
    void createValidation() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord2", "SOMSTEST-校验品", 10, 1);
        Long otherUserId = insertTestUser("SOMSTEST_ord3");
        Long otherAddress = insertTestAddress(otherUserId, 1);
        String otherToken = loginToken("SOMSTEST_ord3", "test123456");
        Long otherCart = addToCart(otherToken, f.productId(), 1);

        JsonNode empty = postJson("/api/orders", Map.of("addressId", f.addressId(), "cartItemIds", List.of()), f.token());
        assertEquals(400, empty.path("code").asInt());
        assertEquals("请至少选择一件商品", empty.path("msg").asText());

        List<Long> tooMany = new ArrayList<>();
        for (long i = 1; i <= 51; i++) {
            tooMany.add(i);
        }
        JsonNode over = postJson("/api/orders", Map.of("addressId", f.addressId(), "cartItemIds", tooMany), f.token());
        assertEquals(400, over.path("code").asInt());
        assertEquals("单次下单商品种类不能超过50", over.path("msg").asText());

        // 他人地址 → 400（契约 §3.1 错误表；区别于地址 CRUD 的 404）
        JsonNode otherAddr = postJson("/api/orders", Map.of("addressId", otherAddress, "cartItemIds", List.of(f.cartItemId())), f.token());
        assertEquals(400, otherAddr.path("code").asInt());
        assertEquals("收货地址不存在", otherAddr.path("msg").asText());

        // 他人购物车项 / 不存在条目
        JsonNode otherCartItem = postJson("/api/orders", Map.of("addressId", f.addressId(), "cartItemIds", List.of(otherCart)), f.token());
        assertEquals(400, otherCartItem.path("code").asInt());
        assertEquals("购物车条目不存在或已失效", otherCartItem.path("msg").asText());
        JsonNode missing = postJson("/api/orders", Map.of("addressId", f.addressId(), "cartItemIds", List.of(999999)), f.token());
        assertEquals(400, missing.path("code").asInt());
        assertEquals("购物车条目不存在或已失效", missing.path("msg").asText());

        // 备注超长
        Map<String, Object> longRemark = new HashMap<>();
        longRemark.put("addressId", f.addressId());
        longRemark.put("cartItemIds", List.of(f.cartItemId()));
        longRemark.put("remark", "备".repeat(201));
        assertEquals(400, postJson("/api/orders", longRemark, f.token()).path("code").asInt());
    }

    @Test
    @DisplayName("下单失败：下架/库存不足文案带商品名与实时库存；失败整体回滚（库存/购物车不变）")
    void createFailRollback() throws Exception {
        // 先以充足库存加购 5 件，再降库存到 3 构造「库存不足」（加购 API 本身会拦截超库存，故后置降库存）
        OrderFixture f = newOrderFixture("SOMSTEST_ord4", "SOMSTEST-回滚品", 10, 5);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, f.productId()).set(Product::getStock, 3));
        // 库存 3 < 数量 5 → 预检失败
        JsonNode insufficient = postJson("/api/orders",
                Map.of("addressId", f.addressId(), "cartItemIds", List.of(f.cartItemId())), f.token());
        assertEquals(400, insufficient.path("code").asInt());
        assertEquals("库存不足：SOMSTEST-回滚品（当前库存3）", insufficient.path("msg").asText());
        assertEquals(3, productMapper.selectById(f.productId()).getStock(), "失败不扣库存");
        assertNotNull(cartItemMapper.selectById(f.cartItemId()), "失败购物车项保留");

        // 下架 → 带商品名文案
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, f.productId()).set(Product::getStatus, 0));
        JsonNode delisted = postJson("/api/orders",
                Map.of("addressId", f.addressId(), "cartItemIds", List.of(f.cartItemId())), f.token());
        assertEquals(400, delisted.path("code").asInt());
        assertEquals("商品已下架：SOMSTEST-回滚品", delisted.path("msg").asText());
    }

    @Test
    @DisplayName("当前价总额：加购后改价，下单按新价结算")
    void currentPriceTotal() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord5", "SOMSTEST-改价品", 10, 2);
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, f.productId()).set(Product::getPrice, new java.math.BigDecimal("19.90")));
        JsonNode json = postJson("/api/orders",
                Map.of("addressId", f.addressId(), "cartItemIds", List.of(f.cartItemId())), f.token());
        assertEquals(200, json.path("code").asInt());
        assertEquals(39.80, json.path("data").path("totalAmount").asDouble(), 0.001, "按当前价 19.90×2");
    }

    @Test
    @DisplayName("快照不变性：下单后改价/改名/下架/删地址，历史订单详情不变")
    void snapshotInvariance() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord6", "SOMSTEST-快照品", 10, 1);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        JsonNode before = getJson("/api/orders/" + orderId, f.token()).path("data");

        // 改价+改名+下架+删地址
        productMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, f.productId())
                .set(Product::getPrice, new java.math.BigDecimal("999.00"))
                .set(Product::getName, "SOMSTEST-改名后")
                .set(Product::getStatus, 0));
        assertEquals(200, deleteJson("/api/addresses/" + f.addressId(), f.token()).path("code").asInt());

        JsonNode after = getJson("/api/orders/" + orderId, f.token()).path("data");
        assertEquals(before.path("totalAmount").asDouble(), after.path("totalAmount").asDouble(), 0.001);
        assertEquals("SOMSTEST-快照品", after.path("items").get(0).path("productName").asText(), "名快照不变");
        assertEquals(9.99, after.path("items").get(0).path("unitPrice").asDouble(), 0.001, "价快照不变");
        assertEquals("测试收货人", after.path("addressSnapshot").path("receiverName").asText(), "地址快照不变");
        assertEquals("测试路 1 号", after.path("addressSnapshot").path("detail").asText());
    }

    @Test
    @DisplayName("取消回补库存：0→40 逐项回补，cancel_time 记录；已支付不可取消 409")
    void cancelRestoresStock() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord7", "SOMSTEST-回补品", 10, 3);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        assertEquals(7, productMapper.selectById(f.productId()).getStock());

        assertEquals(200, postJson("/api/orders/" + orderId + "/cancel", Map.of(), f.token()).path("code").asInt());
        assertEquals(10, productMapper.selectById(f.productId()).getStock(), "取消回补至原库存");
        JsonNode detail = getJson("/api/orders/" + orderId, f.token()).path("data");
        assertEquals(40, detail.path("status").asInt());
        assertFalse(detail.path("timeline").path("cancelTime").asText().isEmpty());

        // 已支付订单取消 → 409（硬验收点）
        OrderFixture f2 = newOrderFixture("SOMSTEST_ord8", "SOMSTEST-禁取消品", 10, 1);
        long paidOrder = placeOrder(f2.token(), f2.addressId(), List.of(f2.cartItemId()));
        postJson("/api/orders/" + paidOrder + "/pay", Map.of(), f2.token());
        JsonNode cancelPaid = postJson("/api/orders/" + paidOrder + "/cancel", Map.of(), f2.token());
        assertEquals(409, cancelPaid.path("code").asInt());
        assertEquals("订单状态已变化，请刷新后重试", cancelPaid.path("msg").asText());
        assertEquals(9, productMapper.selectById(f2.productId()).getStock(), "409 不回补");
    }

    @Test
    @DisplayName("归属与详情：他人订单 404；id 非法 400「订单ID非法」；列表 status 筛选/非法值")
    void ownershipAndList() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord9", "SOMSTEST-归属品", 10, 1);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        insertTestUser("SOMSTEST_ord10");
        String otherToken = loginToken("SOMSTEST_ord10", "test123456");

        JsonNode other = getJson("/api/orders/" + orderId, otherToken);
        assertEquals(404, other.path("code").asInt());
        assertEquals("订单不存在", other.path("msg").asText());
        assertEquals(404, postJson("/api/orders/" + orderId + "/pay", Map.of(), otherToken).path("code").asInt());

        JsonNode zero = getJson("/api/orders/0", f.token());
        assertEquals(400, zero.path("code").asInt());
        assertEquals("订单ID非法", zero.path("msg").asText());
        JsonNode abc = getJson("/api/orders/abc", f.token());
        assertEquals(400, abc.path("code").asInt());
        assertEquals("订单ID非法", abc.path("msg").asText());

        // status 筛选
        assertEquals(1, getJson("/api/orders?status=0", f.token()).path("data").path("total").asLong());
        assertEquals(0, getJson("/api/orders?status=10", f.token()).path("data").path("total").asLong());
        JsonNode badStatus = getJson("/api/orders?status=99", f.token());
        assertEquals(400, badStatus.path("code").asInt());
        assertEquals("状态值非法", badStatus.path("msg").asText());
        assertEquals(400, getJson("/api/orders?page=0", f.token()).path("code").asInt());
        assertEquals(400, getJson("/api/orders?size=51", f.token()).path("code").asInt());
    }

    @Test
    @DisplayName("O-07 v1.1：订单类全动作路径 id 非数字/≤0 统一 400「订单ID非法」（含 admin，先于归属/状态）")
    void invalidIdAllActions() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord12", "SOMSTEST-非法id品", 10, 1);
        String admin = adminToken();
        // 顾客动作：≤0 与非数字
        for (String action : new String[]{"pay", "cancel", "confirm"}) {
            JsonNode zero = postJson("/api/orders/0/" + action, Map.of(), f.token());
            assertEquals(400, zero.path("code").asInt(), action + "@0");
            assertEquals("订单ID非法", zero.path("msg").asText());
            JsonNode abc = postJson("/api/orders/abc/" + action, Map.of(), f.token());
            assertEquals(400, abc.path("code").asInt(), action + "@abc");
            assertEquals("订单ID非法", abc.path("msg").asText());
        }
        // 管理动作：≤0 与非数字
        JsonNode admZero = getJson("/api/admin/orders/0", admin);
        assertEquals(400, admZero.path("code").asInt());
        assertEquals("订单ID非法", admZero.path("msg").asText());
        JsonNode admAbc = getJson("/api/admin/orders/abc", admin);
        assertEquals(400, admAbc.path("code").asInt());
        assertEquals("订单ID非法", admAbc.path("msg").asText());
        JsonNode shipZero = postJson("/api/admin/orders/0/ship", Map.of(), admin);
        assertEquals(400, shipZero.path("code").asInt());
        assertEquals("订单ID非法", shipZero.path("msg").asText());
        JsonNode shipAbc = postJson("/api/admin/orders/abc/ship", Map.of(), admin);
        assertEquals(400, shipAbc.path("code").asInt());
        assertEquals("订单ID非法", shipAbc.path("msg").asText());
        // 先于归属校验：他人 token + 非法 id 仍 400（而非 404）
        insertTestUser("SOMSTEST_ord13");
        String otherToken = loginToken("SOMSTEST_ord13", "test123456");
        JsonNode otherZero = postJson("/api/orders/0/pay", Map.of(), otherToken);
        assertEquals(400, otherZero.path("code").asInt());
        assertEquals("订单ID非法", otherZero.path("msg").asText());
    }

    @Test
    @DisplayName("去重下单：重复 cartItemId 去重处理只扣一次")
    void dedupCartItems() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_ord11", "SOMSTEST-去重品", 10, 2);
        JsonNode json = postJson("/api/orders",
                Map.of("addressId", f.addressId(), "cartItemIds", List.of(f.cartItemId(), f.cartItemId())), f.token());
        assertEquals(200, json.path("code").asInt(), json.toString());
        assertEquals(19.98, json.path("data").path("totalAmount").asDouble(), 0.001, "去重后 1 种×2");
        assertEquals(8, productMapper.selectById(f.productId()).getStock(), "只扣一次");
    }
}