package com.soms.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 地址新增/全量修改请求（契约 §1.2/§1.3，两用同体）
 *
 * <p>isDefault=1 时事务内清他设己；缺省 0。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class AddressRequest {

    /** 收货人：1~30 字符，trim 非空 */
    @NotBlank(message = "收货人不能为空")
    @Size(max = 30, message = "收货人不能超过30个字符")
    private String receiverName;

    /** 收货电话 */
    @NotBlank(message = "收货电话不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "收货电话格式不正确")
    private String receiverPhone;

    /** 省：1~30 字符 */
    @NotBlank(message = "省份不能为空")
    @Size(max = 30, message = "省份不能超过30个字符")
    private String province;

    /** 市：1~30 字符 */
    @NotBlank(message = "城市不能为空")
    @Size(max = 30, message = "城市不能超过30个字符")
    private String city;

    /** 区/县：1~30 字符 */
    @NotBlank(message = "区县不能为空")
    @Size(max = 30, message = "区县不能超过30个字符")
    private String district;

    /** 详细地址：1~200 字符 */
    @NotBlank(message = "详细地址不能为空")
    @Size(max = 200, message = "详细地址不能超过200个字符")
    private String detail;

    /** 是否默认：缺省 0，仅 0/1 */
    @Min(value = 0, message = "默认标记值非法")
    @Max(value = 1, message = "默认标记值非法")
    private Integer isDefault;
}