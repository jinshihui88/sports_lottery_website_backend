package com.sports.lottery.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sports.lottery.dto.BettingRecordQuery;
import com.sports.lottery.dto.BettingRecordRequest;
import com.sports.lottery.entity.BettingRecord;
import com.sports.lottery.mapper.BettingRecordMapper;
import com.sports.lottery.service.BettingRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    private final BettingRecordMapper bettingRecordMapper;

    @Override
    public IPage<BettingRecord> getRecordPage(BettingRecordQuery query) {
        Page<BettingRecord> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<BettingRecord> wrapper = new LambdaQueryWrapper<>();

        // 用户ID条件
        if (query.getUserId() != null) {
            wrapper.eq(BettingRecord::getUserId, query.getUserId());
        }

        // 日期范围条件
        /*if (query.getStartDate() != null) {
            wrapper.ge("match_date", query.getStartDate());
        }
        if (query.getEndDate() != null) {
            wrapper.le("match_date", query.getEndDate());
        }*/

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
        long pendingCount = totalBets - winCount - loseCount;

        Map<String, Object> statistics = new LinkedHashMap<>();
        statistics.put("totalBets", totalBets);
        statistics.put("totalAmount", totalAmount);
        statistics.put("totalWinning", totalWinning);
        statistics.put("netProfit", netProfit);
        statistics.put("winCount", winCount);
        statistics.put("loseCount", loseCount);
        statistics.put("pendingCount", pendingCount);

        // 胜率（百分比，保留两位小数）
        double winRate = totalBets > 0 ? (double) winCount / totalBets * 100 : 0;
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

}
