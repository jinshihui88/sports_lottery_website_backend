package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 复盘报告详情响应
 */
@Data
@Schema(description = "AI 复盘报告详情")
public class AiReviewDetailResponse {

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

    /** 亮点列表 */
    @Schema(description = "亮点列表")
    private List<String> highlights = new ArrayList<>();

    /** 问题诊断列表 */
    @Schema(description = "问题诊断列表")
    private List<AiReviewContent.Problem> problems = new ArrayList<>();

    /** 行动建议列表 */
    @Schema(description = "行动建议列表")
    private List<String> actions = new ArrayList<>();

    /** 风险提示 */
    @Schema(description = "风险提示")
    private String riskWarning;

    /** 是否成功解析为结构化内容 */
    @Schema(description = "是否结构化内容")
    private boolean structured = true;

    /** 模型原始输出（未结构化时用于兜底展示） */
    @Schema(description = "模型原始输出")
    private String rawContent;

    /** 使用的模型名称 */
    @Schema(description = "模型名称")
    private String model;

    /** 生成时间 */
    @Schema(description = "生成时间")
    private LocalDateTime createTime;

    /** 区间内投注总笔数 */
    @Schema(description = "区间内投注总笔数")
    private Integer totalBets;

    /** 区间内投注总金额 */
    @Schema(description = "区间内投注总金额")
    private BigDecimal totalAmount;

    /** 区间内净收益 */
    @Schema(description = "区间内净收益")
    private BigDecimal netProfit;

    /** 区间内胜率（百分比） */
    @Schema(description = "区间内胜率（百分比）")
    private Double winRate;
}
