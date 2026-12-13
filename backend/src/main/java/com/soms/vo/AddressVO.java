package com.soms.vo;

import com.soms.entity.Address;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 收货地址响应（契约 §1.1 元素结构）
 *
 * @author dev-1
 */
@Getter
@Setter
public class AddressVO {

    /** 地址 id */
    private Long id;

    /** 收货人 */
    private String receiverName;

    /** 收货电话 */
    private String receiverPhone;

    /** 省 */
    private String province;

    /** 市 */
    private String city;

    /** 区/县 */
    private String district;

    /** 详细地址 */
    private String detail;

    /** 1默认 0非默认 */
    private Integer isDefault;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public static AddressVO from(Address address) {
        AddressVO vo = new AddressVO();
        vo.setId(address.getId());
        vo.setReceiverName(address.getReceiverName());
        vo.setReceiverPhone(address.getReceiverPhone());
        vo.setProvince(address.getProvince());
        vo.setCity(address.getCity());
        vo.setDistrict(address.getDistrict());
        vo.setDetail(address.getDetail());
        vo.setIsDefault(address.getIsDefault());
        vo.setCreatedAt(address.getCreatedAt());
        vo.setUpdatedAt(address.getUpdatedAt());
        return vo;
    }
}