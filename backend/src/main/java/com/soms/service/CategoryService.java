package com.soms.service;

import com.soms.vo.CategoryVO;

import java.util.List;

/**
 * 公开分类服务（契约 §2.1）
 *
 * @author dev-1
 */
public interface CategoryService {

    /** 全量分类：sortOrder 升序、id 升序 */
    List<CategoryVO> listAll();
}