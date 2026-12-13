package com.soms.service;

import com.soms.dto.request.PasswordChangeRequest;
import com.soms.dto.request.ProfileUpdateRequest;
import com.soms.vo.UserProfileVO;

/**
 * 个人中心服务（契约 §5，userId 一律取自 JWT）
 *
 * @author dev-1
 */
public interface UserService {

    /** 查看个人资料（不含密码哈希） */
    UserProfileVO getProfile();

    /** 部分更新：null=不改；空串清空 phone/email；nickname 空串=不改 */
    UserProfileVO updateProfile(ProfileUpdateRequest request);

    /** 修改密码：旧密码 BCrypt 校验/新旧相同拦截/confirm 一致/加密入库 */
    void changePassword(PasswordChangeRequest request);
}