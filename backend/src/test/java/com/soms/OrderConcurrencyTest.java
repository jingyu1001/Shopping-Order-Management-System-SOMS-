package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.CartItem;
import com.soms.entity.OrderItem;
import com.soms.entity.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 并发抢库存测试（任务单 §1.6：多线程/CountDownLatch 抢最后一件）
 *
 * <p>验证条件扣库存（stock>=qty）+ InnoDB 行锁：一单成功、其余失败整体回滚，
 * 不超卖、失败方购物车保留、成功方购物车清理。</p>
 *
 * @author dev-1
 */
class OrderConcurrencyTest extends AbstractApiTest {

    /** 两用户并发下单同一商品，返回两份响应 */
    private JsonNode[] race(OrderFixture f1, OrderFixture f2) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<JsonNode> t1 = () -> {
            start.await();
            return postJson("/api/orders", Map.of("addressId", f1.addressId(), "cartItemIds", List.of(f1.cartItemId())), f1.token());
        };
        Callable<JsonNode> t2 = () -> {
            start.await();
            return postJson("/api/orders", Map.of("addressId", f2.addressId(), "cartItemIds", List.of(f2.cartItemId())), f2.token());
        };
        Future<JsonNode> r1 = pool.submit(t1);
        Future<JsonNode> r2 = pool.submit(t2);
        start.countDown();
        JsonNode[] results = new JsonNode[]{r1.get(15, TimeUnit.SECONDS), r2.get(15, TimeUnit.SECONDS)};
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        return results;
    }

    @Test
    @DisplayName("抢最后一件：一单 200 一单 400 库存不足，库存=0 不超卖，失败方回滚购物车保留")
    void raceLastOne() throws Exception {
        OrderFixture f1 = newOrderFixture("SOMSTEST_race1", "SOMSTEST-并发品A", 1, 1);
        // 第二用户同商品（不同购物车项）
        Long user2 = insertTestUser("SOMSTEST_race2");
        String token2 = loginToken("SOMSTEST_race2", "test123456");
        Long addr2 = insertTestAddress(user2, 1);
        Long cart2 = addToCart(token2, f1.productId(), 1);
        OrderFixture f2 = new OrderFixture(user2, token2, addr2, f1.productId(), cart2);

        JsonNode[] results = race(f1, f2);
        int success = 0;
        int failed = 0;
        for (JsonNode r : results) {
            if (r.path("code").asInt() == 200) {
                success++;
            } else {
                failed++;
                assertEquals(400, r.path("code").asInt());
                assertTrue(r.path("msg").asText().startsWith("库存不足：SOMSTEST-并发品A"), r.path("msg").asText());
                assertTrue(r.path("msg").asText().contains("当前库存0"), "失败文案带实时库存0：" + r.path("msg").asText());
            }
        }
        assertEquals(1, success, "恰好一单成功");
        assertEquals(1, failed, "恰好一单失败");

        // 不超卖：库存 0，订单明细恰好 1 条
        assertEquals(0, productMapper.selectById(f1.productId()).getStock());
        Long orderItems = orderItemMapper.selectCount(com.baomidou.mybatisplus.core.toolkit.Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getProductId, f1.productId()));
        assertEquals(1, orderItems, "只生成一单明细");

        // 失败方购物车保留（回滚），成功方购物车清理——按最终库存态无法区分谁成功，按购物车存在性断言一方保留一方清理
        boolean cart1Exists = cartItemMapper.selectById(f1.cartItemId()) != null;
        boolean cart2Exists = cartItemMapper.selectById(cart2) != null;
        assertTrue(cart1Exists ^ cart2Exists, "恰好一方购物车保留（失败回滚）另一方清理（成功）");
    }

    @Test
    @DisplayName("库存 3 抢 2+2：一单成功库存剩 1，另一单失败回滚")
    void racePartialStock() throws Exception {
        OrderFixture f1 = newOrderFixture("SOMSTEST_race3", "SOMSTEST-并发品B", 3, 2);
        Long user2 = insertTestUser("SOMSTEST_race4");
        String token2 = loginToken("SOMSTEST_race4", "test123456");
        Long addr2 = insertTestAddress(user2, 1);
        Long cart2 = addToCart(token2, f1.productId(), 2);
        OrderFixture f2 = new OrderFixture(user2, token2, addr2, f1.productId(), cart2);

        JsonNode[] results = race(f1, f2);
        int success = 0;
        for (JsonNode r : results) {
            if (r.path("code").asInt() == 200) {
                success++;
            } else {
                assertEquals(400, r.path("code").asInt());
                assertTrue(r.path("msg").asText().contains("库存不足"), r.path("msg").asText());
            }
        }
        assertEquals(1, success, "3 库存只够一单 2 件");
        assertEquals(1, productMapper.selectById(f1.productId()).getStock(), "剩 1 不超卖");
    }
}