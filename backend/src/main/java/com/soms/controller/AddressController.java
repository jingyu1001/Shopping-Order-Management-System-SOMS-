package com.soms.controller;

import com.soms.common.Result;
import com.soms.dto.request.AddressRequest;
import com.soms.service.AddressService;
import com.soms.vo.AddressVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 收货地址接口（契约 §1，需登录；userId 取自 JWT）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    /** 我的地址全量：默认优先、updatedAt 降序 */
    @GetMapping
    public Result<List<AddressVO>> list() {
        return Result.ok(addressService.listMine());
    }

    /** 新增地址（上限 20；isDefault=1 事务清他设己） */
    @PostMapping
    public Result<AddressVO> create(@Valid @RequestBody AddressRequest request) {
        return Result.ok(addressService.create(request));
    }

    /** 全量修改 */
    @PutMapping("/{id}")
    public Result<AddressVO> update(@PathVariable Long id, @Valid @RequestBody AddressRequest request) {
        return Result.ok(addressService.update(id, request));
    }

    /** 删除（不影响订单快照；删默认不补设） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        addressService.delete(id);
        return Result.ok();
    }

    /** 设为默认（事务两步，幂等） */
    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        addressService.setDefault(id);
        return Result.ok();
    }
}