package com.soms.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 分类新增/修改请求（契约 §3.2/§3.3，两用同体）
 *
 * @author dev-1
 */
@Getter
@Setter
public class CategoryRequest {

    /** 分类名：1~30字符，trim 后非空，全局唯一 */
    @NotBlank(message = "分类名不能为空")
    @Size(max = 30, message = "分类名不能超过30个字符")
    private String name;

    /** 排序值：可选，默认 0，0~9999 */
    @Min(value = 0, message = "排序值须在0~9999之间")
    @Max(value = 9999, message = "排序值须在0~9999之间")
    private Integer sortOrder;
}