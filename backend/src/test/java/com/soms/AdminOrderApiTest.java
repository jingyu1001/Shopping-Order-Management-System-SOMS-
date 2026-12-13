package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 后台订单测试（契约 §4：筛选分页联查用户名/管理视角详情/发货守卫/顾客 403）
 *
 * @author dev-1
 */
class AdminOrderApiTest extends AbstractApiTest {

    @Test
    @DisplayName("列表：联查 username/itemCount/payTime/shipTime；status/orderNo 精确/username 模糊筛选")
    void listAndFilters() throws Exception {
        OrderFixture f1 = newOrderFixture("SOMSTEST_adm1", "SOMSTEST-后台品A", 10, 2);
        long o1 = placeOrder(f1.token(), f1.addressId(), List.of(f1.cartItemId()));
        OrderFixture f2 = newOrderFixture("SOMSTEST_adm2", "SOMSTEST-后台品B", 10, 1);
        long o2 = placeOrder(f2.token(), f2.addressId(), List.of(f2.cartItemId()));
        // o1 支付+发货，o2 待支付
        String admin = adminToken();
        postJson("/api/orders/" + o1 + "/pay", Map.of(), f1.token());
        postJson("/api/admin/orders/" + o1 + "/ship", Map.of(), admin);

        JsonNode all = getJson("/api/admin/orders?size=50", admin).path("data");
        assertTrue(all.path("total").asLong() >= 2);
        JsonNode rec1 = null;
        for (JsonNode r : all.path("records")) {
            if (r.path("id").asLong() == o1) {
                rec1 = r;
            }
        }
        assertFalse(rec1 == null);
        assertEquals("SOMSTEST_adm1", rec1.path("username").asText(), "联查用户名");
        assertEquals(f1.userId(), rec1.path("userId").asLong());
        assertEquals(2, rec1.path("itemCount").asInt());
        assertEquals(20, rec1.path("status").asInt());
        assertFalse(rec1.path("payTime").asText().isEmpty());
        assertFalse(rec1.path("shipTime").asText().isEmpty());

        // status 筛选
        JsonNode pending = getJson("/api/admin/orders?status=0&size=50", admin).path("data");
        for (JsonNode r : pending.path("records")) {
            assertEquals(0, r.path("status").asInt());
        }
        assertTrue(pending.path("total").asLong() >= 1);

        // orderNo 精确匹配
        String orderNo = rec1.path("orderNo").asText();
        JsonNode byNo = getJson("/api/admin/orders?orderNo=" + orderNo, admin).path("data");
        assertEquals(1, byNo.path("total").asLong());
        assertEquals(o1, byNo.path("records").get(0).path("id").asLong());

        // username 模糊匹配
        JsonNode byUser = getJson("/api/admin/orders?username=SOMSTEST_adm", admin).path("data");
        assertTrue(byUser.path("total").asLong() >= 2);
        JsonNode noMatch = getJson("/api/admin/orders?username=SOMSTEST_nomatch", admin).path("data");
        assertEquals(0, noMatch.path("total").asLong(), "无匹配空 records");
    }

    @Test
    @DisplayName("参数校验：status 非法/orderNo 超 32/username 超 20 → 400")
    void paramValidation() throws Exception {
        String admin = adminToken();
        JsonNode badStatus = getJson("/api/admin/orders?status=99", admin);
        assertEquals(400, badStatus.path("code").asInt());
        assertEquals("状态值非法", badStatus.path("msg").asText());
        assertEquals(400, getJson("/api/admin/orders?orderNo=" + "1".repeat(33), admin).path("code").asInt());
        assertEquals(400, getJson("/api/admin/orders?username=" + "u".repeat(21), admin).path("code").asInt());
        assertEquals(400, getJson("/api/admin/orders?page=0", admin).path("code").asInt());
    }

    @Test
    @DisplayName("详情：顾客全字段 + userId/username；404「订单不存在」")
    void adminDetail() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_adm3", "SOMSTEST-后台详情品", 10, 1);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        String admin = adminToken();
        JsonNode json = getJson("/api/admin/orders/" + orderId, admin);
        assertEquals(200, json.path("code").asInt());
        JsonNode data = json.path("data");
        assertEquals(f.userId(), data.path("userId").asLong());
        assertEquals("SOMSTEST_adm3", data.path("username").asText());
        assertEquals("测试收货人", data.path("addressSnapshot").path("receiverName").asText());
        assertEquals(1, data.path("items").size());
        assertTrue(data.path("timeline").has("createdAt"));

        JsonNode notFound = getJson("/api/admin/orders/999999", admin);
        assertEquals(404, notFound.path("code").asInt());
        assertEquals("订单不存在", notFound.path("msg").asText());
    }

    @Test
    @DisplayName("发货：仅已支付可发（10→20 记 ship_time）；未支付 409；顾客 403")
    void shipGuard() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_adm4", "SOMSTEST-发货品", 10, 1);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        String admin = adminToken();

        // 未支付发货 → 409
        JsonNode unpaid = postJson("/api/admin/orders/" + orderId + "/ship", Map.of(), admin);
        assertEquals(409, unpaid.path("code").asInt());
        assertEquals("订单状态已变化，请刷新后重试", unpaid.path("msg").asText());

        // 支付后发货 → 200，ship_time 记录
        postJson("/api/orders/" + orderId + "/pay", Map.of(), f.token());
        assertEquals(200, postJson("/api/admin/orders/" + orderId + "/ship", Map.of(), admin).path("code").asInt());
        JsonNode detail = getJson("/api/admin/orders/" + orderId, admin).path("data");
        assertEquals(20, detail.path("status").asInt());
        assertFalse(detail.path("timeline").path("shipTime").asText().isEmpty());

        // 顾客访问后台订单 → 403
        JsonNode forbidden = getJson("/api/admin/orders", f.token());
        assertEquals(403, forbidden.path("code").asInt());
        assertEquals("无管理员权限", forbidden.path("msg").asText());
        assertEquals(403, postJson("/api/admin/orders/" + orderId + "/ship", Map.of(), f.token()).path("code").asInt());
    }
}