package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 复盘生成请求
 */
@Data
@Schema(description = "AI 复盘生成请求")
public class AiReviewGenerateRequest {

    /** 统计区间编码：7d/30d/90d/all/custom，默认 all */
    @Schema(description = "统计区间编码：7d/30d/90d/all/custom，默认 all")
    private String range = "all";

    /** 自定义开始日期（range=custom 时必填），格式 yyyy-MM-dd */
    @Schema(description = "自定义开始日期，格式 yyyy-MM-dd")
    private String startDate;

    /** 自定义结束日期（range=custom 时必填），格式 yyyy-MM-dd */
    @Schema(description = "自定义结束日期，格式 yyyy-MM-dd")
    private String endDate;
}
