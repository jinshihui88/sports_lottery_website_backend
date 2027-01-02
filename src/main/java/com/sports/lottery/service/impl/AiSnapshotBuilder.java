package com.sports.lottery.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sports.lottery.config.AiProperties;
import com.sports.lottery.dto.DisciplineStatisticsResponse;
import com.sports.lottery.dto.RecommendStatisticsResponse;
import com.sports.lottery.dto.RiskStatisticsResponse;
import com.sports.lottery.entity.BettingRecord;
import com.sports.lottery.service.BettingRecordService;
import com.sports.lottery.service.RecommendRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * AI 复盘数据快照构建器：把散落在各统计接口中的数据汇总为结构化 JSON 供模型分析
 */
@Component
@RequiredArgsConstructor
public class AiSnapshotBuilder {

    private static final Integer RESULT_WIN = 1;
    private static final Integer RESULT_LOSE = 2;
    private static final Integer RESULT_PUSH = 3;

    private static final String[][] ODDS_BUCKETS = {
            {"1.0–1.2", "1.0", "1.2"},
            {"1.2–1.5", "1.2", "1.5"},
            {"1.5–2.0", "1.5", "2.0"},
            {"2.0–3.0", "2.0", "3.0"},
            {"3.0 以上", "3.0", null}
    };

    private final BettingRecordService bettingRecordService;
    private final RecommendRecordService recommendRecordService;
    private final AiProperties aiProperties;

    /**
     * 构建指定区间的复盘数据快照
     *
     * @param userId 用户ID
     * @param startDate 开始日期，可为空表示不限
     * @param endDate 结束日期，可为空表示不限
     * @param rangeLabel 统计区间展示名称
     * @return 数据快照
     */
    public Map<String, Object> build(Long userId, LocalDate startDate, LocalDate endDate, String rangeLabel) {
        List<BettingRecord> records = bettingRecordService.list(new LambdaQueryWrapper<BettingRecord>()
                .eq(BettingRecord::getUserId, userId)
                .ge(startDate != null, BettingRecord::getBetDate, startDate)
                .le(endDate != null, BettingRecord::getBetDate, endDate)
                .orderByAsc(BettingRecord::getBetDate)
                .orderByAsc(BettingRecord::getId));

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("rangeLabel", rangeLabel);
        if (startDate != null || endDate != null) {
            Map<String, Object> period = new LinkedHashMap<>();
            period.put("start", startDate == null ? null : startDate.toString());
            period.put("end", endDate == null ? null : endDate.toString());
            snapshot.put("period", period);
        }

        // 区间概览
        Map<String, Object> summary = bettingRecordService.getUserStatistics(userId, startDate, endDate);
        snapshot.put("summary", summary);

        // 区间内数据完整度与分组表现（自算，口径与页面一致）
        snapshot.put("dataCompleteness", buildCompleteness(records));
        snapshot.put("leagueStats", buildGroupStats(records, r -> StringUtils.hasText(r.getLeague()) ? r.getLeague() : "未填写联赛", 8));
        snapshot.put("betTypeStats", buildGroupStats(records, r -> StringUtils.hasText(r.getBetType()) ? r.getBetType() : "未填写类型", 6));
        snapshot.put("oddsProfile", buildOddsProfile(records));
        snapshot.put("dailyStats", buildDailyStats(records));

        // 纪律复盘（全周期口径）
        snapshot.put("discipline", buildDiscipline(userId));

        // 资金守卫 / 风险仪表盘（当前口径）
        snapshot.put("risk", buildRisk(userId));

        // 跟单归因（全周期口径）
        snapshot.put("recommendation", buildRecommendation(userId));

        // 最近投注明细
        snapshot.put("recentRecords", buildRecentRecords(records));

        return snapshot;
    }

    private Map<String, Object> buildCompleteness(List<BettingRecord> records) {
        int total = records.size();
        int reasonFilled = 0;
        int confidenceFilled = 0;
        int plannedFilled = 0;
        int riskOverride = 0;
        for (BettingRecord record : records) {
            if (StringUtils.hasText(record.getReasonType())) {
                reasonFilled++;
            }
            if (record.getConfidence() != null) {
                confidenceFilled++;
            }
            if (record.getIsPlanned() != null) {
                plannedFilled++;
            }
            if (Integer.valueOf(1).equals(record.getRiskOverride())) {
                riskOverride++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalBets", total);
        result.put("reasonFilled", reasonFilled);
        result.put("confidenceFilled", confidenceFilled);
        result.put("plannedFilled", plannedFilled);
        result.put("riskOverrideCount", riskOverride);
        return result;
    }

    private List<Map<String, Object>> buildGroupStats(List<BettingRecord> records,
                                                      Function<BettingRecord, String> keyFn,
                                                      int limit) {
        Map<String, List<BettingRecord>> grouped = new LinkedHashMap<>();
        for (BettingRecord record : records) {
            grouped.computeIfAbsent(keyFn.apply(record), k -> new ArrayList<>()).add(record);
        }
        return grouped.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, List<BettingRecord>> e) -> e.getValue().size()).reversed())
                .limit(limit)
                .map(entry -> {
                    List<BettingRecord> list = entry.getValue();
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("name", entry.getKey());
                    item.put("betCount", list.size());
                    item.put("winRate", round(winRateOf(list) * 100, 1));
                    item.put("netProfit", round(netProfitOf(list), 2));
                    return item;
                })
                .toList();
    }

    private Map<String, Object> buildOddsProfile(List<BettingRecord> records) {
        List<BettingRecord> settled = records.stream()
                .filter(r -> RESULT_WIN.equals(r.getResult()) || RESULT_LOSE.equals(r.getResult()))
                .toList();
        BigDecimal totalStake = settled.stream()
                .map(r -> r.getBetAmount() == null ? BigDecimal.ZERO : r.getBetAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netProfit = netProfitOf(settled);
        long winCount = settled.stream().filter(r -> RESULT_WIN.equals(r.getResult())).count();

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("settledCount", settled.size());
        profile.put("avgOdds", round(settled.stream()
                .filter(r -> r.getOdds() != null)
                .mapToDouble(r -> r.getOdds().doubleValue())
                .average().orElse(0), 2));
        profile.put("winRate", round(settled.isEmpty() ? 0 : winCount * 100.0 / settled.size(), 1));
        profile.put("roi", totalStake.compareTo(BigDecimal.ZERO) > 0
                ? round(netProfit.divide(totalStake, 4, RoundingMode.HALF_UP).doubleValue(), 4) : 0);
        profile.put("netProfit", round(netProfit, 2));

        List<Map<String, Object>> buckets = new ArrayList<>();
        for (String[] bucket : ODDS_BUCKETS) {
            BigDecimal min = new BigDecimal(bucket[1]);
            BigDecimal max = bucket[2] == null ? null : new BigDecimal(bucket[2]);
            List<BettingRecord> list = settled.stream()
                    .filter(r -> r.getOdds() != null)
                    .filter(r -> r.getOdds().compareTo(min) >= 0 && (max == null || r.getOdds().compareTo(max) < 0))
                    .toList();
            if (list.isEmpty()) {
                continue;
            }
            BigDecimal stake = list.stream()
                    .map(r -> r.getBetAmount() == null ? BigDecimal.ZERO : r.getBetAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal profit = netProfitOf(list);
            long wins = list.stream().filter(r -> RESULT_WIN.equals(r.getResult())).count();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", bucket[0]);
            item.put("betCount", list.size());
            item.put("winRate", round(wins * 100.0 / list.size(), 1));
            item.put("roi", stake.compareTo(BigDecimal.ZERO) > 0
                    ? round(profit.divide(stake, 4, RoundingMode.HALF_UP).doubleValue(), 4) : 0);
            item.put("netProfit", round(profit, 2));
            buckets.add(item);
        }
        profile.put("buckets", buckets);
        return profile;
    }

    private List<Map<String, Object>> buildDailyStats(List<BettingRecord> records) {
        Map<LocalDate, List<BettingRecord>> byDate = new TreeMap<>();
        for (BettingRecord record : records) {
            if (record.getBetDate() == null) {
                continue;
            }
            byDate.computeIfAbsent(record.getBetDate(), k -> new ArrayList<>()).add(record);
        }
        return byDate.entrySet().stream()
                .sorted(Map.Entry.<LocalDate, List<BettingRecord>>comparingByKey().reversed())
                .limit(30)
                .map(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("date", entry.getKey().toString());
                    item.put("betCount", entry.getValue().size());
                    item.put("netProfit", round(netProfitOf(entry.getValue()), 2));
                    return item;
                })
                .toList();
    }

    private Map<String, Object> buildDiscipline(Long userId) {
        DisciplineStatisticsResponse discipline = bettingRecordService.getDisciplineStatistics(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("note", "纪律评分、五维与分组统计为全周期口径，不受所选区间限制");
        result.put("disciplineScore", discipline.getDisciplineScore());
        result.put("totalBets", discipline.getTotalBets());
        result.put("filledCount", discipline.getFilledCount());
        result.put("fillRate", discipline.getFillRate());
        result.put("dimensions", discipline.getDimensions().stream().map(dim -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", dim.getName());
            item.put("score", dim.getScore());
            item.put("description", dim.getDescription());
            return item;
        }).toList());
        result.put("reasonStats", discipline.getReasonStats().stream().map(stat -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", stat.getLabel());
            item.put("betCount", stat.getBetCount());
            item.put("winRate", stat.getWinRate());
            item.put("netProfit", stat.getNetProfit());
            return item;
        }).toList());
        result.put("confidenceStats", discipline.getConfidenceStats().stream().map(stat -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", stat.getLabel());
            item.put("betCount", stat.getBetCount());
            item.put("winRate", stat.getWinRate());
            item.put("netProfit", stat.getNetProfit());
            return item;
        }).toList());
        return result;
    }

    private Map<String, Object> buildRisk(Long userId) {
        RiskStatisticsResponse risk = bettingRecordService.getRiskStatistics(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("note", "资金守卫指标为当前时点口径，不受所选区间限制");
        result.put("riskLevel", risk.getRiskLevel());
        result.put("bankroll", risk.getBankroll());
        result.put("maxSingleBetPct", risk.getMaxSingleBetPct());
        result.put("maxSingleBetAmount", risk.getMaxSingleBetAmount());
        result.put("dailyStopLoss", risk.getDailyStopLoss());
        result.put("weeklyStopLoss", risk.getWeeklyStopLoss());
        result.put("cooldownLosses", risk.getCooldownLosses());
        result.put("currentDrawdown", risk.getCurrentDrawdown());
        result.put("maxDrawdown", risk.getMaxDrawdown());
        result.put("maxDrawdownPct", risk.getMaxDrawdownPct());
        result.put("currentStreak", risk.getCurrentStreak());
        result.put("streakType", risk.getStreakType());
        result.put("currentLoseStreak", risk.getCurrentLoseStreak());
        result.put("dailyStopTriggered", risk.isDailyStopTriggered());
        result.put("weeklyStopTriggered", risk.isWeeklyStopTriggered());
        result.put("cooldownTriggered", risk.isCooldownTriggered());
        result.put("riskOverrideCount", risk.getRiskOverrideCount());
        result.put("alerts", risk.getAlerts());
        return result;
    }

    private Map<String, Object> buildRecommendation(Long userId) {
        RecommendStatisticsResponse stats = recommendRecordService.getStatistics(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("note", "跟单归因与推荐人统计为全周期口径，不受所选区间限制");
        if (stats == null) {
            return result;
        }
        RecommendStatisticsResponse.Attribution attr = stats.getAttribution();
        if (attr != null) {
            Map<String, Object> attribution = new LinkedHashMap<>();
            attribution.put("totalProfit", attr.getTotalProfit());
            attribution.put("followProfit", attr.getFollowProfit());
            attribution.put("selfProfit", attr.getSelfProfit());
            attribution.put("matchedBetCount", attr.getMatchedBetCount());
            attribution.put("selfBetCount", attr.getSelfBetCount());
            result.put("attribution", attribution);
        }
        List<Map<String, Object>> rankings = new ArrayList<>();
        if (stats.getRankings() != null) {
            for (RecommendStatisticsResponse.RecommenderRank rank : stats.getRankings().stream().limit(5).toList()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("recommender", rank.getRecommender());
                item.put("total", rank.getTotal());
                item.put("winRate", round(rank.getWinRate(), 1));
                item.put("profit", round(rank.getProfit(), 2));
                item.put("roi", round(rank.getRoi(), 1));
                item.put("sampleInsufficient", rank.isSampleInsufficient());
                rankings.add(item);
            }
        }
        result.put("topRecommenders", rankings);
        result.put("deviationCount", stats.getDeviations() == null ? 0 : stats.getDeviations().size());
        return result;
    }

    private List<Map<String, Object>> buildRecentRecords(List<BettingRecord> records) {
        int limit = Math.max(1, aiProperties.getMaxSnapshotRecords());
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = records.size() - 1; i >= 0 && list.size() < limit; i--) {
            BettingRecord record = records.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", record.getBetDate() == null ? null : record.getBetDate().toString());
            item.put("sport", sportText(record.getSportType()));
            item.put("league", record.getLeague());
            item.put("match", buildMatch(record));
            item.put("betType", record.getBetType());
            item.put("betOption", record.getBetOption());
            item.put("odds", record.getOdds());
            item.put("betAmount", record.getBetAmount());
            item.put("result", resultText(record.getResult()));
            item.put("winAmount", RESULT_WIN.equals(record.getResult()) ? record.getWinAmount() : null);
            item.put("profit", round(profitOf(record), 2));
            if (record.getHomeScore() != null && record.getAwayScore() != null) {
                item.put("score", record.getHomeScore() + ":" + record.getAwayScore());
            }
            item.put("reasonType", StringUtils.hasText(record.getReasonType()) ? record.getReasonType() : null);
            item.put("confidence", record.getConfidence());
            item.put("isPlanned", record.getIsPlanned());
            item.put("riskOverride", Integer.valueOf(1).equals(record.getRiskOverride()) ? 1 : null);
            if (StringUtils.hasText(record.getNotes())) {
                String notes = record.getNotes().trim();
                item.put("notes", notes.length() > 60 ? notes.substring(0, 60) + "…" : notes);
            }
            list.add(item);
        }
        return list;
    }

    private String buildMatch(BettingRecord record) {
        String home = record.getHomeTeam() == null ? "" : record.getHomeTeam();
        String away = record.getAwayTeam() == null ? "" : record.getAwayTeam();
        if (!StringUtils.hasText(home) && !StringUtils.hasText(away)) {
            return null;
        }
        return home + " vs " + away;
    }

    private String sportText(String sportType) {
        if ("football".equalsIgnoreCase(sportType)) {
            return "足球";
        }
        if ("basketball".equalsIgnoreCase(sportType)) {
            return "篮球";
        }
        return sportType;
    }

    private String resultText(Integer result) {
        if (result == null) {
            return "待开奖";
        }
        if (RESULT_WIN.equals(result)) {
            return "中奖";
        }
        if (RESULT_LOSE.equals(result)) {
            return "未中奖";
        }
        if (RESULT_PUSH.equals(result)) {
            return "走水";
        }
        return "未知";
    }

    /** 单条记录净收益：中奖 +win_amount，未中奖 -bet_amount，其余 0 */
    private BigDecimal profitOf(BettingRecord record) {
        if (RESULT_WIN.equals(record.getResult())) {
            return record.getWinAmount() != null ? record.getWinAmount() : BigDecimal.ZERO;
        }
        if (RESULT_LOSE.equals(record.getResult())) {
            return record.getBetAmount() != null ? record.getBetAmount().negate() : BigDecimal.ZERO;
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal netProfitOf(List<BettingRecord> records) {
        return records.stream().map(this::profitOf).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private double winRateOf(List<BettingRecord> records) {
        long win = records.stream().filter(r -> RESULT_WIN.equals(r.getResult())).count();
        long lose = records.stream().filter(r -> RESULT_LOSE.equals(r.getResult())).count();
        long settled = win + lose;
        return settled == 0 ? 0 : (double) win / settled;
    }

    private double round(BigDecimal value, int scale) {
        return value == null ? 0 : value.setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }

    private double round(double value, int scale) {
        double factor = Math.pow(10, scale);
        return Math.round(value * factor) / factor;
    }
}
