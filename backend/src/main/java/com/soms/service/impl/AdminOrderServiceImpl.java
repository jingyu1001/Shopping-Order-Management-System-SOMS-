package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.soms.common.BusinessException;
import com.soms.common.OrderStatus;
import com.soms.common.PageResult;
import com.soms.common.ResultCode;
import com.soms.dto.query.AdminOrderQuery;
import com.soms.entity.Order;
import com.soms.entity.OrderItem;
import com.soms.entity.User;
import com.soms.mapper.OrderMapper;
import com.soms.mapper.UserMapper;
import com.soms.service.AdminOrderService;
import com.soms.service.OrderAssembler;
import com.soms.vo.AdminOrderDetailVO;
import com.soms.vo.AdminOrderListVO;
import com.soms.vo.OrderDetailVO;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 后台订单服务实现（契约 §4：筛选分页联查用户名/管理视角详情/发货守卫）
 *
 * @author dev-1
 */
@Service
public class AdminOrderServiceImpl implements AdminOrderService {

    /** 404 定稿文案 */
    private static final String MSG_NOT_FOUND = "订单不存在";

    /** 409 统一文案 */
    private static final String MSG_CONFLICT = "订单状态已变化，请刷新后重试";

    private final OrderMapper orderMapper;

    private final UserMapper userMapper;

    private final OrderAssembler orderAssembler;

    public AdminOrderServiceImpl(OrderMapper orderMapper, UserMapper userMapper, OrderAssembler orderAssembler) {
        this.orderMapper = orderMapper;
        this.userMapper = userMapper;
        this.orderAssembler = orderAssembler;
    }

    @Override
    public PageResult<AdminOrderListVO> pageAll(AdminOrderQuery query) {
        if (query.getStatus() != null && !OrderStatus.isValidCode(query.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态值非法");
        }
        String orderNo = trimToNull(query.getOrderNo());
        if (orderNo != null && orderNo.length() > 32) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单号不能超过32个字符");
        }
        String username = trimToNull(query.getUsername());
        if (username != null && username.length() > 20) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户名不能超过20个字符");
        }
        // username 模糊筛选：先查用户 id 集合（两步法，避免跨表 join XML）
        List<Long> userIds = null;
        if (username != null) {
            userIds = userMapper.selectList(Wrappers.<User>lambdaQuery()
                            .like(User::getUsername, username))
                    .stream().map(User::getId).collect(Collectors.toList());
            if (userIds.isEmpty()) {
                return PageResult.of(Collections.emptyList(), 0, query.getPage(), query.getSize());
            }
        }
        LambdaQueryWrapper<Order> wrapper = Wrappers.<Order>lambdaQuery()
                .eq(query.getStatus() != null, Order::getStatus, query.getStatus())
                .eq(orderNo != null, Order::getOrderNo, orderNo)
                .in(userIds != null, Order::getUserId, userIds)
                .orderByDesc(Order::getCreatedAt)
                .orderByDesc(Order::getId);
        Page<Order> page = orderMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        // 批量联查：用户名 + itemCount（避免 N+1）
        Set<Long> pageUserIds = page.getRecords().stream().map(Order::getUserId).collect(Collectors.toSet());
        Map<Long, String> usernames = pageUserIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(pageUserIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername, (a, b) -> a));
        Map<Long, List<OrderItem>> itemsMap = orderAssembler.itemsByOrderIds(
                page.getRecords().stream().map(Order::getId).collect(Collectors.toList()));
        List<AdminOrderListVO> records = page.getRecords().stream().map(order -> {
            AdminOrderListVO vo = AdminOrderListVO.from(order, usernames.get(order.getUserId()));
            vo.setItemCount(itemsMap.getOrDefault(order.getId(), List.of()).stream()
                    .mapToInt(OrderItem::getQuantity).sum());
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public AdminOrderDetailVO getDetail(Long id) {
        checkOrderId(id);
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
        }
        OrderDetailVO base = orderAssembler.assembleDetail(order);
        AdminOrderDetailVO vo = new AdminOrderDetailVO();
        vo.setId(base.getId());
        vo.setOrderNo(base.getOrderNo());
        vo.setStatus(base.getStatus());
        vo.setTotalAmount(base.getTotalAmount());
        vo.setRemark(base.getRemark());
        vo.setAddressSnapshot(base.getAddressSnapshot());
        vo.setItems(base.getItems());
        vo.setTimeline(base.getTimeline());
        vo.setUserId(order.getUserId());
        User user = userMapper.selectById(order.getUserId());
        vo.setUsername(user == null ? null : user.getUsername());
        return vo;
    }

    @Override
    public void ship(Long id) {
        checkOrderId(id);
        // 守卫：仅 10→20，记 ship_time（管理动作，无 user_id 条件）
        int rows = orderMapper.markShipped(id);
        if (rows == 0) {
            Order order = orderMapper.selectById(id);
            if (order == null) {
                throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
            }
            throw new BusinessException(ResultCode.CONFLICT.getCode(), MSG_CONFLICT);
        }
    }

    /** 路径 id 校验（契约 v1.1 §0 O-07 定稿：订单类接口含 admin，先于归属/状态校验） */
    private void checkOrderId(Long id) {
        if (id == null || id < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单ID非法");
        }
    }

    /** trim 后空串视为不筛选 */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}