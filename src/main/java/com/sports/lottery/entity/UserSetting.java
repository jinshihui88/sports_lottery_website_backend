package com.sports.lottery.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户资金守卫规则设置
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_setting")
@Schema(description = "用户资金守卫规则")
public class UserSetting {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    /** 设定本金（元） */
    @TableField("bankroll")
    private BigDecimal bankroll;

    /** 单注上限占本金百分比（%） */
    @TableField("max_single_bet_pct")
    private BigDecimal maxSingleBetPct;

    /** 单日止损金额（元） */
    @TableField("daily_stop_loss")
    private BigDecimal dailyStopLoss;

    /** 单周止损金额（元） */
    @TableField("weekly_stop_loss")
    private BigDecimal weeklyStopLoss;

    /** 连续亏损多少笔触发冷静期 */
    @TableField("cooldown_losses")
    private Integer cooldownLosses;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
