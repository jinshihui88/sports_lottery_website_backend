package com.sports.lottery.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 复盘报告实体
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("ai_review")
@Schema(description = "AI 复盘报告")
public class AiReview {

    /** 主键ID */
    @Schema(description = "主键ID")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    @Schema(description = "用户ID")
    @TableField("user_id")
    private Long userId;

    /** 统计区间编码：7d/30d/90d/all/custom */
    @Schema(description = "统计区间编码")
    @TableField("range_code")
    private String rangeCode;

    /** 统计开始日期 */
    @Schema(description = "统计开始日期")
    @TableField("period_start")
    private LocalDate periodStart;

    /** 统计结束日期 */
    @Schema(description = "统计结束日期")
    @TableField("period_end")
    private LocalDate periodEnd;

    /** 一句话结论 */
    @Schema(description = "一句话结论")
    @TableField("headline")
    private String headline;

    /** 生成时使用的数据快照 JSON */
    @Schema(description = "数据快照 JSON")
    @TableField("snapshot_json")
    private String snapshotJson;

    /** 结构化复盘内容 JSON */
    @Schema(description = "结构化复盘内容 JSON")
    @TableField("content_json")
    private String contentJson;

    /** 模型原始输出 */
    @Schema(description = "模型原始输出")
    @TableField("raw_content")
    private String rawContent;

    /** 是否解析为结构化内容：1-是，0-否 */
    @Schema(description = "是否结构化：1-是，0-否")
    @TableField("structured")
    private Integer structured;

    /** 使用的模型名称 */
    @Schema(description = "模型名称")
    @TableField("model")
    private String model;

    /** 输入 token 数 */
    @Schema(description = "输入 token 数")
    @TableField("prompt_tokens")
    private Integer promptTokens;

    /** 输出 token 数 */
    @Schema(description = "输出 token 数")
    @TableField("completion_tokens")
    private Integer completionTokens;

    /** 创建时间 */
    @Schema(description = "创建时间")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 逻辑删除：0-未删除，1-已删除 */
    @Schema(description = "逻辑删除：0-未删除，1-已删除")
    @TableField("deleted")
    @TableLogic
    private Integer deleted;
}
