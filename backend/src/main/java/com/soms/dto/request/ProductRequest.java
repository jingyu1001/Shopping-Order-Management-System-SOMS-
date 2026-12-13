package com.soms.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 商品新增/全量修改请求（契约 §4.3/§4.4，两用同体）
 *
 * <p>PUT 为全量更新：未提交的可选字段置缺省（description=null、imageUrl=""、status=1）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProductRequest {

    /** 所属分类：必须存在（Service 校验「所选分类不存在」） */
    @NotNull(message = "所属分类不能为空")
    @Min(value = 1, message = "分类ID须≥1")
    private Long categoryId;

    /** 商品名：1~100字符，trim 非空 */
    @NotBlank(message = "商品名称不能为空")
    @Size(max = 100, message = "商品名称不能超过100个字符")
    private String name;

    /** 商品描述：≤2000字符，可选 */
    @Size(max = 2000, message = "商品描述不能超过2000个字符")
    private String description;

    /** 单价：>0，≤99999999.99，最多两位小数 */
    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "价格必须大于0")
    @DecimalMax(value = "99999999.99", message = "价格不能超过99999999.99")
    @Digits(integer = 8, fraction = 2, message = "价格最多两位小数")
    private BigDecimal price;

    /** 库存：≥0 整数 */
    @NotNull(message = "库存不能为空")
    @Min(value = 0, message = "库存不能为负数")
    private Integer stock;

    /** 主图URL：≤255字符，缺省空串 */
    @Size(max = 255, message = "图片URL不能超过255个字符")
    private String imageUrl;

    /** 状态：默认 1，仅 0/1 */
    @Min(value = 0, message = "状态值非法")
    @Max(value = 1, message = "状态值非法")
    private Integer status;
}