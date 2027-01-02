package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 复盘教练追问响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "AI 复盘教练追问响应")
public class AiChatResponse {

    /** 关联的复盘报告ID，为空表示未绑定报告 */
    @Schema(description = "关联的复盘报告ID")
    private Long reviewId;

    /** 教练回答 */
    @Schema(description = "教练回答")
    private String answer;

    /** 使用的模型名称 */
    @Schema(description = "模型名称")
    private String model;
}
