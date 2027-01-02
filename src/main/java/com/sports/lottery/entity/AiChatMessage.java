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

import java.time.LocalDateTime;

/**
 * AI 复盘教练对话消息实体
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("ai_chat_message")
@Schema(description = "AI 复盘教练对话消息")
public class AiChatMessage {

    /** 主键ID */
    @Schema(description = "主键ID")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    @Schema(description = "用户ID")
    @TableField("user_id")
    private Long userId;

    /** 关联的复盘报告ID，为空表示未绑定报告的独立提问 */
    @Schema(description = "关联的复盘报告ID")
    @TableField("review_id")
    private Long reviewId;

    /** 角色：user / assistant */
    @Schema(description = "角色：user / assistant")
    @TableField("role")
    private String role;

    /** 消息内容 */
    @Schema(description = "消息内容")
    @TableField("content")
    private String content;

    /** 生成该回答的模型名称（仅 assistant 消息） */
    @Schema(description = "生成该回答的模型名称")
    @TableField("model")
    private String model;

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
