package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 复盘报告结构化内容（由模型按 JSON 结构输出后解析）
 */
@Data
@Schema(description = "AI 复盘报告结构化内容")
public class AiReviewContent {

    /** 一句话结论 */
    @Schema(description = "一句话结论")
    private String headline;

    /** 做得好的地方 */
    @Schema(description = "亮点列表")
    private List<String> highlights = new ArrayList<>();

    /** 问题诊断列表 */
    @Schema(description = "问题诊断列表")
    private List<Problem> problems = new ArrayList<>();

    /** 行动建议列表 */
    @Schema(description = "行动建议列表")
    private List<String> actions = new ArrayList<>();

    /** 风险提示 */
    @Schema(description = "风险提示")
    private String riskWarning;

    /**
     * 问题诊断项
     */
    @Data
    @Schema(description = "问题诊断项")
    public static class Problem {

        /** 问题标题 */
        @Schema(description = "问题标题")
        private String title;

        /** 数据依据 */
        @Schema(description = "数据依据")
        private String evidence;

        /** 改进建议 */
        @Schema(description = "改进建议")
        private String suggestion;
    }
}
