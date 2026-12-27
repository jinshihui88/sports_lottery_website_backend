package com.sports.lottery.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sports.lottery.dto.UserSettingRequest;
import com.sports.lottery.entity.UserSetting;
import com.sports.lottery.mapper.UserSettingMapper;
import com.sports.lottery.service.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户资金守卫规则服务实现
 */
@Service
@RequiredArgsConstructor
public class UserSettingServiceImpl extends ServiceImpl<UserSettingMapper, UserSetting>
        implements UserSettingService {

    private static final BigDecimal DEFAULT_BANKROLL = BigDecimal.valueOf(20000);
    private static final BigDecimal DEFAULT_MAX_SINGLE_PCT = BigDecimal.valueOf(5);
    private static final BigDecimal DEFAULT_DAILY_STOP_LOSS = BigDecimal.valueOf(3000);
    private static final BigDecimal DEFAULT_WEEKLY_STOP_LOSS = BigDecimal.valueOf(8000);
    private static final Integer DEFAULT_COOLDOWN_LOSSES = 3;

    @Override
    public UserSetting getOrDefault(Long userId) {
        UserSetting setting = getOne(new LambdaQueryWrapper<UserSetting>()
                .eq(UserSetting::getUserId, userId));
        if (setting != null) {
            return setting;
        }

        UserSetting defaults = new UserSetting();
        defaults.setUserId(userId);
        defaults.setBankroll(DEFAULT_BANKROLL);
        defaults.setMaxSingleBetPct(DEFAULT_MAX_SINGLE_PCT);
        defaults.setDailyStopLoss(DEFAULT_DAILY_STOP_LOSS);
        defaults.setWeeklyStopLoss(DEFAULT_WEEKLY_STOP_LOSS);
        defaults.setCooldownLosses(DEFAULT_COOLDOWN_LOSSES);
        return defaults;
    }

    @Override
    public UserSetting saveSetting(Long userId, UserSettingRequest request) {
        UserSetting setting = getOne(new LambdaQueryWrapper<UserSetting>()
                .eq(UserSetting::getUserId, userId));
        if (setting == null) {
            setting = new UserSetting();
            setting.setUserId(userId);
            setting.setCreateTime(LocalDateTime.now());
        }
        setting.setBankroll(request.getBankroll());
        setting.setMaxSingleBetPct(request.getMaxSingleBetPct());
        setting.setDailyStopLoss(request.getDailyStopLoss());
        setting.setWeeklyStopLoss(request.getWeeklyStopLoss());
        setting.setCooldownLosses(request.getCooldownLosses());
        setting.setUpdateTime(LocalDateTime.now());
        saveOrUpdate(setting);
        return setting;
    }
}
