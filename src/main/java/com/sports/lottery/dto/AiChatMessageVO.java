package com.sports.lottery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 复盘教练对话消息响应项
 */
@Data
@Schema(description = "AI 复盘教练对话消息")
public class AiChatMessageVO {

    /** 消息ID */
    @Schema(description = "消息ID")
    private Long id;

    /** 角色：user / assistant */
    @Schema(description = "角色：user / assistant")
    private String role;

    /** 消息内容 */
    @Schema(description = "消息内容")
    private String content;

    /** 生成该回答的模型名称（仅 assistant 消息） */
    @Schema(description = "生成该回答的模型名称")
    private String model;

    /** 创建时间 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
