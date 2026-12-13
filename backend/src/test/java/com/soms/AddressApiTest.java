package com.soms;

import com.fasterxml.jackson.databind.JsonNode;
import com.soms.entity.Address;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 收货地址测试（契约 §1：默认唯一事务/上限 20/归属 404/删默认不补设/幂等）
 *
 * @author dev-1
 */
class AddressApiTest extends AbstractApiTest {

    private Map<String, Object> validBody() {
        Map<String, Object> body = new HashMap<>();
        body.put("receiverName", "测试收货人");
        body.put("receiverPhone", "13812345678");
        body.put("province", "广东省");
        body.put("city", "广州市");
        body.put("district", "天河区");
        body.put("detail", "测试路 1 号");
        return body;
    }

    @Test
    @DisplayName("新增+列表：默认优先、updatedAt 降序，字段齐全")
    void createAndList() throws Exception {
        Long userId = insertTestUser("SOMSTEST_addr1");
        String token = loginToken("SOMSTEST_addr1", "test123456");
        JsonNode created = postJson("/api/addresses", validBody(), token);
        assertEquals(200, created.path("code").asInt(), created.toString());
        assertEquals(0, created.path("data").path("isDefault").asInt(), "缺省非默认");

        Map<String, Object> defaultBody = validBody();
        defaultBody.put("isDefault", 1);
        postJson("/api/addresses", defaultBody, token);

        JsonNode list = getJson("/api/addresses", token);
        assertEquals(200, list.path("code").asInt());
        assertEquals(2, list.path("data").size());
        assertEquals(1, list.path("data").get(0).path("isDefault").asInt(), "默认排最前");
        assertTrue(list.path("data").get(0).has("createdAt"));
        assertTrue(list.path("data").get(0).has("updatedAt"));
    }

    @Test
    @DisplayName("默认唯一事务：新增/修改/设默认均清他设己，至多一个 1")
    void defaultUniqueTransaction() throws Exception {
        Long userId = insertTestUser("SOMSTEST_addr2");
        String token = loginToken("SOMSTEST_addr2", "test123456");
        Long a1 = insertTestAddress(userId, 1);
        Long a2 = insertTestAddress(userId, 0);
        Long a3 = insertTestAddress(userId, 0);

        // 设 a2 默认 → a1 清零
        assertEquals(200, putJson("/api/addresses/" + a2 + "/default", Map.of(), token).path("code").asInt());
        assertEquals(1, addressMapper.selectById(a2).getIsDefault());
        assertEquals(0, addressMapper.selectById(a1).getIsDefault());

        // 幂等：再设 a2 直接 200
        assertEquals(200, putJson("/api/addresses/" + a2 + "/default", Map.of(), token).path("code").asInt());

        // 修改 a3 带 isDefault=1 → a2 清零
        Map<String, Object> body = validBody();
        body.put("isDefault", 1);
        assertEquals(200, putJson("/api/addresses/" + a3, body, token).path("code").asInt());
        assertEquals(1, addressMapper.selectById(a3).getIsDefault());
        assertEquals(0, addressMapper.selectById(a2).getIsDefault());

        // 全库本人默认数恒 ≤1
        Long defaults = addressMapper.selectCount(com.baomidou.mybatisplus.core.toolkit.Wrappers.<Address>lambdaQuery()
                .eq(Address::getUserId, userId).eq(Address::getIsDefault, 1));
        assertEquals(1, defaults);
    }

    @Test
    @DisplayName("上限 20：第 21 条 → 400 定稿文案")
    void maxTwentyAddresses() throws Exception {
        Long userId = insertTestUser("SOMSTEST_addr3");
        String token = loginToken("SOMSTEST_addr3", "test123456");
        for (int i = 0; i < 20; i++) {
            insertTestAddress(userId, 0);
        }
        JsonNode json = postJson("/api/addresses", validBody(), token);
        assertEquals(400, json.path("code").asInt());
        assertEquals("收货地址数量已达上限（20条）", json.path("msg").asText());
    }

    @Test
    @DisplayName("校验：电话格式/收货人空白 → 400 字段消息")
    void validation() throws Exception {
        insertTestUser("SOMSTEST_addr4");
        String token = loginToken("SOMSTEST_addr4", "test123456");
        Map<String, Object> badPhone = validBody();
        badPhone.put("receiverPhone", "12345");
        JsonNode r1 = postJson("/api/addresses", badPhone, token);
        assertEquals(400, r1.path("code").asInt());
        assertEquals("收货电话格式不正确", r1.path("msg").asText());

        Map<String, Object> blankName = validBody();
        blankName.put("receiverName", "  ");
        assertEquals(400, postJson("/api/addresses", blankName, token).path("code").asInt());
    }

    @Test
    @DisplayName("归属：他人地址修改/删除/设默认/下单引用均拒绝（404/400 防探测）")
    void ownershipGuard() throws Exception {
        Long owner = insertTestUser("SOMSTEST_addr5");
        Long other = insertTestUser("SOMSTEST_addr6");
        String otherToken = loginToken("SOMSTEST_addr6", "test123456");
        Long addressId = insertTestAddress(owner, 1);

        JsonNode update = putJson("/api/addresses/" + addressId, validBody(), otherToken);
        assertEquals(404, update.path("code").asInt());
        assertEquals("收货地址不存在", update.path("msg").asText());
        assertEquals(404, deleteJson("/api/addresses/" + addressId, otherToken).path("code").asInt());
        assertEquals(404, putJson("/api/addresses/" + addressId + "/default", Map.of(), otherToken).path("code").asInt());
        // 不存在的地址同样 404 同文案（防探测：不区分不存在与不属于本人）
        assertEquals(404, deleteJson("/api/addresses/999999", otherToken).path("code").asInt());
    }

    @Test
    @DisplayName("删除：成功；删默认不自动补设；不影响订单快照（快照测试见 OrderApiTest）")
    void deleteNoAutoDefault() throws Exception {
        Long userId = insertTestUser("SOMSTEST_addr7");
        String token = loginToken("SOMSTEST_addr7", "test123456");
        Long a1 = insertTestAddress(userId, 1);
        Long a2 = insertTestAddress(userId, 0);
        assertEquals(200, deleteJson("/api/addresses/" + a1, token).path("code").asInt());
        assertEquals(0, addressMapper.selectById(a2).getIsDefault(), "删默认不补设");
        assertEquals(404, deleteJson("/api/addresses/" + a1, token).path("code").asInt(), "重复删除 404");
    }

    @Test
    @DisplayName("未登录 → 401")
    void noToken401() throws Exception {
        assertEquals(401, getJson("/api/addresses", null).path("code").asInt());
    }
}