package com.soms.service;

import com.soms.common.PageResult;
import com.soms.dto.query.AdminProductQuery;
import com.soms.dto.request.ProductRequest;
import com.soms.vo.AdminProductListVO;
import com.soms.vo.ProductDetailVO;

/**
 * 后台商品管理服务（契约 §4，全部需 ADMIN）
 *
 * @author dev-1
 */
public interface AdminProductService {

    /** 分页列表（含下架，status 筛选），createdAt/id 降序 */
    PageResult<AdminProductListVO> pageProducts(AdminProductQuery query);

    /** 编辑回显详情（可查下架）：404「商品不存在」 */
    ProductDetailVO getDetail(Long id);

    /** 新增：分类存在性/字段校验；返回创建后完整 VO */
    ProductDetailVO create(ProductRequest request);

    /** 全量修改：未提交可选字段置缺省；返回更新后 VO */
    ProductDetailVO update(Long id, ProductRequest request);

    /** 上下架：幂等（目标=当前直接 200） */
    void changeStatus(Long id, Integer status);

    /** 删除：order_item 引用拦截；无引用事务删除+清理 cart_item */
    void delete(Long id);
}