package com.soms;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.Order;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统计仪表盘测试（契约 §2：7 字段独立 SQL 对账/空库边界/零值补齐/下单日时间轴/userCount 不含管理员）
 *
 * <p>对账方法：测试内用 JdbcTemplate 独立书写口径 SQL（与 Mapper 的 CASE WHEN 合并式不同写法），
 * 逐字段断言 API 返回 == 独立 SQL 结果。</p>
 *
 * @author dev-1
 */
class AdminStatsApiTest extends AbstractApiTest {

    /** 独立 SQL 对账：7 字段逐一比对 */
    private void reconcileWithIndependentSql(JsonNode data) {
        Long todayCount = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE created_at >= CURDATE()", Long.class);
        BigDecimal todaySales = jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders WHERE created_at >= CURDATE() AND status IN (10, 20, 30)", BigDecimal.class);
        Long totalCount = jdbc.queryForObject("SELECT COUNT(*) FROM orders", Long.class);
        BigDecimal totalSales = jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_amount), 0) FROM orders WHERE status IN (10, 20, 30)", BigDecimal.class);
        Long productCount = jdbc.queryForObject("SELECT COUNT(*) FROM product", Long.class);
        Long userCount = jdbc.queryForObject("SELECT COUNT(*) FROM user WHERE role = 0", Long.class);

        assertEquals(todayCount, data.path("todayOrderCount").asLong(), "todayOrderCount 对账");
        assertEquals(0, todaySales.compareTo(data.path("todaySales").decimalValue()), "todaySales 对账");
        assertEquals(totalCount, data.path("totalOrderCount").asLong(), "totalOrderCount 对账");
        assertEquals(0, totalSales.compareTo(data.path("totalSales").decimalValue()), "totalSales 对账");
        assertEquals(productCount, data.path("productCount").asLong(), "productCount 对账（含下架）");
        assertEquals(userCount, data.path("userCount").asLong(), "userCount 对账（不含管理员）");

        // 状态分布：5 项按码升序 + 中文标签 + 逐状态独立 COUNT 对账
        JsonNode dist = data.path("statusDistribution");
        assertEquals(5, dist.size());
        int[] codes = {0, 10, 20, 30, 40};
        String[] names = {"待支付", "已支付", "已发货", "已完成", "已取消"};
        for (int i = 0; i < 5; i++) {
            assertEquals(codes[i], dist.get(i).path("status").asInt(), "按码升序");
            assertEquals(names[i], dist.get(i).path("statusName").asText(), "中文标签");
            Long cnt = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE status = ?", Long.class, codes[i]);
            assertEquals(cnt, dist.get(i).path("count").asLong(), "status=" + codes[i] + " 计数对账");
        }
    }

    /** 造 5 状态订单（各 1 件 9.99），返回订单 id 数组 */
    private long[] fiveStatusOrders() throws Exception {
        OrderFixture f = newOrderFixture("SOMSTEST_stats1", "SOMSTEST-统计品", 100, 1);
        long[] ids = new long[5];
        int[] statuses = {0, 10, 20, 30, 40};
        for (int i = 0; i < 5; i++) {
            Long cartId = addToCart(f.token(), f.productId(), 1);
            ids[i] = placeOrder(f.token(), f.addressId(), List.of(cartId));
            orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                    .eq(Order::getId, ids[i]).set(Order::getStatus, statuses[i]));
        }
        return ids;
    }

    @Test
    @DisplayName("空库边界：无订单时订单类字段全 0、分布 5 项零值补齐，不 500；随后造数对账")
    void emptyBoundaryThenReconcile() throws Exception {
        String admin = adminToken();
        // 前置：@AfterEach 保证订单表空（种子无订单）
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM orders", Long.class));
        JsonNode empty = getJson("/api/admin/stats/overview", admin);
        assertEquals(200, empty.path("code").asInt(), "空库不 500");
        JsonNode data = empty.path("data");
        assertEquals(0, data.path("todayOrderCount").asLong());
        assertEquals(0, data.path("todaySales").asDouble(), 0.001);
        assertEquals(0, data.path("totalOrderCount").asLong());
        assertEquals(0, data.path("totalSales").asDouble(), 0.001);
        assertEquals(5, data.path("statusDistribution").size(), "零值补齐 5 项");
        for (JsonNode d : data.path("statusDistribution")) {
            assertEquals(0, d.path("count").asLong());
        }
        reconcileWithIndependentSql(data);

        // 造 5 状态订单后全字段对账
        fiveStatusOrders();
        JsonNode mixed = getJson("/api/admin/stats/overview", admin).path("data");
        reconcileWithIndependentSql(mixed);
        assertEquals(5, mixed.path("todayOrderCount").asLong(), "今日全部状态含已取消");
        assertEquals(29.97, mixed.path("todaySales").asDouble(), 0.001, "今日销售额仅 10/20/30 三单 9.99×3");
        assertEquals(29.97, mixed.path("totalSales").asDouble(), 0.001);
        for (JsonNode d : mixed.path("statusDistribution")) {
            assertEquals(1, d.path("count").asLong(), "每状态恰 1 单");
        }
    }

    @Test
    @DisplayName("时间轴=下单日：昨日下单今日支付的订单不计今日销售，计入累计")
    void salesAxisIsOrderDate() throws Exception {
        String admin = adminToken();
        long[] ids = fiveStatusOrders();
        // 把已支付单（status=10）的 created_at 改为昨日（模拟昨日下单今日支付）
        jdbc.update("UPDATE orders SET created_at = DATE_SUB(NOW(), INTERVAL 1 DAY), pay_time = NOW() WHERE id = ?", ids[1]);
        JsonNode data = getJson("/api/admin/stats/overview", admin).path("data");
        assertEquals(4, data.path("todayOrderCount").asLong(), "昨日下单不计今日下单数");
        assertEquals(19.98, data.path("todaySales").asDouble(), 0.001, "昨日单不计今日销售额（不用 pay_time）");
        assertEquals(29.97, data.path("totalSales").asDouble(), 0.001, "累计仍计入");
        reconcileWithIndependentSql(data);
    }

    @Test
    @DisplayName("userCount 不含管理员；productCount 含下架；新增顾客实时计入")
    void countsSemantics() throws Exception {
        String admin = adminToken();
        Long before = jdbc.queryForObject("SELECT COUNT(*) FROM user WHERE role = 0", Long.class);
        // 新增管理员不影响 userCount
        Long admId = insertTestUser("SOMSTEST_stats2");
        userMapper.update(null, Wrappers.<com.soms.entity.User>lambdaUpdate()
                .eq(com.soms.entity.User::getId, admId).set(com.soms.entity.User::getRole, 1));
        JsonNode afterAdmin = getJson("/api/admin/stats/overview", admin).path("data");
        assertEquals(before, afterAdmin.path("userCount").asLong(), "管理员不计入 userCount");
        // 新增顾客计入
        insertTestUser("SOMSTEST_stats3");
        JsonNode afterCustomer = getJson("/api/admin/stats/overview", admin).path("data");
        assertEquals(before + 1, afterCustomer.path("userCount").asLong());
        // 下架商品计入 productCount
        Long productsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM product", Long.class);
        insertTestProduct("SOMSTEST-统计下架品", 0, 1);
        JsonNode afterProduct = getJson("/api/admin/stats/overview", admin).path("data");
        assertEquals(productsBefore + 1, afterProduct.path("productCount").asLong(), "含下架");
        reconcileWithIndependentSql(afterProduct);
    }

    @Test
    @DisplayName("权限：顾客 403「无管理员权限」；未登录 401")
    void permission() throws Exception {
        String customer = loginToken("demo", "demo123");
        JsonNode forbidden = getJson("/api/admin/stats/overview", customer);
        assertEquals(403, forbidden.path("code").asInt());
        assertEquals("无管理员权限", forbidden.path("msg").asText());
        assertEquals(401, getJson("/api/admin/stats/overview", null).path("code").asInt());
    }
}