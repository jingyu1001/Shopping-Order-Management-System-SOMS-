package com.soms.vo;

import com.soms.entity.Address;
import lombok.Getter;
import lombok.Setter;

/**
 * 订单地址快照（契约 §3.3 addressSnapshot 对象结构）
 *
 * <p>下单时序列化存入 orders.address_snapshot（JSON），详情时反序列化输出；
 * 地址后续修改/删除不影响快照。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class AddressSnapshotVO {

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

    public static AddressSnapshotVO from(Address address) {
        AddressSnapshotVO vo = new AddressSnapshotVO();
        vo.setReceiverName(address.getReceiverName());
        vo.setReceiverPhone(address.getReceiverPhone());
        vo.setProvince(address.getProvince());
        vo.setCity(address.getCity());
        vo.setDistrict(address.getDistrict());
        vo.setDetail(address.getDetail());
        return vo;
    }
}