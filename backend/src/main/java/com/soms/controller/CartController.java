package com.soms.controller;

import com.soms.common.Result;
import com.soms.dto.request.CartAddRequest;
import com.soms.dto.request.CartUpdateRequest;
import com.soms.service.CartService;
import com.soms.vo.CartAddVO;
import com.soms.vo.CartItemVO;
import com.soms.vo.CartUpdateVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 购物车接口（契约 §2，需登录；归属统一 404）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/cart/items")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    /** 我的购物车全量：联查现价/库存/上架 + valid */
    @GetMapping
    public Result<List<CartItemVO>> list() {
        return Result.ok(cartService.listMine());
    }

    /** 加购（已存在累加；种类≤50；商品须上架） */
    @PostMapping
    public Result<CartAddVO> add(@Valid @RequestBody CartAddRequest request) {
        return Result.ok(cartService.add(request));
    }

    /** 修改数量（1~当前库存；下架拒绝提示删除） */
    @PutMapping("/{id}")
    public Result<CartUpdateVO> updateQuantity(@PathVariable Long id, @Valid @RequestBody CartUpdateRequest request) {
        return Result.ok(cartService.updateQuantity(id, request));
    }

    /** 删除条目 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        cartService.delete(id);
        return Result.ok();
    }
}