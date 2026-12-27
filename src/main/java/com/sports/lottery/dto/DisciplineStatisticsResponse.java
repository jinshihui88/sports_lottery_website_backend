package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 纪律复盘统计数据
 *
 * @author CodeBuddy
 * @since 2026-12-27
 */
@Data
@Schema(description = "纪律复盘统计数据")
public class DisciplineStatisticsResponse {

    @Schema(description = "投注总笔数")
    private Integer totalBets = 0;

    @Schema(description = "填写过纪律字段（理由/信心/计划）的记录数")
    private Integer filledCount = 0;

    @Schema(description = "纪律字段填写率（百分比）")
    private Double fillRate = 0.0;

    @Schema(description = "综合纪律评分（0-100）")
    private Integer disciplineScore = 0;

    @Schema(description = "五维评分")
    private List<Dimension> dimensions = new ArrayList<>();

    @Schema(description = "自动生成的复盘洞察")
    private List<String> insights = new ArrayList<>();

    @Schema(description = "按投注理由统计")
    private List<GroupStat> reasonStats = new ArrayList<>();

    @Schema(description = "按信心等级统计")
    private List<GroupStat> confidenceStats = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "评分维度")
    public static class Dimension {
        @Schema(description = "维度编码")
        private String key;

        @Schema(description = "维度名称")
        private String name;

        @Schema(description = "得分（0-100）")
        private Integer score;

        @Schema(description = "维度说明")
        private String description;
    }

    @Data
    @Schema(description = "分组统计项")
    public static class GroupStat {
        @Schema(description = "分组名称")
        private String label;

        @Schema(description = "投注笔数")
        private Integer betCount = 0;

        @Schema(description = "中奖笔数")
        private Integer winCount = 0;

        @Schema(description = "胜率（百分比）")
        private Double winRate = 0.0;

        @Schema(description = "投注金额合计")
        private BigDecimal totalAmount = BigDecimal.ZERO;

        @Schema(description = "净收益")
        private BigDecimal netProfit = BigDecimal.ZERO;
    }
}
