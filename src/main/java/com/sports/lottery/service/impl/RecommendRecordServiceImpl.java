package com.sports.lottery.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sports.lottery.dto.RecommendRecordQuery;
import com.sports.lottery.dto.RecommendStatisticsResponse;
import com.sports.lottery.entity.BettingRecord;
import com.sports.lottery.entity.RecommendRecord;
import com.sports.lottery.mapper.BettingRecordMapper;
import com.sports.lottery.mapper.RecommendRecordMapper;
import com.sports.lottery.service.RecommendRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class RecommendRecordServiceImpl extends ServiceImpl<RecommendRecordMapper, RecommendRecord>
        implements RecommendRecordService {

    private static final String RESULT_SUCCESS = "1";
    private static final String RESULT_FAIL = "0";
    private static final String UNNAMED = "未指定推荐人";
    private static final double FOLLOW_UNIT = 100.0;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final BettingRecordMapper bettingRecordMapper;

    @Override
    public IPage<RecommendRecord> pageByUser(Long userId, int current, int size) {
        Page<RecommendRecord> page = new Page<>(current, size);
        LambdaQueryWrapper<RecommendRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RecommendRecord::getUserId, userId)
                .orderByDesc(RecommendRecord::getRecommendDate, RecommendRecord::getCreateTime);
        return page(page, wrapper);
    }

    @Override
    public IPage<RecommendRecord> pageByUserWithConditions(Long userId, int current, int size, RecommendRecordQuery query) {
        Page<RecommendRecord> page = new Page<>(current, size);
        LambdaQueryWrapper<RecommendRecord> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(RecommendRecord::getUserId, userId);
        if (StringUtils.hasText(query.getRecommendDate())) {
            try {
                LocalDate date = LocalDate.parse(query.getRecommendDate(), DATE_FMT);
                wrapper.eq(RecommendRecord::getRecommendDate, date);
            } catch (DateTimeParseException e) {
                // 忽略非法日期筛选
            }
        }
        if (StringUtils.hasText(query.getMatchDesc())) {
            wrapper.like(RecommendRecord::getMatchDesc, query.getMatchDesc());
        }
        if (StringUtils.hasText(query.getRecommender())) {
            wrapper.like(RecommendRecord::getRecommender, query.getRecommender());
        }
        wrapper.orderByDesc(RecommendRecord::getRecommendDate, RecommendRecord::getCreateTime);
        return page(page, wrapper);
    }

    @Override
    public List<String> listRecommenders() {
        return baseMapper.selectDistinctRecommenders();
    }

    @Override
    public RecommendStatisticsResponse getStatistics(Long userId) {
        List<RecommendRecord> recommends = list(new LambdaQueryWrapper<RecommendRecord>()
                .eq(RecommendRecord::getUserId, userId)
                .orderByAsc(RecommendRecord::getRecommendDate)
                .orderByAsc(RecommendRecord::getId));

        List<BettingRecord> bettings = bettingRecordMapper.selectList(new LambdaQueryWrapper<BettingRecord>()
                .eq(BettingRecord::getUserId, userId)
                .orderByAsc(BettingRecord::getBetDate)
                .orderByAsc(BettingRecord::getId));

        RecommendStatisticsResponse response = new RecommendStatisticsResponse();
        response.setRankings(buildRankings(recommends));
        response.setAttribution(buildAttribution(recommends, bettings));
        response.setDeviations(buildDeviations(recommends, bettings));
        response.setBacktest(buildBacktest(recommends, bettings));
        response.setInsights(buildInsights(response));
        return response;
    }

    private List<RecommendStatisticsResponse.RecommenderRank> buildRankings(List<RecommendRecord> recommends) {
        Map<String, List<RecommendRecord>> grouped = new LinkedHashMap<>();
        for (RecommendRecord record : recommends) {
            grouped.computeIfAbsent(displayName(record.getRecommender()), k -> new ArrayList<>()).add(record);
        }

        List<RecommendStatisticsResponse.RecommenderRank> rankings = new ArrayList<>();
        LocalDate today = LocalDate.now();
        LocalDate trendStart = today.minusDays(29);

        for (Map.Entry<String, List<RecommendRecord>> entry : grouped.entrySet()) {
            List<RecommendRecord> list = entry.getValue();
            int win = 0;
            int lose = 0;
            int red = 0;
            int black = 0;
            int maxRed = 0;
            int maxBlack = 0;
            double profit = 0;
            Map<LocalDate, Double> dailyProfit = new LinkedHashMap<>();

            for (RecommendRecord record : list) {
                double delta = 0;
                if (RESULT_SUCCESS.equals(record.getResult())) {
                    win++;
                    red++;
                    black = 0;
                    maxRed = Math.max(maxRed, red);
                    delta = FOLLOW_UNIT;
                    profit += delta;
                } else if (RESULT_FAIL.equals(record.getResult())) {
                    lose++;
                    black++;
                    red = 0;
                    maxBlack = Math.max(maxBlack, black);
                    delta = -FOLLOW_UNIT;
                    profit += delta;
                }
                LocalDate date = record.getRecommendDate();
                if (date != null) {
                    dailyProfit.merge(date, delta, Double::sum);
                }
            }

            int ended = win + lose;
            List<RecommendStatisticsResponse.DailyPoint> trend = new ArrayList<>();
            double running = 0;
            for (LocalDate d = trendStart; !d.isAfter(today); d = d.plusDays(1)) {
                running += dailyProfit.getOrDefault(d, 0.0);
                trend.add(new RecommendStatisticsResponse.DailyPoint(d.toString(), running));
            }

            RecommendStatisticsResponse.RecommenderRank rank = new RecommendStatisticsResponse.RecommenderRank();
            rank.setRecommender(entry.getKey());
            rank.setTotal(list.size());
            rank.setWinCount(win);
            rank.setLoseCount(lose);
            rank.setPendingCount(list.size() - ended);
            rank.setWinRate(round2(ended > 0 ? win * 100.0 / ended : 0));
            rank.setRoi(round2(ended > 0 ? profit / (ended * FOLLOW_UNIT) * 100 : 0));
            rank.setProfit(round2(profit));
            rank.setMaxRedStreak(maxRed);
            rank.setMaxBlackStreak(maxBlack);
            rank.setTrend(trend);
            rank.setSampleInsufficient(list.size() < 10);
            rankings.add(rank);
        }

        rankings.sort(Comparator.comparingDouble(RecommendStatisticsResponse.RecommenderRank::getWinRate).reversed()
                .thenComparing(Comparator.comparingInt(RecommendStatisticsResponse.RecommenderRank::getTotal).reversed()));
        return rankings;
    }

    private RecommendStatisticsResponse.Attribution buildAttribution(List<RecommendRecord> recommends,
                                                                     List<BettingRecord> bettings) {
        Map<String, List<RecommendRecord>> recommendIndex = new LinkedHashMap<>();
        for (RecommendRecord record : recommends) {
            if (record.getRecommendDate() == null) continue;
            String key = record.getRecommendDate() + "|" + matchKey(record.getMatchDesc());
            recommendIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(record);
        }

        RecommendStatisticsResponse.Attribution attribution = new RecommendStatisticsResponse.Attribution();
        Map<String, RecommendStatisticsResponse.FollowGroup> followGroups = new LinkedHashMap<>();
        double totalProfit = 0;
        double followProfit = 0;
        double selfProfit = 0;
        int matched = 0;
        int self = 0;

        for (BettingRecord bet : bettings) {
            double profit = profitOf(bet);
            double amount = decimalOf(bet.getBetAmount());
            totalProfit += profit;

            String key = (bet.getBetDate() == null ? "" : bet.getBetDate().toString())
                    + "|" + normalizeTeam(bet.getHomeTeam()) + "|" + normalizeTeam(bet.getAwayTeam());
            List<RecommendRecord> matchedList = recommendIndex.get(key);
            String recommender = matchedList != null && !matchedList.isEmpty()
                    ? displayName(matchedList.get(0).getRecommender()) : null;
            boolean isFollow = recommender != null || "跟单".equals(bet.getReasonType());

            if (isFollow) {
                if (matchedList != null && !matchedList.isEmpty()) matched++;
                followProfit += profit;
                String groupName = recommender != null ? recommender : "跟单（未关联推荐人）";
                RecommendStatisticsResponse.FollowGroup group = followGroups.computeIfAbsent(groupName,
                        k -> new RecommendStatisticsResponse.FollowGroup(k, 0, 0, 0));
                group.setBetCount(group.getBetCount() + 1);
                group.setTotalAmount(round2(group.getTotalAmount() + amount));
                group.setNetProfit(round2(group.getNetProfit() + profit));
            } else {
                self++;
                selfProfit += profit;
            }
        }

        attribution.setTotalProfit(round2(totalProfit));
        attribution.setFollowProfit(round2(followProfit));
        attribution.setSelfProfit(round2(selfProfit));
        attribution.setMatchedBetCount(matched);
        attribution.setSelfBetCount(self);
        attribution.setByRecommender(new ArrayList<>(followGroups.values()));
        return attribution;
    }

    private List<RecommendStatisticsResponse.Deviation> buildDeviations(List<RecommendRecord> recommends,
                                                                        List<BettingRecord> bettings) {
        Map<String, List<RecommendRecord>> recommendIndex = new LinkedHashMap<>();
        for (RecommendRecord record : recommends) {
            if (record.getRecommendDate() == null) continue;
            String key = record.getRecommendDate() + "|" + matchKey(record.getMatchDesc());
            recommendIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(record);
        }

        Map<String, List<BettingRecord>> betIndex = new LinkedHashMap<>();
        for (BettingRecord bet : bettings) {
            if (bet.getBetDate() == null) continue;
            String key = bet.getBetDate() + "|" + normalizeTeam(bet.getHomeTeam()) + "|" + normalizeTeam(bet.getAwayTeam());
            betIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(bet);
        }

        List<RecommendStatisticsResponse.Deviation> deviations = new ArrayList<>();
        for (Map.Entry<String, List<BettingRecord>> entry : betIndex.entrySet()) {
            List<RecommendRecord> recs = recommendIndex.get(entry.getKey());
            if (recs == null || recs.isEmpty()) continue;
            RecommendRecord rec = recs.get(0);
            for (BettingRecord bet : entry.getValue()) {
                double profit = profitOf(bet);
                String type = null;
                String description = null;
                if (RESULT_SUCCESS.equals(rec.getResult()) && Integer.valueOf(2).equals(bet.getResult())) {
                    type = "推荐成功却亏损";
                    description = "推荐方向命中，但投注选项或金额与推荐不一致";
                } else if (RESULT_FAIL.equals(rec.getResult()) && Integer.valueOf(1).equals(bet.getResult())) {
                    type = "推荐失败却盈利";
                    description = "未按推荐出手反而盈利，可复盘独立判断依据";
                } else if (isDirectionConflict(rec.getRecommendation(), bet.getBetOption())) {
                    type = "方向偏离";
                    description = "推荐方向与投注选项相反";
                }
                if (type != null) {
                    deviations.add(new RecommendStatisticsResponse.Deviation(
                            bet.getBetDate().toString(), matchDescOf(bet), displayName(rec.getRecommender()),
                            rec.getRecommendation() == null ? "" : rec.getRecommendation(),
                            resultText(rec.getResult()), bet.getBetOption() == null ? "" : bet.getBetOption(),
                            decimalOf(bet.getBetAmount()), round2(profit), type, description));
                }
            }
        }

        // 漏跟：推荐成功但该场比赛没有对应投注记录
        for (RecommendRecord rec : recommends) {
            if (!RESULT_SUCCESS.equals(rec.getResult()) || rec.getRecommendDate() == null) continue;
            String key = rec.getRecommendDate() + "|" + matchKey(rec.getMatchDesc());
            if (betIndex.containsKey(key)) continue;
            deviations.add(new RecommendStatisticsResponse.Deviation(
                    rec.getRecommendDate().toString(), rec.getMatchDesc() == null ? "" : rec.getMatchDesc(),
                    displayName(rec.getRecommender()),
                    rec.getRecommendation() == null ? "" : rec.getRecommendation(),
                    resultText(rec.getResult()), "", 0, 0, "漏跟", "推荐成功但未记录对应跟单"));
        }

        deviations.sort(Comparator.comparing(RecommendStatisticsResponse.Deviation::getDate).reversed());
        return deviations.size() > 50 ? deviations.subList(0, 50) : deviations;
    }

    private RecommendStatisticsResponse.Backtest buildBacktest(List<RecommendRecord> recommends,
                                                               List<BettingRecord> bettings) {
        TreeSet<String> dateSet = new TreeSet<>();
        Map<String, Map<String, Double>> dailyByRecommender = new LinkedHashMap<>();
        for (RecommendRecord rec : recommends) {
            if (rec.getRecommendDate() == null) continue;
            String date = rec.getRecommendDate().toString();
            dateSet.add(date);
            String name = displayName(rec.getRecommender());
            double delta = RESULT_SUCCESS.equals(rec.getResult()) ? FOLLOW_UNIT
                    : RESULT_FAIL.equals(rec.getResult()) ? -FOLLOW_UNIT : 0;
            dailyByRecommender.computeIfAbsent(name, k -> new LinkedHashMap<>())
                    .merge(date, delta, Double::sum);
        }

        Map<String, Double> dailyActual = new LinkedHashMap<>();
        for (BettingRecord bet : bettings) {
            if (bet.getBetDate() == null) continue;
            dateSet.add(bet.getBetDate().toString());
            dailyActual.merge(bet.getBetDate().toString(), profitOf(bet), Double::sum);
        }

        List<String> dates = new ArrayList<>(dateSet);
        if (dates.size() > 90) {
            dates = dates.subList(dates.size() - 90, dates.size());
        }
        String firstDate = dates.isEmpty() ? "" : dates.get(0);

        RecommendStatisticsResponse.Backtest backtest = new RecommendStatisticsResponse.Backtest();
        backtest.setDates(dates);
        for (Map.Entry<String, Map<String, Double>> entry : dailyByRecommender.entrySet()) {
            backtest.getSeries().add(new RecommendStatisticsResponse.Series(
                    entry.getKey(), cumulative(dates, firstDate, entry.getValue())));
        }
        backtest.getSeries().add(new RecommendStatisticsResponse.Series("实际投注净收益", cumulative(dates, firstDate, dailyActual)));
        return backtest;
    }

    private List<Double> cumulative(List<String> dates, String firstDate, Map<String, Double> dailyDelta) {
        List<Double> result = new ArrayList<>();
        double running = dailyDelta.getOrDefault(firstDate, 0.0);
        for (String date : dates) {
            if (!date.equals(firstDate)) {
                running += dailyDelta.getOrDefault(date, 0.0);
            }
            result.add(round2(running));
        }
        return result;
    }

    private List<String> buildInsights(RecommendStatisticsResponse response) {
        List<String> insights = new ArrayList<>();
        List<RecommendStatisticsResponse.RecommenderRank> rankings = response.getRankings();
        if (!rankings.isEmpty()) {
            RecommendStatisticsResponse.RecommenderRank top = rankings.get(0);
            insights.add(String.format("推荐人「%s」胜率最高（%.1f%%，%d 场已判定，最长连红 %d 场），按每场固定 100 元模拟累计 %+.0f 元。",
                    top.getRecommender(), top.getWinRate(), top.getWinCount() + top.getLoseCount(),
                    top.getMaxRedStreak(), top.getProfit()));
            long insufficient = rankings.stream().filter(RecommendStatisticsResponse.RecommenderRank::isSampleInsufficient).count();
            if (insufficient > 0) {
                insights.add(String.format("有 %d 位推荐人样本不足 10 场，胜率与连红数据仅供观察，不宜据此加大跟单金额。", insufficient));
            }
        }

        RecommendStatisticsResponse.Attribution attr = response.getAttribution();
        insights.add(String.format("实际投注中跟单 %d 笔净收益 %+.0f 元，自选 %d 笔净收益 %+.0f 元；按比赛匹配到推荐记录 %d 笔。",
                attr.getByRecommender().stream().mapToInt(RecommendStatisticsResponse.FollowGroup::getBetCount).sum(),
                attr.getFollowProfit(), attr.getSelfBetCount(), attr.getSelfProfit(), attr.getMatchedBetCount()));

        List<RecommendStatisticsResponse.Deviation> deviations = response.getDeviations();
        if (!deviations.isEmpty()) {
            long missCount = deviations.stream().filter(d -> "漏跟".equals(d.getType())).count();
            insights.add(String.format("共发现 %d 处跟单偏差（含 %d 场推荐成功却漏跟），可在下方明细逐场复盘。", deviations.size(), missCount));
        } else {
            insights.add("暂未发现跟单偏差；投注记录与推荐记录按「日期 + 对阵」匹配后可自动识别改选项、改金额与漏跟。");
        }
        return insights;
    }

    private String displayName(String name) {
        return StringUtils.hasText(name) ? name.trim() : UNNAMED;
    }

    private String resultText(String result) {
        if (RESULT_SUCCESS.equals(result) || "成功".equals(result)) return "成功";
        if (RESULT_FAIL.equals(result) || "失败".equals(result)) return "失败";
        if ("2".equals(result) || "比赛中断".equals(result)) return "比赛中断";
        return "待定";
    }

    private boolean isDirectionConflict(String recommendation, String betOption) {
        if (!StringUtils.hasText(recommendation) || !StringUtils.hasText(betOption)) return false;
        String r = recommendation.replaceAll("\\s+", "");
        String b = betOption.replaceAll("\\s+", "");
        return (r.contains("胜") && b.contains("负") && !r.contains("负"))
                || (r.contains("负") && b.contains("胜") && !r.contains("胜"));
    }

    private String matchKey(String desc) {
        if (!StringUtils.hasText(desc)) return "";
        String s = desc.replaceAll("[\\s()（）\\-_.·,，]+", "").toLowerCase(Locale.ROOT);
        int idx = s.indexOf("vs");
        if (idx < 0) return normalizeTeam(s);
        return normalizeTeam(s.substring(0, idx)) + "|" + normalizeTeam(s.substring(idx + 2));
    }

    private String normalizeTeam(String team) {
        return team == null ? "" : team.replaceAll("[\\s()（）\\-_.·,，]+", "").toLowerCase(Locale.ROOT);
    }

    private String matchDescOf(BettingRecord bet) {
        return (bet.getHomeTeam() == null ? "" : bet.getHomeTeam()) + "vs" + (bet.getAwayTeam() == null ? "" : bet.getAwayTeam());
    }

    private double decimalOf(BigDecimal value) {
        return value != null ? value.doubleValue() : 0;
    }

    /** 统一盈亏口径：中奖 +win_amount，未中奖 -bet_amount，其他 0 */
    private double profitOf(BettingRecord record) {
        if (Integer.valueOf(1).equals(record.getResult())) return decimalOf(record.getWinAmount());
        if (Integer.valueOf(2).equals(record.getResult())) return -decimalOf(record.getBetAmount());
        return 0;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
