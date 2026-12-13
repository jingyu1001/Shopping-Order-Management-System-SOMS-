package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.soms.common.BusinessException;
import com.soms.common.OrderStatus;
import com.soms.common.PageResult;
import com.soms.common.ResultCode;
import com.soms.dto.query.OrderQuery;
import com.soms.dto.request.OrderCreateRequest;
import com.soms.entity.Address;
import com.soms.entity.CartItem;
import com.soms.entity.Order;
import com.soms.entity.OrderItem;
import com.soms.entity.Product;
import com.soms.mapper.AddressMapper;
import com.soms.mapper.CartItemMapper;
import com.soms.mapper.OrderItemMapper;
import com.soms.mapper.OrderMapper;
import com.soms.mapper.ProductMapper;
import com.soms.service.OrderAssembler;
import com.soms.service.OrderService;
import com.soms.util.UserContext;
import com.soms.vo.AddressSnapshotVO;
import com.soms.vo.OrderCreateVO;
import com.soms.vo.OrderDetailVO;
import com.soms.vo.OrderListVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单服务实现（契约 §3，全项目业务核心）
 *
 * <p>下单七步事务（§3.1 逐字）：地址归属→上架→库存→当前价总额/订单号→双快照→
 * 条件扣库存（stock>=? 防超卖，0 行回滚）→删购物车项；任一步失败整体回滚。</p>
 *
 * <p>状态守卫：UPDATE WHERE status=旧值（顾客动作带 user_id），影响行数 0 回查区分
 * 404「订单不存在」/409「订单状态已变化，请刷新后重试」；取消事务内逐项回补库存。</p>
 *
 * @author dev-1
 */
@Service
public class OrderServiceImpl implements OrderService {

    /** 404 定稿文案（含他人订单，防探测） */
    private static final String MSG_NOT_FOUND = "订单不存在";

    /** 409 统一文案（契约 §0，本文所有 409 同此） */
    private static final String MSG_CONFLICT = "订单状态已变化，请刷新后重试";

    /** 订单号时间前缀格式 */
    private static final DateTimeFormatter ORDER_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderMapper orderMapper;

    private final OrderItemMapper orderItemMapper;

    private final CartItemMapper cartItemMapper;

    private final ProductMapper productMapper;

    private final AddressMapper addressMapper;

    private final OrderAssembler orderAssembler;

    public OrderServiceImpl(OrderMapper orderMapper, OrderItemMapper orderItemMapper,
                            CartItemMapper cartItemMapper, ProductMapper productMapper,
                            AddressMapper addressMapper, OrderAssembler orderAssembler) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
        this.addressMapper = addressMapper;
        this.orderAssembler = orderAssembler;
    }

    /**
     * 下单结算：七步事务（契约 §3.1）。
     * 并发安全：第 6 步条件扣库存由 InnoDB 行锁串行化，抢空者影响行数 0 → 抛异常整体回滚。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateVO create(OrderCreateRequest request) {
        Long userId = UserContext.getUserId();

        // ── 第 1 步：校验地址归属（不存在/非本人统一 400，契约 §3.1 错误表） ──
        Address address = request.getAddressId() == null ? null : addressMapper.selectById(request.getAddressId());
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "收货地址不存在");
        }

        // ── 第 2 步：查购物车项联查商品（去重后处理；须均为本人条目；商品须上架） ──
        List<Long> cartItemIds = request.getCartItemIds().stream().distinct().collect(Collectors.toList());
        List<CartItem> cartItems = cartItemMapper.selectBatchIds(cartItemIds);
        if (cartItems.size() != cartItemIds.size()
                || cartItems.stream().anyMatch(item -> !item.getUserId().equals(userId))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "购物车条目不存在或已失效");
        }
        // 按购物车项 id 排序，保证明细插入顺序确定（首件=最小 id）
        cartItems.sort(Comparator.comparing(CartItem::getId));
        List<Long> productIds = cartItems.stream().map(CartItem::getProductId).distinct().collect(Collectors.toList());
        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        for (CartItem item : cartItems) {
            Product product = products.get(item.getProductId());
            if (product == null) {
                // 商品已被物理删除（防御；阶段二删除会同步清理购物车）
                throw new BusinessException(ResultCode.BAD_REQUEST, "购物车条目不存在或已失效");
            }
            if (product.getStatus() == null || product.getStatus() != 1) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "商品已下架：" + product.getName());
            }
        }

        // ── 第 3 步：逐项校验库存充足（预检；并发抢空由第 6 步条件更新兜底） ──
        for (CartItem item : cartItems) {
            Product product = products.get(item.getProductId());
            int stock = product.getStock() == null ? 0 : product.getStock();
            if (stock < item.getQuantity()) {
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "库存不足：" + product.getName() + "（当前库存" + stock + "）");
            }
        }

        // ── 第 4 步：按当前价格计算总额 ──
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem item : cartItems) {
            Product product = products.get(item.getProductId());
            totalAmount = totalAmount.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        totalAmount = totalAmount.setScale(2, java.math.RoundingMode.HALF_UP);

        // ── 第 5 步：写 orders（地址 JSON 快照）与 order_item（名/图/价快照） ──
        Order order = new Order();
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING_PAYMENT.getCode());
        order.setTotalAmount(totalAmount);
        order.setAddressSnapshot(orderAssembler.writeSnapshot(AddressSnapshotVO.from(address)));
        order.setRemark(request.getRemark());
        insertOrderWithRetry(order);
        for (CartItem item : cartItems) {
            Product product = products.get(item.getProductId());
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setProductId(product.getId());
            orderItem.setProductName(product.getName());
            orderItem.setProductImage(product.getImageUrl());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setSubtotal(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            orderItemMapper.insert(orderItem);
        }

        // ── 第 6 步：逐项条件扣库存（stock>=qty 防超卖；0 行 → 回查实时库存报错整体回滚） ──
        for (CartItem item : cartItems) {
            Product product = products.get(item.getProductId());
            int rows = productMapper.deductStock(product.getId(), item.getQuantity());
            if (rows == 0) {
                // 当前读（FOR UPDATE）拿实时库存：RR 下普通 SELECT 读快照会拿到旧值
                Integer currentStock = productMapper.selectStockForUpdate(product.getId());
                int stock = currentStock == null ? 0 : currentStock;
                throw new BusinessException(ResultCode.BAD_REQUEST,
                        "库存不足：" + product.getName() + "（当前库存" + stock + "）");
            }
        }

        // ── 第 7 步：删除已下单购物车项 → 提交 ──
        cartItemMapper.deleteBatchIds(cartItemIds);

        // 回读拿 DB 生成的 created_at
        return OrderCreateVO.from(orderMapper.selectById(order.getId()));
    }

    /** 订单号：yyyyMMddHHmmss+6位随机数；唯一索引兜底，冲突重试 1 次，仍冲突抛异常走 500 回滚 */
    private void insertOrderWithRetry(Order order) {
        for (int attempt = 0; attempt < 2; attempt++) {
            order.setOrderNo(LocalDateTime.now().format(ORDER_NO_FORMAT)
                    + ThreadLocalRandom.current().nextInt(100000, 1000000));
            try {
                orderMapper.insert(order);
                return;
            } catch (DuplicateKeyException e) {
                if (attempt == 1) {
                    // 重试后仍冲突：500「服务器繁忙，请稍后重试」（O-03 业务路径），事务回滚
                    throw new IllegalStateException("订单号冲突重试后仍失败", e);
                }
            }
        }
    }

    @Override
    public PageResult<OrderListVO> pageMine(OrderQuery query) {
        if (query.getStatus() != null && !OrderStatus.isValidCode(query.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态值非法");
        }
        LambdaQueryWrapper<Order> wrapper = Wrappers.<Order>lambdaQuery()
                .eq(Order::getUserId, UserContext.getUserId())
                .eq(query.getStatus() != null, Order::getStatus, query.getStatus())
                .orderByDesc(Order::getCreatedAt)
                .orderByDesc(Order::getId);
        Page<Order> page = orderMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, List<OrderItem>> itemsMap = orderAssembler.itemsByOrderIds(
                page.getRecords().stream().map(Order::getId).collect(Collectors.toList()));
        List<OrderListVO> records = page.getRecords().stream().map(order -> {
            OrderListVO vo = OrderListVO.from(order);
            List<OrderItem> items = itemsMap.getOrDefault(order.getId(), List.of());
            vo.setItemCount(items.stream().mapToInt(OrderItem::getQuantity).sum());
            vo.setItemKinds(items.size());
            if (!items.isEmpty()) {
                // items 已按 id 升序（装配器保证），首件=第一条
                vo.setFirstItemName(items.get(0).getProductName());
                vo.setFirstItemImage(items.get(0).getProductImage());
            }
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public OrderDetailVO getDetail(Long id) {
        checkOrderId(id);
        Order order = requireOwned(id);
        return orderAssembler.assembleDetail(order);
    }

    @Override
    public void pay(Long id) {
        checkOrderId(id);
        // 守卫：仅 0→10，记 pay_time
        int rows = orderMapper.markPaid(id, UserContext.getUserId());
        if (rows == 0) {
            throwNotFoundOrConflict(id, UserContext.getUserId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        checkOrderId(id);
        Long userId = UserContext.getUserId();
        // 守卫：仅 0→40，记 cancel_time（已支付及之后不可取消，409 兜底）
        int rows = orderMapper.markCancelled(id, userId);
        if (rows == 0) {
            throwNotFoundOrConflict(id, userId);
        }
        // 事务内按 order_item 逐项回补库存（快照数量；有订单引用的商品不可删除，必然存在）
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, id));
        for (OrderItem item : items) {
            productMapper.restoreStock(item.getProductId(), item.getQuantity());
        }
    }

    @Override
    public void confirm(Long id) {
        checkOrderId(id);
        // 守卫：仅 20→30，记 finish_time
        int rows = orderMapper.markFinished(id, UserContext.getUserId());
        if (rows == 0) {
            throwNotFoundOrConflict(id, UserContext.getUserId());
        }
    }

    /** 路径 id 校验（契约 v1.1 §0 O-07 定稿：非数字/≤0 统一 400，先于归属/状态校验） */
    private void checkOrderId(Long id) {
        if (id == null || id < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单ID非法");
        }
    }

    /** 归属校验：不存在或非本人统一 404（防探测） */
    private Order requireOwned(Long id) {
        Order order = orderMapper.selectById(id);
        if (order == null || !order.getUserId().equals(UserContext.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
        }
        return order;
    }

    /** 守卫 0 行回查：记录不存在/非本人 → 404；状态不符 → 409 统一文案 */
    private void throwNotFoundOrConflict(Long id, Long userId) {
        Order order = id == null ? null : orderMapper.selectById(id);
        if (order == null || (userId != null && !order.getUserId().equals(userId))) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
        }
        throw new BusinessException(ResultCode.CONFLICT.getCode(), MSG_CONFLICT);
    }
}