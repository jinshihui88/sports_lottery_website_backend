package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 资金守卫规则设置请求
 */
@Data
@Schema(description = "资金守卫规则设置请求")
public class UserSettingRequest {

    @NotNull(message = "本金不能为空")
    @DecimalMin(value = "1", message = "本金必须大于0")
    private BigDecimal bankroll;

    @NotNull(message = "单注上限比例不能为空")
    @DecimalMin(value = "0.1", message = "单注上限比例最小为0.1%")
    @Max(value = 100, message = "单注上限比例最大为100%")
    private BigDecimal maxSingleBetPct;

    @NotNull(message = "单日止损不能为空")
    @DecimalMin(value = "0", message = "单日止损不能为负数")
    private BigDecimal dailyStopLoss;

    @NotNull(message = "单周止损不能为空")
    @DecimalMin(value = "0", message = "单周止损不能为负数")
    private BigDecimal weeklyStopLoss;

    @NotNull(message = "连亏冷却笔数不能为空")
    @Min(value = 1, message = "连亏冷却笔数最小为1")
    @Max(value = 20, message = "连亏冷却笔数最大为20")
    private Integer cooldownLosses;
}
