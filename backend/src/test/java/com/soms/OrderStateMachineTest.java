package com.soms;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.Order;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 订单状态机非法流转全矩阵测试（契约 §5：迁移仅 0→10/0→40/10→20/20→30；终态无出边）
 *
 * <p>每个动作对全部 5 个状态逐一断言：合法迁移 200，非法统一 409 定稿文案；
 * 重复支付/重复发货 409；完整合法链 0→10→20→30 时间线齐全。</p>
 *
 * @author dev-1
 */
class OrderStateMachineTest extends AbstractApiTest {

    private static final String MSG_CONFLICT = "订单状态已变化，请刷新后重试";

    /** 构造指定状态的订单（每次新建购物车项——下单第 7 步会消费购物车项，不可复用） */
    private long orderWithStatus(OrderFixture f, int status) throws Exception {
        Long cartItemId = addToCart(f.token(), f.productId(), 1);
        long orderId = placeOrder(f.token(), f.addressId(), List.of(cartItemId));
        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, orderId).set(Order::getStatus, status));
        return orderId;
    }

    @Test
    @DisplayName("pay 矩阵：仅 0→10 合法；10/20/30/40 全 409（含重复支付）")
    void payMatrix() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_sm1", "SOMSTEST-矩阵pay", 100, 1);
        // 合法：0→10
        long ok = orderWithStatus(f, 0);
        assertEquals(200, postJson("/api/orders/" + ok + "/pay", Map.of(), f.token()).path("code").asInt());
        // 重复支付 409
        JsonNode dup = postJson("/api/orders/" + ok + "/pay", Map.of(), f.token());
        assertEquals(409, dup.path("code").asInt());
        assertEquals(MSG_CONFLICT, dup.path("msg").asText());
        // 非法状态全矩阵
        for (int status : new int[]{10, 20, 30, 40}) {
            long id = orderWithStatus(f, status);
            JsonNode r = postJson("/api/orders/" + id + "/pay", Map.of(), f.token());
            assertEquals(409, r.path("code").asInt(), "pay@status=" + status);
            assertEquals(MSG_CONFLICT, r.path("msg").asText());
        }
    }

    @Test
    @DisplayName("cancel 矩阵：仅 0→40 合法；10/20/30/40 全 409（已支付后不可取消）")
    void cancelMatrix() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_sm2", "SOMSTEST-矩阵cancel", 100, 1);
        long ok = orderWithStatus(f, 0);
        assertEquals(200, postJson("/api/orders/" + ok + "/cancel", Map.of(), f.token()).path("code").asInt());
        for (int status : new int[]{10, 20, 30, 40}) {
            long id = orderWithStatus(f, status);
            JsonNode r = postJson("/api/orders/" + id + "/cancel", Map.of(), f.token());
            assertEquals(409, r.path("code").asInt(), "cancel@status=" + status);
            assertEquals(MSG_CONFLICT, r.path("msg").asText());
        }
    }

    @Test
    @DisplayName("confirm 矩阵：仅 20→30 合法；0/10/30/40 全 409")
    void confirmMatrix() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_sm3", "SOMSTEST-矩阵confirm", 100, 1);
        long ok = orderWithStatus(f, 20);
        assertEquals(200, postJson("/api/orders/" + ok + "/confirm", Map.of(), f.token()).path("code").asInt());
        for (int status : new int[]{0, 10, 30, 40}) {
            long id = orderWithStatus(f, status);
            JsonNode r = postJson("/api/orders/" + id + "/confirm", Map.of(), f.token());
            assertEquals(409, r.path("code").asInt(), "confirm@status=" + status);
            assertEquals(MSG_CONFLICT, r.path("msg").asText());
        }
    }

    @Test
    @DisplayName("ship 矩阵：仅 10→20 合法；0/20/30/40 全 409（含重复发货）")
    void shipMatrix() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_sm4", "SOMSTEST-矩阵ship", 100, 1);
        String admin = adminToken();
        long ok = orderWithStatus(f, 10);
        assertEquals(200, postJson("/api/admin/orders/" + ok + "/ship", Map.of(), admin).path("code").asInt());
        JsonNode dup = postJson("/api/admin/orders/" + ok + "/ship", Map.of(), admin);
        assertEquals(409, dup.path("code").asInt(), "重复发货 409");
        assertEquals(MSG_CONFLICT, dup.path("msg").asText());
        for (int status : new int[]{0, 20, 30, 40}) {
            long id = orderWithStatus(f, status);
            JsonNode r = postJson("/api/admin/orders/" + id + "/ship", Map.of(), admin);
            assertEquals(409, r.path("code").asInt(), "ship@status=" + status);
            assertEquals(MSG_CONFLICT, r.path("msg").asText());
        }
    }

    @Test
    @DisplayName("完整合法链 0→10→20→30：四时间齐全，终态后全动作 409")
    void fullLegalChain() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_sm5", "SOMSTEST-全链品", 10, 1);
        String admin = adminToken();
        long orderId = placeOrder(f.token(), f.addressId(), List.of(f.cartItemId()));
        assertEquals(200, postJson("/api/orders/" + orderId + "/pay", Map.of(), f.token()).path("code").asInt());
        assertEquals(200, postJson("/api/admin/orders/" + orderId + "/ship", Map.of(), admin).path("code").asInt());
        assertEquals(200, postJson("/api/orders/" + orderId + "/confirm", Map.of(), f.token()).path("code").asInt());

        JsonNode detail = getJson("/api/orders/" + orderId, f.token()).path("data");
        assertEquals(30, detail.path("status").asInt());
        JsonNode timeline = detail.path("timeline");
        assertFalse(timeline.path("createdAt").asText().isEmpty());
        assertFalse(timeline.path("payTime").asText().isEmpty());
        assertFalse(timeline.path("shipTime").asText().isEmpty());
        assertFalse(timeline.path("finishTime").asText().isEmpty());
        assertEquals(true, timeline.path("cancelTime").isNull());

        // 终态 30 无出边
        assertEquals(409, postJson("/api/orders/" + orderId + "/pay", Map.of(), f.token()).path("code").asInt());
        assertEquals(409, postJson("/api/orders/" + orderId + "/cancel", Map.of(), f.token()).path("code").asInt());
        assertEquals(409, postJson("/api/orders/" + orderId + "/confirm", Map.of(), f.token()).path("code").asInt());
        assertEquals(409, postJson("/api/admin/orders/" + orderId + "/ship", Map.of(), admin).path("code").asInt());
    }

    @Test
    @DisplayName("守卫 0 行回查：不存在订单 404「订单不存在」（区别于 409）")
    void notFoundVsConflict() throws Exception {
        insertTestUser("SOMSTEST_sm6");
        String token = loginToken("SOMSTEST_sm6", "test123456");
        JsonNode r = postJson("/api/orders/999999/pay", Map.of(), token);
        assertEquals(404, r.path("code").asInt());
        assertEquals("订单不存在", r.path("msg").asText());
        assertEquals(404, postJson("/api/admin/orders/999999/ship", Map.of(), adminToken()).path("code").asInt());
    }
}