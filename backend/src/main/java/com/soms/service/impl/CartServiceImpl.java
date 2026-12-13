package com.soms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.common.BusinessException;
import com.soms.common.ResultCode;
import com.soms.dto.request.CartAddRequest;
import com.soms.dto.request.CartUpdateRequest;
import com.soms.entity.CartItem;
import com.soms.entity.Product;
import com.soms.mapper.CartItemMapper;
import com.soms.mapper.ProductMapper;
import com.soms.service.CartService;
import com.soms.util.UserContext;
import com.soms.vo.CartAddVO;
import com.soms.vo.CartItemVO;
import com.soms.vo.CartUpdateVO;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 购物车服务实现（契约 §2：累加/种类上限 50/库存上限/下架拒绝/归属 404/valid 联查）
 *
 * @author dev-1
 */
@Service
public class CartServiceImpl implements CartService {

    /** 种类上限（契约 §2.1/§2.2） */
    private static final int MAX_KINDS = 50;

    /** 404 定稿文案（含他人条目，防探测） */
    private static final String MSG_NOT_FOUND = "购物车条目不存在";

    private final CartItemMapper cartItemMapper;

    private final ProductMapper productMapper;

    public CartServiceImpl(CartItemMapper cartItemMapper, ProductMapper productMapper) {
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
    }

    @Override
    public List<CartItemVO> listMine() {
        List<CartItem> items = cartItemMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, UserContext.getUserId())
                .orderByDesc(CartItem::getUpdatedAt));
        if (items.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> productIds = items.stream().map(CartItem::getProductId).collect(Collectors.toSet());
        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        return items.stream()
                .map(item -> CartItemVO.from(item, products.get(item.getProductId())))
                .collect(Collectors.toList());
    }

    @Override
    public CartAddVO add(CartAddRequest request) {
        Long userId = UserContext.getUserId();
        Product product = productMapper.selectById(request.getProductId());
        // 商品须存在且上架
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品不存在或已下架");
        }
        int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        CartItem existing = cartItemMapper.selectOne(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getProductId, request.getProductId()));
        if (existing != null) {
            // 已存在 → 数量累加，累加后 ≤ 当前库存
            int merged = existing.getQuantity() + quantity;
            checkStock(product, merged);
            cartItemMapper.update(null, Wrappers.<CartItem>lambdaUpdate()
                    .eq(CartItem::getId, existing.getId())
                    .set(CartItem::getQuantity, merged));
            return CartAddVO.of(existing.getId(), product.getId(), merged);
        }
        // 新增：种类数达 50 拒绝
        Long kinds = cartItemMapper.selectCount(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId));
        if (kinds != null && kinds >= MAX_KINDS) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "购物车商品种类已达上限（50种）");
        }
        checkStock(product, quantity);
        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setProductId(product.getId());
        item.setQuantity(quantity);
        cartItemMapper.insert(item);
        return CartAddVO.of(item.getId(), product.getId(), quantity);
    }

    @Override
    public CartUpdateVO updateQuantity(Long id, CartUpdateRequest request) {
        CartItem item = requireOwned(id);
        Product product = productMapper.selectById(item.getProductId());
        // 下架拒绝，提示删除
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品已下架，请删除该条目");
        }
        checkStock(product, request.getQuantity());
        cartItemMapper.update(null, Wrappers.<CartItem>lambdaUpdate()
                .eq(CartItem::getId, id)
                .set(CartItem::getQuantity, request.getQuantity()));
        return CartUpdateVO.of(id, request.getQuantity());
    }

    @Override
    public void delete(Long id) {
        requireOwned(id);
        cartItemMapper.deleteById(id);
    }

    /** 库存上限校验，文案带当前库存（契约定稿） */
    private void checkStock(Product product, int quantity) {
        int stock = product.getStock() == null ? 0 : product.getStock();
        if (quantity > stock) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "超出库存上限（当前库存" + stock + "）");
        }
    }

    /** 归属校验：不存在或非本人统一 404 */
    private CartItem requireOwned(Long id) {
        CartItem item = id == null ? null : cartItemMapper.selectById(id);
        if (item == null || !item.getUserId().equals(UserContext.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
        }
        return item;
    }
}