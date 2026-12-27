package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 跟单归因与推荐人排行榜统计响应
 */
@Data
@Schema(description = "跟单归因统计")
public class RecommendStatisticsResponse {

    private List<RecommenderRank> rankings = new ArrayList<>();
    private Attribution attribution = new Attribution();
    private List<Deviation> deviations = new ArrayList<>();
    private Backtest backtest = new Backtest();
    private List<String> insights = new ArrayList<>();

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DailyPoint {
        private String date;
        private double value;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RecommenderRank {
        private String recommender;
        private int total;
        private int winCount;
        private int loseCount;
        private int pendingCount;
        /** 胜率，百分比数值 */
        private double winRate;
        /** 按每场固定 100 元模拟的 ROI，百分比数值 */
        private double roi;
        /** 按每场固定 100 元模拟的累计盈亏（成功 +100、失败 -100） */
        private double profit;
        private int maxRedStreak;
        private int maxBlackStreak;
        private List<DailyPoint> trend = new ArrayList<>();
        private boolean sampleInsufficient;
    }

    @Data
    public static class Attribution {
        /** 全部投注记录净收益 */
        private double totalProfit;
        /** 跟单（匹配推荐或标记理由为跟单）投注净收益 */
        private double followProfit;
        /** 自选投注净收益 */
        private double selfProfit;
        private List<FollowGroup> byRecommender = new ArrayList<>();
        private int matchedBetCount;
        private int selfBetCount;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FollowGroup {
        private String recommender;
        private int betCount;
        private double totalAmount;
        private double netProfit;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Deviation {
        private String date;
        private String matchDesc;
        private String recommender;
        private String recommendation;
        private String recommendResult;
        private String betOption;
        private double betAmount;
        private double profit;
        private String type;
        private String description;
    }

    @Data
    public static class Backtest {
        private List<String> dates = new ArrayList<>();
        private List<Series> series = new ArrayList<>();
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Series {
        private String name;
        private List<Double> data = new ArrayList<>();
    }
}
