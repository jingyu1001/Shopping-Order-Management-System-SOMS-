package com.soms;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soms.config.JwtProperties;
import com.soms.entity.CartItem;
import com.soms.entity.OrderItem;
import com.soms.entity.Product;
import com.soms.entity.User;
import com.soms.mapper.CartItemMapper;
import com.soms.mapper.CategoryMapper;
import com.soms.mapper.OrderItemMapper;
import com.soms.mapper.ProductMapper;
import com.soms.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 阶段二 API 集成测试基类（真实触库，运行须包含在 resource-mgr 批准的 DQ 窗口内）
 *
 * <p>数据纪律：测试数据一律 SOMSTEST 前缀——用户名用 SOMSTEST_（契约 username 正则
 * ^[A-Za-z0-9_]{4,20}$ 不含连字符），分类/商品/订单号用 SOMSTEST-；
 * 每个测试结束 @AfterEach 清理全部 SOMSTEST 数据，恢复种子基线（2/4/8/1/0/0）。</p>
 *
 * <p>所有子类共享同一 Spring 上下文（无 @MockBean 差异），MockMvc 不占 8080 端口。</p>
 *
 * @author dev-1
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class AbstractApiTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected UserMapper userMapper;

    @Autowired
    protected ProductMapper productMapper;

    @Autowired
    protected CategoryMapper categoryMapper;

    @Autowired
    protected CartItemMapper cartItemMapper;

    @Autowired
    protected OrderItemMapper orderItemMapper;

    @Autowired
    protected com.soms.mapper.AddressMapper addressMapper;

    @Autowired
    protected com.soms.mapper.OrderMapper orderMapper;

    @Autowired
    protected JwtProperties jwtProperties;

    /** 每个测试后清理 SOMSTEST 数据（子→父顺序，含两种前缀写法） */
    @AfterEach
    void cleanupSomstest() {
        jdbc.update("DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE order_no LIKE 'SOMSTEST%' "
                + "OR user_id IN (SELECT id FROM user WHERE username LIKE 'SOMSTEST%')) "
                + "OR product_id IN (SELECT id FROM product WHERE name LIKE 'SOMSTEST%')");
        jdbc.update("DELETE FROM orders WHERE order_no LIKE 'SOMSTEST%' "
                + "OR user_id IN (SELECT id FROM user WHERE username LIKE 'SOMSTEST%')");
        jdbc.update("DELETE FROM address WHERE user_id IN (SELECT id FROM user WHERE username LIKE 'SOMSTEST%')");
        jdbc.update("DELETE FROM cart_item WHERE user_id IN (SELECT id FROM user WHERE username LIKE 'SOMSTEST%') "
                + "OR product_id IN (SELECT id FROM product WHERE name LIKE 'SOMSTEST%')");
        jdbc.update("DELETE FROM product WHERE name LIKE 'SOMSTEST%'");
        jdbc.update("DELETE FROM category WHERE name LIKE 'SOMSTEST%'");
        jdbc.update("DELETE FROM user WHERE username LIKE 'SOMSTEST%'");
    }

    // ---------- HTTP  helpers（HTTP 恒 200，业务断言走 code） ----------

    /** 执行请求并解析 JSON 响应体 */
    protected JsonNode performJson(RequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    protected JsonNode getJson(String url, String token) throws Exception {
        return performJson(withToken(MockMvcRequestBuilders.get(url), token));
    }

    protected JsonNode postJson(String url, Object body, String token) throws Exception {
        return performJson(withToken(MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)), token));
    }

    protected JsonNode putJson(String url, Object body, String token) throws Exception {
        return performJson(withToken(MockMvcRequestBuilders.put(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)), token));
    }

    protected JsonNode deleteJson(String url, String token) throws Exception {
        return performJson(withToken(MockMvcRequestBuilders.delete(url), token));
    }

    private RequestBuilder withToken(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                                     String token) {
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    // ---------- 数据构造 helpers ----------

    /** API 注册 SOMSTEST 用户，返回 userId */
    protected Long registerOk(String username, String password) throws Exception {
        JsonNode json = postJson("/api/auth/register",
                Map.of("username", username, "password", password, "confirmPassword", password), null);
        assertEquals(200, json.path("code").asInt(), "注册应成功：" + json);
        return json.path("data").path("userId").asLong();
    }

    /** API 登录取 token */
    protected String loginToken(String username, String password) throws Exception {
        JsonNode json = postJson("/api/auth/login", Map.of("username", username, "password", password), null);
        assertEquals(200, json.path("code").asInt(), "登录应成功：" + json);
        return json.path("data").path("token").asText();
    }

    /** 管理员 token（种子 admin/admin123） */
    protected String adminToken() throws Exception {
        return loginToken("admin", "admin123");
    }

    /** 直接入库构造 SOMSTEST 用户（密码 test123456），返回 userId */
    protected Long insertTestUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(new BCryptPasswordEncoder().encode("test123456"));
        user.setNickname("测试用户");
        user.setRole(0);
        user.setStatus(1);
        userMapper.insert(user);
        return user.getId();
    }

    /** 直接入库构造 SOMSTEST 商品，返回实体 */
    protected Product insertTestProduct(String name, int status, long categoryId) {
        Product product = new Product();
        product.setCategoryId(categoryId);
        product.setName(name);
        product.setDescription("测试描述");
        product.setPrice(new BigDecimal("9.99"));
        product.setStock(10);
        product.setImageUrl("");
        product.setStatus(status);
        productMapper.insert(product);
        return product;
    }

    /** 构造 SOMSTEST 订单+明细引用指定商品（删除拦截测试用） */
    protected void insertOrderRef(Long userId, Long productId, String orderNo) {
        jdbc.update("INSERT INTO orders (order_no, user_id, status, total_amount, address_snapshot) VALUES (?, ?, 0, 0.01, '{}')",
                orderNo, userId);
        Long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE order_no = ?", Long.class, orderNo);
        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setProductId(productId);
        item.setProductName("快照商品名");
        item.setProductImage("");
        item.setUnitPrice(new BigDecimal("9.99"));
        item.setQuantity(1);
        item.setSubtotal(new BigDecimal("9.99"));
        orderItemMapper.insert(item);
    }

    /** 构造 SOMSTEST 购物车项引用指定商品 */
    protected void insertCartRef(Long userId, Long productId) {
        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setProductId(productId);
        item.setQuantity(1);
        cartItemMapper.insert(item);
    }

    /** 禁用指定用户（登录 403 测试用） */
    protected void disableUser(String username) {
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getUsername, username)
                .set(User::getStatus, 0));
    }

    /** 直接入库构造 SOMSTEST 地址，返回地址 id */
    protected Long insertTestAddress(Long userId, int isDefault) {
        com.soms.entity.Address address = new com.soms.entity.Address();
        address.setUserId(userId);
        address.setReceiverName("测试收货人");
        address.setReceiverPhone("13800000000");
        address.setProvince("广东省");
        address.setCity("广州市");
        address.setDistrict("天河区");
        address.setDetail("测试路 1 号");
        address.setIsDefault(isDefault);
        addressMapper.insert(address);
        return address.getId();
    }

    /** API 加购，返回购物车项 id */
    protected Long addToCart(String token, Long productId, int quantity) throws Exception {
        JsonNode json = postJson("/api/cart/items", Map.of("productId", productId, "quantity", quantity), token);
        assertEquals(200, json.path("code").asInt(), "加购应成功：" + json);
        return json.path("data").path("id").asLong();
    }

    /** API 快捷下单，返回订单 id */
    protected Long placeOrder(String token, Long addressId, java.util.List<Long> cartItemIds) throws Exception {
        JsonNode json = postJson("/api/orders", Map.of("addressId", addressId, "cartItemIds", cartItemIds), token);
        assertEquals(200, json.path("code").asInt(), "下单应成功：" + json);
        return json.path("data").path("orderId").asLong();
    }

    /** 构造完整下单前置：SOMSTEST 用户+地址+商品+购物车项，返回 [userId, token, addressId, productId, cartItemId] 上下文 */
    protected OrderFixture newOrderFixture(String username, String productName, int stock, int quantity) throws Exception {
        Long userId = insertTestUser(username);
        String token = loginToken(username, "test123456");
        Long addressId = insertTestAddress(userId, 1);
        Product product = insertTestProduct(productName, 1, 1);
        productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, product.getId())
                .set(Product::getStock, stock));
        Long cartItemId = addToCart(token, product.getId(), quantity);
        return new OrderFixture(userId, token, addressId, product.getId(), cartItemId);
    }

    /** 下单前置上下文 */
    protected record OrderFixture(Long userId, String token, Long addressId, Long productId, Long cartItemId) {
    }
}