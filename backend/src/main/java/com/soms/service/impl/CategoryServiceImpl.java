package com.soms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.entity.Category;
import com.soms.mapper.CategoryMapper;
import com.soms.service.CategoryService;
import com.soms.vo.CategoryVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 公开分类服务实现（契约 §2.1：全量，sortOrder 升序、id 升序）
 *
 * @author dev-1
 */
@Service
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;

    public CategoryServiceImpl(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    @Override
    public List<CategoryVO> listAll() {
        List<Category> categories = categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getId));
        return categories.stream().map(CategoryVO::from).collect(Collectors.toList());
    }
}