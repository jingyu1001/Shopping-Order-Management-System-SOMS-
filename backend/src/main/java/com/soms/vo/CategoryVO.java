package com.soms.vo;

import com.soms.entity.Category;
import lombok.Getter;
import lombok.Setter;

/**
 * 公开分类响应（契约 §2.1）：{id, name, sortOrder}
 *
 * @author dev-1
 */
@Getter
@Setter
public class CategoryVO {

    /** 分类 id */
    private Long id;

    /** 分类名 */
    private String name;

    /** 排序值 */
    private Integer sortOrder;

    public static CategoryVO from(Category category) {
        CategoryVO vo = new CategoryVO();
        vo.setId(category.getId());
        vo.setName(category.getName());
        vo.setSortOrder(category.getSortOrder());
        return vo;
    }
}