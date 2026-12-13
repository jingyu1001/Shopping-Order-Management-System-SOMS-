package com.soms.service;

import com.soms.dto.request.CategoryRequest;
import com.soms.vo.AdminCategoryVO;
import com.soms.vo.CategoryVO;

import java.util.List;

/**
 * 后台分类管理服务（契约 §3，全部需 ADMIN）
 *
 * @author dev-1
 */
public interface AdminCategoryService {

    /** 全量列表（sortOrder 升序），带 productCount（含下架） */
    List<AdminCategoryVO> listWithCount();

    /** 新增：重名 400「分类名已存在」 */
    CategoryVO create(CategoryRequest request);

    /** 修改：404「分类不存在」；与其他分类重名 400 */
    CategoryVO update(Long id, CategoryRequest request);

    /** 删除：有商品引用（含下架）400 拦截 */
    void delete(Long id);
}