package com.soms.service;

import com.soms.dto.request.AddressRequest;
import com.soms.vo.AddressVO;

import java.util.List;

/**
 * 收货地址服务（契约 §1，userId 取自 JWT，归属统一 404）
 *
 * @author dev-1
 */
public interface AddressService {

    /** 我的地址全量：isDefault 降序、updatedAt 降序（上限 20 条） */
    List<AddressVO> listMine();

    /** 新增：上限 20；isDefault=1 事务清他设己 */
    AddressVO create(AddressRequest request);

    /** 全量修改：isDefault 语义同新增 */
    AddressVO update(Long id, AddressRequest request);

    /** 删除：不影响订单快照；删默认不自动补设 */
    void delete(Long id);

    /** 设为默认：事务两步，幂等 */
    void setDefault(Long id);
}