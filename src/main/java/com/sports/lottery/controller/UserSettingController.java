package com.sports.lottery.controller;

import com.sports.lottery.common.Result;
import com.sports.lottery.dto.UserSettingRequest;
import com.sports.lottery.entity.UserSetting;
import com.sports.lottery.service.UserSettingService;
import com.sports.lottery.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 资金守卫规则控制器
 */
@RestController
@RequestMapping("/api/user/setting")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class UserSettingController {

    private final UserSettingService userSettingService;
    private final JwtUtil jwtUtil;

    @GetMapping
    public Result<UserSetting> getSetting(HttpServletRequest request) {
        Long userId = getUserIdFromRequest(request);
        if (userId == null) {
            return Result.error("未登录");
        }
        return Result.success(userSettingService.getOrDefault(userId));
    }

    @PutMapping
    public Result<UserSetting> saveSetting(@Validated @RequestBody UserSettingRequest req, HttpServletRequest request) {
        Long userId = getUserIdFromRequest(request);
        if (userId == null) {
            return Result.error("未登录");
        }
        if (req.getWeeklyStopLoss().compareTo(req.getDailyStopLoss()) < 0) {
            return Result.error("单周止损不能小于单日止损");
        }
        return Result.success(userSettingService.saveSetting(userId, req));
    }

    private Long getUserIdFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
        }
        return null;
    }
}
