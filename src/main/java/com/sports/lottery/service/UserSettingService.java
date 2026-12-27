package com.sports.lottery.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sports.lottery.dto.UserSettingRequest;
import com.sports.lottery.entity.UserSetting;

/**
 * 用户资金守卫规则服务
 */
public interface UserSettingService extends IService<UserSetting> {

    /** 获取用户规则，未配置时返回默认值 */
    UserSetting getOrDefault(Long userId);

    /** 保存或更新用户规则 */
    UserSetting saveSetting(Long userId, UserSettingRequest request);
}
