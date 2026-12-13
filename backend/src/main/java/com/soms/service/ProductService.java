package com.soms.service;

import com.soms.common.PageResult;
import com.soms.dto.query.ProductQuery;
import com.soms.vo.ProductDetailVO;
import com.soms.vo.ProductListVO;

/**
 * 公开商品服务（契约 §2.2/§2.3：仅上架，游客可访问）
 *
 * @author dev-1
 */
public interface ProductService {

    /** 分页列表：仅上架，createdAt/id 降序；categoryId 不存在→空 records */
    PageResult<ProductListVO> pageProducts(ProductQuery query);

    /** 详情：不存在/下架统一 404「商品不存在或已下架」 */
    ProductDetailVO getDetail(Long id);
}