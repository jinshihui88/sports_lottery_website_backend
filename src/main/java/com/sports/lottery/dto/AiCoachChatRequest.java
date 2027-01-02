package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 复盘教练追问请求
 */
@Data
@Schema(description = "AI 复盘教练追问请求")
public class AiCoachChatRequest {

    /** 关联的复盘报告ID，为空时按区间现场构建全周期快照 */
    @Schema(description = "关联的复盘报告ID，可为空")
    private Long reviewId;

    /** 统计区间编码（reviewId 为空时生效） */
    @Schema(description = "统计区间编码：7d/30d/90d/all/custom")
    private String range;

    /** 自定义开始日期（range=custom 时必填） */
    @Schema(description = "自定义开始日期，格式 yyyy-MM-dd")
    private String startDate;

    /** 自定义结束日期（range=custom 时必填） */
    @Schema(description = "自定义结束日期，格式 yyyy-MM-dd")
    private String endDate;

    /** 用户问题 */
    @NotBlank(message = "问题不能为空")
    @Size(max = 500, message = "问题长度不能超过500字")
    @Schema(description = "用户问题")
    private String question;

    /** 历史对话消息（兼容保留字段；对话历史已改为从数据库读取） */
    @Schema(description = "历史对话消息（兼容保留字段，服务端从数据库读取历史）")
    private List<ChatTurn> history = new ArrayList<>();

    /**
     * 历史对话消息项
     */
    @Data
    @Schema(description = "历史对话消息项")
    public static class ChatTurn {

        /** 角色：user / assistant */
        @Schema(description = "角色：user / assistant")
        private String role;

        /** 消息内容 */
        @Schema(description = "消息内容")
        private String content;
    }
}
