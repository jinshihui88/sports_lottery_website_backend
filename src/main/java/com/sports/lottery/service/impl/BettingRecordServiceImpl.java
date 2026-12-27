package com.sports.lottery.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sports.lottery.dto.BettingRecordQuery;
import com.sports.lottery.dto.BettingRecordRequest;
import com.sports.lottery.dto.DisciplineStatisticsResponse;
import com.sports.lottery.dto.RiskStatisticsResponse;
import com.sports.lottery.dto.SettleRequest;
import com.sports.lottery.entity.BettingRecord;
import com.sports.lottery.entity.UserSetting;
import com.sports.lottery.mapper.BettingRecordMapper;
import com.sports.lottery.service.BettingRecordService;
import com.sports.lottery.service.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 投注记录服务实现类
 * 
 * @author CodeBuddy
 * @since 2024-01-01
 */
@Service
@RequiredArgsConstructor
public class BettingRecordServiceImpl extends ServiceImpl<BettingRecordMapper, BettingRecord>
        implements BettingRecordService {

    /** 投注结果：中奖 */
    private static final Integer RESULT_WIN = 1;

    /** 投注结果：未中奖 */
    private static final Integer RESULT_LOSE = 2;

    /** 投注结果：走水（本金退回，不计盈亏） */
    private static final Integer RESULT_PUSH = 3;

    /** 预设投注理由及展示顺序 */
    private static final List<String> REASON_ORDER = List.of("情报", "模型", "跟单", "感觉");

    private final BettingRecordMapper bettingRecordMapper;
    private final UserSettingService userSettingService;

    @Override
    public IPage<BettingRecord> getRecordPage(BettingRecordQuery query) {
        Page<BettingRecord> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<BettingRecord> wrapper = new LambdaQueryWrapper<>();

        // 用户ID条件
        if (query.getUserId() != null) {
            wrapper.eq(BettingRecord::getUserId, query.getUserId());
        }

        // 日期范围条件
        if (query.getStartDate() != null) {
            wrapper.ge(BettingRecord::getBetDate, query.getStartDate());
        }
        if (query.getEndDate() != null) {
            wrapper.le(BettingRecord::getBetDate, query.getEndDate());
        }

        // 运动类型条件
        if (StringUtils.hasText(query.getSportType())) {
            wrapper.eq(BettingRecord::getSportType, query.getSportType());
        }

        // 联赛名称
        if (StringUtils.hasText(query.getLeague())) {
            wrapper.like(BettingRecord::getLeague, query.getLeague());
        }

        // 投注类型条件
        if (StringUtils.hasText(query.getBetType())) {
            wrapper.eq(BettingRecord::getBetType, query.getBetType());
        }

        // 投注结果结果条件
        if (query.getResult() != null) {
            wrapper.eq(BettingRecord::getResult, query.getResult());
        }
        // 按创建时间倒序
        wrapper.orderByDesc(BettingRecord::getCreateTime);
        return page(page, wrapper);
    }

    @Override
    public boolean addRecord(Long userId, BettingRecordRequest request) {
        BettingRecord record = new BettingRecord();
        record.setUserId(userId);
        record.setBetDate(request.getBetDate());
        record.setLeague(request.getLeague());
        record.setHomeTeam(request.getHomeTeam());
        record.setAwayTeam(request.getAwayTeam());
        record.setBetType(request.getBetType());
        record.setBetOption(request.getBetOption());
        record.setOdds(request.getOdds());
        record.setBetAmount(request.getBetAmount());
        record.setResult(request.getResult());

        record.setWinAmount(request.getWinAmount());
        record.setProfitLoss(calculateProfitLoss(request));
        record.setNotes(request.getNotes());
        record.setSportType(request.getSportType());
        record.setReasonType(request.getReasonType());
        record.setConfidence(request.getConfidence());
        record.setIsPlanned(request.getIsPlanned());
        record.setRiskOverride(request.getRiskOverride());
        record.setCreateBy(String.valueOf(userId));
        return save(record);
    }

    @Override
    public boolean batchAddRecords(Long userId, List<BettingRecordRequest> requests) {
        List<BettingRecord> records = requests.stream().map(request -> {
            BettingRecord record = new BettingRecord();
            record.setUserId(userId);
            record.setBetDate(request.getBetDate());
            record.setLeague(request.getLeague());
            record.setHomeTeam(request.getHomeTeam());
            record.setAwayTeam(request.getAwayTeam());
            record.setBetType(request.getBetType());
            record.setBetOption(request.getBetOption());
            record.setOdds(request.getOdds());
            record.setBetAmount(request.getBetAmount());
            record.setResult(request.getResult());

            record.setWinAmount(request.getWinAmount());
            record.setProfitLoss(calculateProfitLoss(request));
            record.setNotes(request.getNotes());
            record.setSportType(request.getSportType());
            record.setReasonType(request.getReasonType());
            record.setConfidence(request.getConfidence());
            record.setIsPlanned(request.getIsPlanned());
        record.setRiskOverride(request.getRiskOverride());
            return record;
        }).collect(java.util.stream.Collectors.toList());
        return saveBatch(records);
    }

    @Override
    public boolean updateRecord(Long recordId, BettingRecordRequest request) {
        BettingRecord record = getById(recordId);
        if (record == null) {
            throw new RuntimeException("投注记录不存在");
        }

        record.setBetDate(request.getBetDate());
        record.setLeague(request.getLeague());
        record.setHomeTeam(request.getHomeTeam());
        record.setAwayTeam(request.getAwayTeam());
        record.setBetType(request.getBetType());
        record.setBetOption(request.getBetOption());
        record.setOdds(request.getOdds());
        record.setBetAmount(request.getBetAmount());
        record.setResult(request.getResult());
        record.setWinAmount(request.getWinAmount());
        record.setProfitLoss(calculateProfitLoss(request));
        record.setNotes(request.getNotes());
        record.setSportType(request.getSportType());
        record.setReasonType(request.getReasonType());
        record.setConfidence(request.getConfidence());
        record.setIsPlanned(request.getIsPlanned());
        record.setRiskOverride(request.getRiskOverride());
        record.setUpdateTime(LocalDateTime.now());
        return updateById(record);
    }

    @Override
    public boolean deleteRecord(Long recordId) {
        return removeById(recordId);
    }

    @Override
    public boolean batchDeleteRecords(List<Long> recordIds) {
        return removeByIds(recordIds);
    }

    @Override
    public Map<String, Object> getUserStatistics(Long userId, LocalDate startDate, LocalDate endDate) {
        LambdaQueryWrapper<BettingRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BettingRecord::getUserId, userId);
        if (startDate != null) {
            wrapper.ge(BettingRecord::getBetDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(BettingRecord::getBetDate, endDate);
        }

        List<BettingRecord> records = list(wrapper);

        // 统一统计口径：win_amount 为净赢利，净收益 = 总中奖金额 - 未中奖投注金额
        BigDecimal totalAmount = records.stream()
                .map(BettingRecord::getBetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalWinning = records.stream()
                .map(record -> record.getWinAmount() != null ? record.getWinAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal loseBetAmount = records.stream()
                .filter(record -> RESULT_LOSE.equals(record.getResult()))
                .map(BettingRecord::getBetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal netProfit = totalWinning.subtract(loseBetAmount);

        long totalBets = records.size();
        long winCount = records.stream()
                .filter(record -> RESULT_WIN.equals(record.getResult()))
                .count();
        long loseCount = records.stream()
                .filter(record -> RESULT_LOSE.equals(record.getResult()))
                .count();
        long pushCount = records.stream()
                .filter(record -> RESULT_PUSH.equals(record.getResult()))
                .count();
        long pendingCount = records.stream()
                .filter(record -> record.getResult() == null)
                .count();

        Map<String, Object> statistics = new LinkedHashMap<>();
        statistics.put("totalBets", totalBets);
        statistics.put("totalAmount", totalAmount);
        statistics.put("totalWinning", totalWinning);
        statistics.put("netProfit", netProfit);
        statistics.put("winCount", winCount);
        statistics.put("loseCount", loseCount);
        statistics.put("pushCount", pushCount);
        statistics.put("pendingCount", pendingCount);

        // 胜率（百分比，保留两位小数；分母为已结算场次，不含待开奖与走水）
        long settledCount = winCount + loseCount;
        double winRate = settledCount > 0 ? (double) winCount / settledCount * 100 : 0;
        statistics.put("winRate", Math.round(winRate * 100.0) / 100.0);

        // 平均单注金额
        BigDecimal avgBetAmount = totalBets > 0
                ? totalAmount.divide(BigDecimal.valueOf(totalBets), 2, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        statistics.put("avgBetAmount", avgBetAmount);
        return statistics;
    }

    /**
     * 计算单条记录的盈亏金额。
     * 约定 win_amount 为净赢利（投注额 ×（赔率 - 1））：
     * 中奖：+中奖金额；未中奖：-投注金额；待开奖：0。
     */
    private BigDecimal calculateProfitLoss(BettingRecordRequest request) {
        BigDecimal betAmount = request.getBetAmount() != null ? request.getBetAmount() : BigDecimal.ZERO;
        if (RESULT_WIN.equals(request.getResult())) {
            return request.getWinAmount() != null ? request.getWinAmount() : BigDecimal.ZERO;
        }
        if (RESULT_LOSE.equals(request.getResult())) {
            return betAmount.negate();
        }
        return BigDecimal.ZERO;
    }

    @Override
    public List<Map<String, Object>> getDailyStatistics(Long userId, LocalDate startDate, LocalDate endDate) {
        return bettingRecordMapper.getDailyStatistics(userId, startDate, endDate);
    }

    @Override
    public List<Map<String, Object>> getLeagueStatistics(Long userId, LocalDate startDate, LocalDate endDate) {
        return bettingRecordMapper.getLeagueStatistics(userId, startDate, endDate);
    }

    @Override
    public List<Map<String, Object>> getBetTypeStatistics(Long userId, LocalDate startDate, LocalDate endDate) {
        return bettingRecordMapper.getBetTypeStatistics(userId, startDate, endDate);
    }

    @Override
    public DisciplineStatisticsResponse getDisciplineStatistics(Long userId) {
        List<BettingRecord> records = list(new LambdaQueryWrapper<BettingRecord>()
                .eq(BettingRecord::getUserId, userId)
                .orderByAsc(BettingRecord::getBetDate)
                .orderByAsc(BettingRecord::getId));

        DisciplineStatisticsResponse response = new DisciplineStatisticsResponse();
        int totalBets = records.size();
        response.setTotalBets(totalBets);

        if (totalBets == 0) {
            response.setDimensions(buildDimensions(0, 0, 0, 0, 0, false, false));
            response.setInsights(List.of("还没有投注记录，先添加几笔，再来看你的纪律画像。"));
            return response;
        }

        // 纪律字段填写情况
        long filledCount = records.stream()
                .filter(r -> r.getIsPlanned() != null || r.getConfidence() != null || StringUtils.hasText(r.getReasonType()))
                .count();
        long completeCount = records.stream()
                .filter(r -> r.getIsPlanned() != null && r.getConfidence() != null && StringUtils.hasText(r.getReasonType()))
                .count();
        response.setFilledCount((int) filledCount);
        response.setFillRate(round2(filledCount * 100.0 / totalBets));

        // 1. 计划性：计划内投注占比
        List<BettingRecord> plannedTagged = records.stream().filter(r -> r.getIsPlanned() != null).toList();
        boolean hasPlanData = !plannedTagged.isEmpty();
        long plannedCount = plannedTagged.stream().filter(r -> Integer.valueOf(1).equals(r.getIsPlanned())).count();
        int planScore = hasPlanData ? (int) Math.round(plannedCount * 100.0 / plannedTagged.size()) : 0;

        // 2. 克制力：单日投注不超过 3 笔得满分，每超 1 笔扣 20 分
        Map<LocalDate, List<BettingRecord>> byDate = records.stream()
                .collect(Collectors.groupingBy(BettingRecord::getBetDate, LinkedHashMap::new, Collectors.toList()));
        int overLimitDays = 0;
        int maxBetsPerDay = 0;
        int dayScoreSum = 0;
        for (List<BettingRecord> dayRecords : byDate.values()) {
            int count = dayRecords.size();
            maxBetsPerDay = Math.max(maxBetsPerDay, count);
            if (count > 3) {
                overLimitDays++;
            }
            dayScoreSum += Math.max(0, 100 - Math.max(0, count - 3) * 20);
        }
        int restraintScore = byDate.isEmpty() ? 0 : (int) Math.round(dayScoreSum * 1.0 / byDate.size());

        // 3. 追单控制：同一天内上一笔未中奖、下一笔金额增加即视为追单
        int chaseCount = 0;
        int followUps = 0;
        double chaseRatioSum = 0;
        for (List<BettingRecord> dayRecords : byDate.values()) {
            for (int i = 1; i < dayRecords.size(); i++) {
                followUps++;
                BettingRecord prev = dayRecords.get(i - 1);
                BettingRecord curr = dayRecords.get(i);
                if (!RESULT_LOSE.equals(prev.getResult())) {
                    continue;
                }
                BigDecimal prevAmount = prev.getBetAmount() != null ? prev.getBetAmount() : BigDecimal.ZERO;
                BigDecimal currAmount = curr.getBetAmount() != null ? curr.getBetAmount() : BigDecimal.ZERO;
                if (prevAmount.compareTo(BigDecimal.ZERO) > 0 && currAmount.compareTo(prevAmount) > 0) {
                    chaseCount++;
                    chaseRatioSum += currAmount.subtract(prevAmount)
                            .divide(prevAmount, 4, RoundingMode.HALF_UP).doubleValue() * 100;
                }
            }
        }
        int chaseScore = followUps > 0 ? (int) Math.round((1 - (double) chaseCount / followUps) * 100) : 100;

        // 4. 信心校准：高信心(4-5)与低信心(1-2)的胜率差
        List<BettingRecord> confidenceTagged = records.stream().filter(r -> r.getConfidence() != null).toList();
        boolean hasConfidenceData = !confidenceTagged.isEmpty();
        List<BettingRecord> highConfidence = confidenceTagged.stream().filter(r -> r.getConfidence() >= 4).toList();
        List<BettingRecord> lowConfidence = confidenceTagged.stream().filter(r -> r.getConfidence() <= 2).toList();
        double highWinRate = highConfidence.isEmpty() ? -1 : winRateOf(highConfidence);
        double lowWinRate = lowConfidence.isEmpty() ? -1 : winRateOf(lowConfidence);
        int calibrationScore = 0;
        if (hasConfidenceData) {
            if (highWinRate >= 0 && lowWinRate >= 0) {
                double gap = highWinRate - lowWinRate;
                calibrationScore = (int) Math.round(Math.max(0, Math.min(100, 50 + gap * 50)));
            } else {
                // 只覆盖高信心或低信心一端时给中性分
                calibrationScore = 50;
            }
        }

        // 5. 记录完整度：理由/信心/计划三项齐全的占比
        int completenessScore = (int) Math.round(completeCount * 100.0 / totalBets);

        // 综合评分：只统计已有数据的维度；克制力、追单控制、完整度始终参与
        double weightSum = 0;
        double scoreSum = 0;
        weightSum += 0.20;
        scoreSum += restraintScore * 0.20;
        weightSum += 0.25;
        scoreSum += chaseScore * 0.25;
        weightSum += 0.15;
        scoreSum += completenessScore * 0.15;
        if (hasPlanData) {
            weightSum += 0.25;
            scoreSum += planScore * 0.25;
        }
        if (hasConfidenceData) {
            weightSum += 0.15;
            scoreSum += calibrationScore * 0.15;
        }
        response.setDisciplineScore((int) Math.round(scoreSum / weightSum));

        response.setDimensions(buildDimensions(planScore, restraintScore, chaseScore, calibrationScore, completenessScore, hasPlanData, hasConfidenceData));

        // 分组统计
        List<DisciplineStatisticsResponse.GroupStat> reasonStats = buildReasonStats(records);
        response.setReasonStats(reasonStats);
        response.setConfidenceStats(buildConfidenceStats(confidenceTagged));

        // 自动洞察
        List<String> insights = new ArrayList<>();
        if (chaseCount > 0) {
            insights.add(String.format("未中奖后有 %d 次加注（占后续投注的 %.0f%%，平均加注 %.0f%%），追单会放大亏损，亏损后建议按原金额或停手。",
                    chaseCount, chaseCount * 100.0 / followUps, chaseRatioSum / chaseCount));
        } else if (followUps > 0) {
            insights.add("未发现亏损后加注的情况，亏损后的出手很克制。");
        }
        if (overLimitDays > 0) {
            insights.add(String.format("有 %d 天单日投注超过 3 笔（最多 %d 笔），出手频率偏高，注意控制单日出手次数。", overLimitDays, maxBetsPerDay));
        }

        List<DisciplineStatisticsResponse.GroupStat> qualified = reasonStats.stream()
                .filter(s -> s.getBetCount() >= 2)
                .toList();
        if (!qualified.isEmpty()) {
            DisciplineStatisticsResponse.GroupStat best = qualified.stream()
                    .max(Comparator.comparing(DisciplineStatisticsResponse.GroupStat::getNetProfit)).orElseThrow();
            DisciplineStatisticsResponse.GroupStat worst = qualified.stream()
                    .min(Comparator.comparing(DisciplineStatisticsResponse.GroupStat::getNetProfit)).orElseThrow();
            if (best.getNetProfit().compareTo(BigDecimal.ZERO) > 0) {
                insights.add(String.format("「%s」类投注 %d 笔，胜率 %.0f%%，净收益 +¥%s，是目前最稳定的出手依据。",
                        best.getLabel(), best.getBetCount(), best.getWinRate(), best.getNetProfit().toPlainString()));
            }
            if (!worst.getLabel().equals(best.getLabel()) && worst.getNetProfit().compareTo(BigDecimal.ZERO) < 0) {
                insights.add(String.format("「%s」类投注 %d 笔，胜率 %.0f%%，净收益 -¥%s，建议减少这类出手。",
                        worst.getLabel(), worst.getBetCount(), worst.getWinRate(), worst.getNetProfit().abs().toPlainString()));
            }
        }

        if (highWinRate >= 0 && lowWinRate >= 0) {
            insights.add(String.format("信心 4~5 的投注胜率 %.0f%%，信心 1~2 仅 %.0f%%，%s",
                    highWinRate * 100, lowWinRate * 100,
                    highWinRate >= lowWinRate ? "高信心判断更可靠。" : "高信心组反而不如低信心组，信心评估需要校准。"));
        }

        if (hasPlanData) {
            List<BettingRecord> planned = plannedTagged.stream().filter(r -> Integer.valueOf(1).equals(r.getIsPlanned())).toList();
            List<BettingRecord> unplanned = plannedTagged.stream().filter(r -> Integer.valueOf(0).equals(r.getIsPlanned())).toList();
            StringBuilder sb = new StringBuilder();
            if (!planned.isEmpty()) {
                sb.append(String.format("计划内投注 %d 笔，胜率 %.0f%%；", planned.size(), winRateOf(planned) * 100));
            }
            if (!unplanned.isEmpty()) {
                sb.append(String.format("计划外投注 %d 笔，胜率 %.0f%%", unplanned.size(), winRateOf(unplanned) * 100));
                BigDecimal unplannedProfit = netProfitOf(unplanned);
                if (unplannedProfit.compareTo(BigDecimal.ZERO) < 0) {
                    sb.append(String.format("，合计亏损 ¥%s", unplannedProfit.abs().toPlainString()));
                }
                sb.append("。");
            }
            insights.add(sb.toString().replaceAll("；$", "。").trim());
        }

        if (completeCount < totalBets) {
            insights.add(String.format("还有 %d 条记录未填写完整的复盘信息（理由/信心/是否计划内），补录后评分与洞察会更准确。", totalBets - completeCount));
        }
        response.setInsights(insights);
        return response;
    }

    private List<DisciplineStatisticsResponse.Dimension> buildDimensions(int planScore, int restraintScore, int chaseScore,
                                                                        int calibrationScore, int completenessScore,
                                                                        boolean hasPlanData, boolean hasConfidenceData) {
        List<DisciplineStatisticsResponse.Dimension> dimensions = new ArrayList<>();
        dimensions.add(new DisciplineStatisticsResponse.Dimension("plan", "计划性", planScore,
                hasPlanData ? "计划内投注的占比" : "尚未标注是否计划内"));
        dimensions.add(new DisciplineStatisticsResponse.Dimension("restraint", "克制力", restraintScore,
                "单日投注不超过 3 笔，超出越多扣分越多"));
        dimensions.add(new DisciplineStatisticsResponse.Dimension("chase", "追单控制", chaseScore,
                "未中奖后不追加投注金额"));
        dimensions.add(new DisciplineStatisticsResponse.Dimension("calibration", "信心校准", calibrationScore,
                hasConfidenceData ? "高信心投注胜率是否高于低信心" : "尚未填写信心等级"));
        dimensions.add(new DisciplineStatisticsResponse.Dimension("completeness", "记录完整度", completenessScore,
                "理由/信心/是否计划内三项齐全的比例"));
        return dimensions;
    }

    private List<DisciplineStatisticsResponse.GroupStat> buildReasonStats(List<BettingRecord> records) {
        Map<String, List<BettingRecord>> grouped = new LinkedHashMap<>();
        for (String reason : REASON_ORDER) {
            List<BettingRecord> list = records.stream().filter(r -> reason.equals(r.getReasonType())).toList();
            if (!list.isEmpty()) {
                grouped.put(reason, list);
            }
        }
        records.stream()
                .filter(r -> StringUtils.hasText(r.getReasonType()) && !REASON_ORDER.contains(r.getReasonType()))
                .collect(Collectors.groupingBy(BettingRecord::getReasonType, LinkedHashMap::new, Collectors.toList()))
                .forEach(grouped::putIfAbsent);

        List<DisciplineStatisticsResponse.GroupStat> stats = new ArrayList<>();
        grouped.forEach((label, list) -> stats.add(toGroupStat(label, list)));
        return stats;
    }

    private List<DisciplineStatisticsResponse.GroupStat> buildConfidenceStats(List<BettingRecord> confidenceTagged) {
        List<DisciplineStatisticsResponse.GroupStat> stats = new ArrayList<>();
        for (int level = 5; level >= 1; level--) {
            final int current = level;
            List<BettingRecord> list = confidenceTagged.stream().filter(r -> r.getConfidence() == current).toList();
            if (!list.isEmpty()) {
                stats.add(toGroupStat(current + " 星", list));
            }
        }
        return stats;
    }

    private DisciplineStatisticsResponse.GroupStat toGroupStat(String label, List<BettingRecord> list) {
        DisciplineStatisticsResponse.GroupStat stat = new DisciplineStatisticsResponse.GroupStat();
        stat.setLabel(label);
        stat.setBetCount(list.size());
        long winCount = list.stream().filter(r -> RESULT_WIN.equals(r.getResult())).count();
        stat.setWinCount((int) winCount);
        stat.setWinRate(round2(list.isEmpty() ? 0 : winCount * 100.0 / list.size()));
        stat.setTotalAmount(sumBetAmount(list));
        stat.setNetProfit(netProfitOf(list));
        return stat;
    }

    private BigDecimal sumBetAmount(List<BettingRecord> list) {
        return list.stream()
                .map(BettingRecord::getBetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 净收益：中奖计 win_amount（净赢利），未中奖扣投注金额，待开奖计 0 */
    private BigDecimal netProfitOf(List<BettingRecord> list) {
        return list.stream().map(record -> {
            if (RESULT_WIN.equals(record.getResult())) {
                return record.getWinAmount() != null ? record.getWinAmount() : BigDecimal.ZERO;
            }
            if (RESULT_LOSE.equals(record.getResult())) {
                return record.getBetAmount() != null ? record.getBetAmount().negate() : BigDecimal.ZERO;
            }
            return BigDecimal.ZERO;
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private double winRateOf(List<BettingRecord> list) {
        if (list.isEmpty()) {
            return 0;
        }
        long winCount = list.stream().filter(r -> RESULT_WIN.equals(r.getResult())).count();
        return (double) winCount / list.size();
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public RiskStatisticsResponse getRiskStatistics(Long userId) {
        UserSetting setting = userSettingService.getOrDefault(userId);
        RiskStatisticsResponse response = new RiskStatisticsResponse();
        response.setBankroll(setting.getBankroll());
        response.setMaxSingleBetPct(setting.getMaxSingleBetPct());
        response.setDailyStopLoss(setting.getDailyStopLoss());
        response.setWeeklyStopLoss(setting.getWeeklyStopLoss());
        response.setCooldownLosses(setting.getCooldownLosses());
        response.setMaxSingleBetAmount(setting.getBankroll()
                .multiply(setting.getMaxSingleBetPct())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));

        List<BettingRecord> records = list(new LambdaQueryWrapper<BettingRecord>()
                .eq(BettingRecord::getUserId, userId)
                .orderByAsc(BettingRecord::getBetDate)
                .orderByAsc(BettingRecord::getId));

        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        LocalDate monthStart = today.withDayOfMonth(1);

        BigDecimal todayBetAmount = BigDecimal.ZERO;
        BigDecimal todayNetProfit = BigDecimal.ZERO;
        BigDecimal weekBetAmount = BigDecimal.ZERO;
        BigDecimal weekNetProfit = BigDecimal.ZERO;
        BigDecimal monthBetAmount = BigDecimal.ZERO;
        BigDecimal monthNetProfit = BigDecimal.ZERO;
        int riskOverrideCount = 0;

        // 权益曲线与回撤（初始权益 = 设定本金，逐笔加减盈亏）
        BigDecimal equity = setting.getBankroll();
        BigDecimal peak = setting.getBankroll();
        BigDecimal maxDrawdown = BigDecimal.ZERO;
        BigDecimal peakAtMax = peak;

        for (BettingRecord record : records) {
            LocalDate betDate = record.getBetDate();
            BigDecimal betAmount = record.getBetAmount() != null ? record.getBetAmount() : BigDecimal.ZERO;
            BigDecimal profit = singleProfit(record);

            if (betDate != null && !betDate.isAfter(today) && !betDate.isBefore(today)) {
                todayBetAmount = todayBetAmount.add(betAmount);
                todayNetProfit = todayNetProfit.add(profit);
            }
            if (betDate != null && !betDate.isBefore(weekStart) && !betDate.isAfter(weekEnd)) {
                weekBetAmount = weekBetAmount.add(betAmount);
                weekNetProfit = weekNetProfit.add(profit);
            }
            if (betDate != null && !betDate.isBefore(monthStart) && !betDate.isAfter(today)) {
                monthBetAmount = monthBetAmount.add(betAmount);
                monthNetProfit = monthNetProfit.add(profit);
            }
            if (Integer.valueOf(1).equals(record.getRiskOverride())) {
                riskOverrideCount++;
            }

            equity = equity.add(profit);
            if (equity.compareTo(peak) > 0) {
                peak = equity;
            }
            BigDecimal drawdown = peak.subtract(equity);
            if (drawdown.compareTo(maxDrawdown) > 0) {
                maxDrawdown = drawdown;
                peakAtMax = peak;
            }
        }

        BigDecimal currentDrawdown = peak.subtract(equity);
        BigDecimal maxDrawdownPct = peakAtMax.compareTo(BigDecimal.ZERO) > 0
                ? maxDrawdown.multiply(BigDecimal.valueOf(100)).divide(peakAtMax, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal todayLoss = todayNetProfit.compareTo(BigDecimal.ZERO) < 0 ? todayNetProfit.negate() : BigDecimal.ZERO;
        BigDecimal weekLoss = weekNetProfit.compareTo(BigDecimal.ZERO) < 0 ? weekNetProfit.negate() : BigDecimal.ZERO;
        BigDecimal dailyRemaining = setting.getDailyStopLoss().subtract(todayLoss).max(BigDecimal.ZERO);
        BigDecimal weeklyRemaining = setting.getWeeklyStopLoss().subtract(weekLoss).max(BigDecimal.ZERO);

        // 当前连盈/连亏（从最后一笔往前数，跳过待开奖）
        int streak = 0;
        for (int i = records.size() - 1; i >= 0; i--) {
            Integer result = records.get(i).getResult();
            if (RESULT_WIN.equals(result)) {
                if (streak < 0) break;
                streak++;
            } else if (RESULT_LOSE.equals(result)) {
                if (streak > 0) break;
                streak--;
            }
        }

        boolean dailyStopTriggered = setting.getDailyStopLoss().compareTo(BigDecimal.ZERO) > 0
                && todayLoss.compareTo(setting.getDailyStopLoss()) >= 0;
        boolean weeklyStopTriggered = setting.getWeeklyStopLoss().compareTo(BigDecimal.ZERO) > 0
                && weekLoss.compareTo(setting.getWeeklyStopLoss()) >= 0;
        int loseStreak = streak < 0 ? -streak : 0;
        boolean cooldownTriggered = loseStreak >= setting.getCooldownLosses();

        response.setTodayBetAmount(todayBetAmount);
        response.setTodayNetProfit(todayNetProfit);
        response.setTodayLoss(todayLoss);
        response.setTodayStopRemaining(dailyRemaining);
        response.setWeekBetAmount(weekBetAmount);
        response.setWeekNetProfit(weekNetProfit);
        response.setWeekLoss(weekLoss);
        response.setWeekStopRemaining(weeklyRemaining);
        response.setMonthBetAmount(monthBetAmount);
        response.setMonthNetProfit(monthNetProfit);
        response.setCurrentDrawdown(currentDrawdown);
        response.setMaxDrawdown(maxDrawdown);
        response.setMaxDrawdownPct(maxDrawdownPct);
        response.setCurrentStreak(streak);
        response.setStreakType(streak > 0 ? "WIN" : streak < 0 ? "LOSE" : "NONE");
        response.setCurrentLoseStreak(loseStreak);
        response.setDailyStopTriggered(dailyStopTriggered);
        response.setWeeklyStopTriggered(weeklyStopTriggered);
        response.setCooldownTriggered(cooldownTriggered);
        response.setRiskOverrideCount(riskOverrideCount);

        List<String> alerts = new ArrayList<>();
        if (dailyStopTriggered) {
            alerts.add(String.format("今日已亏 ¥%s，已达单日止损线 ¥%s，建议立即停手复盘。",
                    todayLoss.toPlainString(), setting.getDailyStopLoss().toPlainString()));
        } else if (setting.getDailyStopLoss().compareTo(BigDecimal.ZERO) > 0
                && todayLoss.compareTo(setting.getDailyStopLoss().multiply(BigDecimal.valueOf(0.8))) >= 0) {
            alerts.add(String.format("今日已亏 ¥%s，距单日止损线仅 ¥%s。",
                    todayLoss.toPlainString(), dailyRemaining.toPlainString()));
        }
        if (weeklyStopTriggered) {
            alerts.add(String.format("本周已亏 ¥%s，已达单周止损线 ¥%s，建议暂停出手。",
                    weekLoss.toPlainString(), setting.getWeeklyStopLoss().toPlainString()));
        } else if (setting.getWeeklyStopLoss().compareTo(BigDecimal.ZERO) > 0
                && weekLoss.compareTo(setting.getWeeklyStopLoss().multiply(BigDecimal.valueOf(0.8))) >= 0) {
            alerts.add(String.format("本周已亏 ¥%s，距单周止损线仅 ¥%s。",
                    weekLoss.toPlainString(), weeklyRemaining.toPlainString()));
        }
        if (cooldownTriggered) {
            alerts.add(String.format("已连续亏损 %d 笔，触发连亏冷静期（阈值 %d 笔），建议先停一停。",
                    loseStreak, setting.getCooldownLosses()));
        }
        if (maxDrawdown.compareTo(BigDecimal.ZERO) > 0) {
            alerts.add(String.format("当前回撤 ¥%s，历史最大回撤 ¥%s（峰值回落 %s%%）。",
                    currentDrawdown.toPlainString(), maxDrawdown.toPlainString(), maxDrawdownPct.toPlainString()));
        }
        if (riskOverrideCount > 0) {
            alerts.add(String.format("有 %d 笔在资金守卫拦截后仍强行记录，建议复盘当时的情绪与理由。", riskOverrideCount));
        }
        response.setAlerts(alerts);

        if (dailyStopTriggered || weeklyStopTriggered || cooldownTriggered) {
            response.setRiskLevel("danger");
        } else if (!alerts.isEmpty()) {
            response.setRiskLevel("warning");
        } else {
            response.setRiskLevel("safe");
        }
        return response;
    }

    @Override
    public List<BettingRecord> getPendingRecords(Long userId) {
        return list(new LambdaQueryWrapper<BettingRecord>()
                .eq(BettingRecord::getUserId, userId)
                .isNull(BettingRecord::getResult)
                .orderByAsc(BettingRecord::getBetDate)
                .orderByAsc(BettingRecord::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean settleRecords(Long userId, List<SettleRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return false;
        }
        for (SettleRequest req : requests) {
            BettingRecord record = getById(req.getId());
            if (record == null || !userId.equals(record.getUserId())) {
                throw new RuntimeException("包含不存在或无权限的记录");
            }
            BigDecimal betAmount = record.getBetAmount() != null ? record.getBetAmount() : BigDecimal.ZERO;
            BigDecimal winAmount = BigDecimal.ZERO;
            BigDecimal profitLoss = BigDecimal.ZERO;

            if (Integer.valueOf(1).equals(req.getResult())) {
                // 中奖净赢利 = 投注额 ×（赔率 - 1），允许手动覆盖
                BigDecimal odds = record.getOdds() != null ? record.getOdds() : BigDecimal.ONE;
                winAmount = req.getWinAmount() != null ? req.getWinAmount()
                        : betAmount.multiply(odds.subtract(BigDecimal.ONE)).setScale(2, RoundingMode.HALF_UP);
                profitLoss = winAmount;
            } else if (Integer.valueOf(2).equals(req.getResult())) {
                profitLoss = betAmount.negate();
            }
            // 走水（3）：win_amount = 0、profit_loss = 0，净收益与胜率均不计入

            record.setResult(req.getResult());
            record.setWinAmount(winAmount);
            record.setProfitLoss(profitLoss);
            record.setHomeScore(req.getHomeScore());
            record.setAwayScore(req.getAwayScore());
            record.setUpdateTime(LocalDateTime.now());
            updateById(record);
        }
        return true;
    }

    /** 单条记录盈亏：中奖 +win_amount，未中奖 -bet_amount，待开奖 0 */
    private BigDecimal singleProfit(BettingRecord record) {
        if (RESULT_WIN.equals(record.getResult())) {
            return record.getWinAmount() != null ? record.getWinAmount() : BigDecimal.ZERO;
        }
        if (RESULT_LOSE.equals(record.getResult())) {
            return record.getBetAmount() != null ? record.getBetAmount().negate() : BigDecimal.ZERO;
        }
        return BigDecimal.ZERO;
    }

}
