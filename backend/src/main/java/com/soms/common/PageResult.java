package com.soms.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 统一分页响应 data 结构（架构 §1：{records, total, page, size}）
 *
 * @param <T> 记录类型（对外一律 DTO/VO，entity 不出 Controller）
 * @author dev-1
 */
@Data
public class PageResult<T> {

    /** 当前页记录 */
    private List<T> records;

    /** 总记录数 */
    private long total;

    /** 当前页码（从 1 开始） */
    private long page;

    /** 每页条数 */
    private long size;

    /** 手动组装 */
    public static <T> PageResult<T> of(List<T> records, long total, long page, long size) {
        PageResult<T> p = new PageResult<>();
        p.setRecords(records);
        p.setTotal(total);
        p.setPage(page);
        p.setSize(size);
        return p;
    }

    /** 由 MyBatis-Plus 分页结果转换（阶段二起列表接口使用） */
    public static <T> PageResult<T> from(IPage<T> mpPage) {
        return of(mpPage.getRecords(), mpPage.getTotal(), mpPage.getCurrent(), mpPage.getSize());
    }
}