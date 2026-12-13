package com.soms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.common.BusinessException;
import com.soms.common.ResultCode;
import com.soms.dto.request.AddressRequest;
import com.soms.entity.Address;
import com.soms.mapper.AddressMapper;
import com.soms.service.AddressService;
import com.soms.util.UserContext;
import com.soms.vo.AddressVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 收货地址服务实现（契约 §1：上限 20/默认唯一事务/归属统一 404/删默认不补设）
 *
 * @author dev-1
 */
@Service
public class AddressServiceImpl implements AddressService {

    /** 每人地址上限（契约 §1.1/§1.2） */
    private static final int MAX_ADDRESSES = 20;

    /** 404 定稿文案（含他人地址，防探测） */
    private static final String MSG_NOT_FOUND = "收货地址不存在";

    private final AddressMapper addressMapper;

    public AddressServiceImpl(AddressMapper addressMapper) {
        this.addressMapper = addressMapper;
    }

    @Override
    public List<AddressVO> listMine() {
        List<Address> addresses = addressMapper.selectList(Wrappers.<Address>lambdaQuery()
                .eq(Address::getUserId, UserContext.getUserId())
                .orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getUpdatedAt));
        return addresses.stream().map(AddressVO::from).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AddressVO create(AddressRequest request) {
        Long userId = UserContext.getUserId();
        Long count = addressMapper.selectCount(Wrappers.<Address>lambdaQuery()
                .eq(Address::getUserId, userId));
        if (count != null && count >= MAX_ADDRESSES) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "收货地址数量已达上限（20条）");
        }
        int isDefault = request.getIsDefault() == null ? 0 : request.getIsDefault();
        if (isDefault == 1) {
            // 事务内先把本人全部地址置 0 再插入（保证至多一个默认）
            clearAllDefault(userId);
        }
        Address address = new Address();
        applyRequest(address, request);
        address.setUserId(userId);
        address.setIsDefault(isDefault);
        addressMapper.insert(address);
        return AddressVO.from(addressMapper.selectById(address.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AddressVO update(Long id, AddressRequest request) {
        Address address = requireOwned(id);
        int isDefault = request.getIsDefault() == null ? 0 : request.getIsDefault();
        if (isDefault == 1) {
            // 清他设己：先清本人全部（含自身）再置目标为 1
            clearAllDefault(address.getUserId());
        }
        applyRequest(address, request);
        address.setIsDefault(isDefault);
        addressMapper.updateById(address);
        return AddressVO.from(addressMapper.selectById(id));
    }

    @Override
    public void delete(Long id) {
        requireOwned(id);
        // 不影响历史订单（address_snapshot 快照）；删默认不自动补设新默认
        addressMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long id) {
        Address address = requireOwned(id);
        // 幂等：已是默认直接返回
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            return;
        }
        // 事务两步：清本人全部 → 置目标为 1
        clearAllDefault(address.getUserId());
        addressMapper.update(null, Wrappers.<Address>lambdaUpdate()
                .eq(Address::getId, id)
                .eq(Address::getUserId, address.getUserId())
                .set(Address::getIsDefault, 1));
    }

    /** 归属校验：不存在或非本人统一 404（防探测） */
    private Address requireOwned(Long id) {
        Address address = id == null ? null : addressMapper.selectById(id);
        if (address == null || !address.getUserId().equals(UserContext.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), MSG_NOT_FOUND);
        }
        return address;
    }

    /** 本人全部地址默认位清零 */
    private void clearAllDefault(Long userId) {
        addressMapper.update(null, Wrappers.<Address>lambdaUpdate()
                .eq(Address::getUserId, userId)
                .set(Address::getIsDefault, 0));
    }

    /** 请求字段 → 实体（trim 入库；全量覆盖） */
    private void applyRequest(Address address, AddressRequest request) {
        address.setReceiverName(request.getReceiverName().trim());
        address.setReceiverPhone(request.getReceiverPhone().trim());
        address.setProvince(request.getProvince().trim());
        address.setCity(request.getCity().trim());
        address.setDistrict(request.getDistrict().trim());
        address.setDetail(request.getDetail().trim());
    }
}