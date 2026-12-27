package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 资金守卫 / 风险仪表盘统计响应
 */
@Data
@Schema(description = "资金守卫风险统计")
public class RiskStatisticsResponse {

    @Schema(description = "设定本金")
    private BigDecimal bankroll;

    @Schema(description = "单注上限占本金百分比")
    private BigDecimal maxSingleBetPct;

    @Schema(description = "单注上限金额")
    private BigDecimal maxSingleBetAmount;

    @Schema(description = "单日止损金额")
    private BigDecimal dailyStopLoss;

    @Schema(description = "单周止损金额")
    private BigDecimal weeklyStopLoss;

    @Schema(description = "连亏冷静期笔数")
    private Integer cooldownLosses;

    @Schema(description = "今日投注金额")
    private BigDecimal todayBetAmount = BigDecimal.ZERO;

    @Schema(description = "今日净收益")
    private BigDecimal todayNetProfit = BigDecimal.ZERO;

    @Schema(description = "今日亏损额（非负）")
    private BigDecimal todayLoss = BigDecimal.ZERO;

    @Schema(description = "距单日止损线剩余额度")
    private BigDecimal todayStopRemaining;

    @Schema(description = "本周投注金额")
    private BigDecimal weekBetAmount = BigDecimal.ZERO;

    @Schema(description = "本周净收益")
    private BigDecimal weekNetProfit = BigDecimal.ZERO;

    @Schema(description = "本周亏损额（非负）")
    private BigDecimal weekLoss = BigDecimal.ZERO;

    @Schema(description = "距单周止损线剩余额度")
    private BigDecimal weekStopRemaining;

    @Schema(description = "本月投注金额")
    private BigDecimal monthBetAmount = BigDecimal.ZERO;

    @Schema(description = "本月净收益")
    private BigDecimal monthNetProfit = BigDecimal.ZERO;

    @Schema(description = "当前回撤（相对权益峰值的回落金额）")
    private BigDecimal currentDrawdown = BigDecimal.ZERO;

    @Schema(description = "最大回撤金额 MDD")
    private BigDecimal maxDrawdown = BigDecimal.ZERO;

    @Schema(description = "最大回撤占峰值百分比")
    private BigDecimal maxDrawdownPct = BigDecimal.ZERO;

    @Schema(description = "当前连盈/连亏笔数，正数连盈、负数连亏")
    private int currentStreak;

    @Schema(description = "连胜方向：WIN / LOSE / NONE")
    private String streakType = "NONE";

    @Schema(description = "当前连续亏损笔数")
    private int currentLoseStreak;

    @Schema(description = "是否触发单日止损")
    private boolean dailyStopTriggered;

    @Schema(description = "是否触发单周止损")
    private boolean weeklyStopTriggered;

    @Schema(description = "是否触发连亏冷静期")
    private boolean cooldownTriggered;

    @Schema(description = "风险等级：safe / warning / danger")
    private String riskLevel = "safe";

    @Schema(description = "历史资金守卫超限仍记录的笔数")
    private int riskOverrideCount;

    @Schema(description = "风险提示文案")
    private List<String> alerts = new ArrayList<>();
}
