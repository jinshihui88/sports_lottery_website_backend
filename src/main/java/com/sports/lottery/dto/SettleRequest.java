package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 单条结算请求：1-中奖，2-未中奖，3-走水
 */
@Data
@Schema(description = "投注记录结算请求")
public class SettleRequest {

    @NotNull(message = "记录ID不能为空")
    private Long id;

    @NotNull(message = "结算结果不能为空")
    @Min(value = 1, message = "结算结果无效")
    @Max(value = 3, message = "结算结果无效")
    private Integer result;

    /** 中奖净赢利（可选，为空时按 bet_amount × (odds - 1) 自动计算） */
    @Schema(description = "中奖净赢利")
    private BigDecimal winAmount;

    @Schema(description = "主队比分")
    @Min(value = 0, message = "比分不能为负数")
    private Integer homeScore;

    @Schema(description = "客队比分")
    @Min(value = 0, message = "比分不能为负数")
    private Integer awayScore;
}
