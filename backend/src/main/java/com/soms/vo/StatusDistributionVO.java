package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 订单状态分布元素（契约 §2.1：固定 5 项按码升序，零计数补齐，statusName 中文）
 *
 * @author dev-1
 */
@Getter
@Setter
public class StatusDistributionVO {

    /** 状态码 */
    private Integer status;

    /** 中文状态名 */
    private String statusName;

    /** 该状态订单数（无则 0） */
    private Long count;

    public static StatusDistributionVO of(int status, String statusName, long count) {
        StatusDistributionVO vo = new StatusDistributionVO();
        vo.setStatus(status);
        vo.setStatusName(statusName);
        vo.setCount(count);
        return vo;
    }
}