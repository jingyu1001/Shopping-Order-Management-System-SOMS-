package com.soms.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soms.entity.Order;
import com.soms.entity.OrderItem;
import com.soms.mapper.OrderItemMapper;
import com.soms.vo.AddressSnapshotVO;
import com.soms.vo.OrderDetailVO;
import com.soms.vo.OrderItemVO;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单装配器：快照 JSON 解析 + 明细批量联查（顾客/管理详情共用）
 *
 * @author dev-1
 */
@Component
public class OrderAssembler {

    private final OrderItemMapper orderItemMapper;

    private final ObjectMapper objectMapper;

    public OrderAssembler(OrderItemMapper orderItemMapper, ObjectMapper objectMapper) {
        this.orderItemMapper = orderItemMapper;
        this.objectMapper = objectMapper;
    }

    /** 组装详情：基本信息 + 地址快照（JSON 反序列化）+ 明细快照（id 升序=首件在前）+ 时间线 */
    public OrderDetailVO assembleDetail(Order order) {
        OrderDetailVO vo = OrderDetailVO.base(order);
        vo.setAddressSnapshot(parseSnapshot(order.getAddressSnapshot()));
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getId));
        vo.setItems(items.stream().map(OrderItemVO::from).collect(Collectors.toList()));
        return vo;
    }

    /** 地址快照 JSON → 对象；解析失败属数据损坏，抛运行时异常走 500 繁忙文案 */
    public AddressSnapshotVO parseSnapshot(String json) {
        try {
            return objectMapper.readValue(json, AddressSnapshotVO.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("地址快照解析失败", e);
        }
    }

    /** 地址对象 → JSON（下单时写入 orders.address_snapshot） */
    public String writeSnapshot(AddressSnapshotVO snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("地址快照序列化失败", e);
        }
    }

    /** 批量查明细按订单分组（列表 itemCount/itemKinds/首件装配用，避免 N+1） */
    public Map<Long, List<OrderItem>> itemsByOrderIds(Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .in(OrderItem::getOrderId, orderIds)
                .orderByAsc(OrderItem::getId));
        return items.stream().collect(Collectors.groupingBy(OrderItem::getOrderId));
    }
}