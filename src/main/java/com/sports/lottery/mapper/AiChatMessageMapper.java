package com.sports.lottery.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sports.lottery.entity.AiChatMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 复盘教练对话消息 Mapper
 */
@Mapper
public interface AiChatMessageMapper extends BaseMapper<AiChatMessage> {
}
