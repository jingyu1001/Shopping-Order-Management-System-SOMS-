package com.soms.service;

import com.soms.dto.request.CartAddRequest;
import com.soms.dto.request.CartUpdateRequest;
import com.soms.vo.CartAddVO;
import com.soms.vo.CartItemVO;
import com.soms.vo.CartUpdateVO;

import java.util.List;

/**
 * 购物车服务（契约 §2，归属统一 404）
 *
 * @author dev-1
 */
public interface CartService {

    /** 我的购物车全量：联查现价/库存/上架 + valid，updatedAt 降序 */
    List<CartItemVO> listMine();

    /** 加购：已存在累加（累加后≤库存）；种类≤50；商品须上架 */
    CartAddVO add(CartAddRequest request);

    /** 改数量：1~当前库存；下架拒绝提示删除 */
    CartUpdateVO updateQuantity(Long id, CartUpdateRequest request);

    /** 删除条目 */
    void delete(Long id);
}