package com.sports.lottery.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.sports.lottery.dto.AiChatMessageVO;
import com.sports.lottery.dto.AiChatResponse;
import com.sports.lottery.dto.AiCoachChatRequest;
import com.sports.lottery.dto.AiReviewDetailResponse;
import com.sports.lottery.dto.AiReviewGenerateRequest;
import com.sports.lottery.dto.AiReviewPageItem;
import com.sports.lottery.entity.AiReview;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 复盘教练服务接口
 */
public interface AiReviewService extends IService<AiReview> {

    /**
     * 生成 AI 复盘报告
     *
     * @param userId 用户ID
     * @param request 复盘生成请求
     * @return 复盘报告详情
     */
    AiReviewDetailResponse generateReview(Long userId, AiReviewGenerateRequest request);

    /**
     * 分页查询复盘历史
     *
     * @param userId 用户ID
     * @param current 当前页码
     * @param size 每页条数
     * @return 复盘历史分页结果
     */
    IPage<AiReviewPageItem> getReviewPage(Long userId, int current, int size);

    /**
     * 查询复盘报告详情
     *
     * @param userId 用户ID
     * @param id 报告ID
     * @return 复盘报告详情
     */
    AiReviewDetailResponse getReviewDetail(Long userId, Long id);

    /**
     * 删除复盘报告
     *
     * @param userId 用户ID
     * @param id 报告ID
     * @return 是否删除成功
     */
    boolean deleteReview(Long userId, Long id);

    /**
     * 基于复盘报告数据快照追问
     *
     * @param userId 用户ID
     * @param request 追问请求
     * @return 教练回答
     */
    AiChatResponse chat(Long userId, AiCoachChatRequest request);

    /**
     * 流式生成 AI 复盘报告（SSE）
     *
     * @param userId 用户ID
     * @param request 复盘生成请求
     * @return SSE 事件发射器，事件：stage / delta / done / error
     */
    SseEmitter streamReview(Long userId, AiReviewGenerateRequest request);

    /**
     * 流式发起 AI 复盘教练对话（SSE）
     *
     * @param userId 用户ID
     * @param request 追问请求
     * @return SSE 事件发射器，事件：stage / delta / done / error
     */
    SseEmitter streamChat(Long userId, AiCoachChatRequest request);

    /**
     * 查询指定复盘报告（或未绑定报告）的历史对话消息
     *
     * @param userId 用户ID
     * @param reviewId 复盘报告ID，可为空
     * @param limit 最多返回的消息条数
     * @return 按时间正序排列的历史消息
     */
    List<AiChatMessageVO> getChatHistory(Long userId, Long reviewId, Integer limit);
}
