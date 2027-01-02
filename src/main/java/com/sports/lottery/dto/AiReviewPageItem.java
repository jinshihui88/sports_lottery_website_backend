package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 复盘历史列表项
 */
@Data
@Schema(description = "AI 复盘历史列表项")
public class AiReviewPageItem {

    /** 报告ID */
    @Schema(description = "报告ID")
    private Long id;

    /** 统计区间编码 */
    @Schema(description = "统计区间编码")
    private String rangeCode;

    /** 统计区间展示名称 */
    @Schema(description = "统计区间展示名称")
    private String rangeLabel;

    /** 统计开始日期 */
    @Schema(description = "统计开始日期")
    private LocalDate periodStart;

    /** 统计结束日期 */
    @Schema(description = "统计结束日期")
    private LocalDate periodEnd;

    /** 一句话结论 */
    @Schema(description = "一句话结论")
    private String headline;

    /** 区间内投注总笔数 */
    @Schema(description = "区间内投注总笔数")
    private Integer totalBets;

    /** 区间内净收益 */
    @Schema(description = "区间内净收益")
    private BigDecimal netProfit;

    /** 生成时间 */
    @Schema(description = "生成时间")
    private LocalDateTime createTime;
}
