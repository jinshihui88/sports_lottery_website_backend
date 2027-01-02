package com.sports.lottery.controller;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.sports.lottery.common.AiServiceException;
import com.sports.lottery.common.Result;
import com.sports.lottery.dto.AiChatMessageVO;
import com.sports.lottery.dto.AiChatResponse;
import com.sports.lottery.dto.AiCoachChatRequest;
import com.sports.lottery.dto.AiReviewDetailResponse;
import com.sports.lottery.dto.AiReviewGenerateRequest;
import com.sports.lottery.dto.AiReviewPageItem;
import com.sports.lottery.service.AiReviewService;
import com.sports.lottery.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * AI 复盘教练控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AiCoachController {

    private final AiReviewService aiReviewService;
    private final JwtUtil jwtUtil;

    /**
     * 生成 AI 复盘报告（同步返回）
     *
     * @param request 复盘生成请求（统计区间等）
     * @param httpRequest HTTP请求对象
     * @return Result<AiReviewDetailResponse> 生成的复盘报告详情
     */
    @PostMapping("/reviews")
    public Result<AiReviewDetailResponse> generateReview(
            @RequestBody(required = false) AiReviewGenerateRequest request,
            HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return Result.success(aiReviewService.generateReview(userId, request));
        } catch (AiServiceException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("生成 AI 复盘报告失败, userId={}", userId, e);
            return Result.error("生成 AI 复盘报告失败，请稍后重试");
        }
    }

    /**
     * 流式生成 AI 复盘报告（SSE）
     *
     * @param request 复盘生成请求（统计区间等）
     * @param httpRequest HTTP请求对象
     * @return SseEmitter 事件类型：stage-阶段提示、delta-模型增量文本、done-复盘报告详情、error-错误信息
     */
    @PostMapping(value = "/reviews/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamReview(@RequestBody(required = false) AiReviewGenerateRequest request,
                                   HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return errorEmitter("未登录");
        }
        return aiReviewService.streamReview(userId, request);
    }

    /**
     * 分页查询 AI 复盘历史
     *
     * @param current 当前页码
     * @param size 每页条数
     * @param httpRequest HTTP请求对象
     * @return Result<IPage<AiReviewPageItem>> 复盘历史分页结果
     */
    @GetMapping("/reviews")
    public Result<IPage<AiReviewPageItem>> getReviewPage(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return Result.success(aiReviewService.getReviewPage(userId, current, size));
        } catch (Exception e) {
            log.error("查询 AI 复盘历史失败, userId={}", userId, e);
            return Result.error("查询复盘历史失败，请稍后重试");
        }
    }

    /**
     * 查询 AI 复盘报告详情
     *
     * @param id 复盘报告ID
     * @param httpRequest HTTP请求对象
     * @return Result<AiReviewDetailResponse> 复盘报告详情
     */
    @GetMapping("/reviews/{id}")
    public Result<AiReviewDetailResponse> getReviewDetail(@PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return Result.success(aiReviewService.getReviewDetail(userId, id));
        } catch (AiServiceException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("查询 AI 复盘报告失败, userId={}, id={}", userId, id, e);
            return Result.error("查询复盘报告失败，请稍后重试");
        }
    }

    /**
     * 删除 AI 复盘报告
     *
     * @param id 复盘报告ID
     * @param httpRequest HTTP请求对象
     * @return Result<String> 删除结果
     */
    @DeleteMapping("/reviews/{id}")
    public Result<String> deleteReview(@PathVariable Long id, HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return aiReviewService.deleteReview(userId, id) ? Result.success("删除成功") : Result.error("删除失败");
        } catch (AiServiceException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("删除 AI 复盘报告失败, userId={}, id={}", userId, id, e);
            return Result.error("删除复盘报告失败，请稍后重试");
        }
    }

    /**
     * 向 AI 复盘教练追问（同步返回，服务端自动保存对话历史）
     *
     * @param request 追问请求（关联报告ID、问题等）
     * @param httpRequest HTTP请求对象
     * @return Result<AiChatResponse> 教练回答
     */
    @PostMapping("/chat")
    public Result<AiChatResponse> chat(@RequestBody(required = false) AiCoachChatRequest request,
                                       HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return Result.success(aiReviewService.chat(userId, request));
        } catch (AiServiceException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("AI 复盘教练追问失败, userId={}", userId, e);
            return Result.error("AI 回答失败，请稍后重试");
        }
    }

    /**
     * 流式向 AI 复盘教练追问（SSE，服务端自动保存对话历史）
     *
     * @param request 追问请求（关联报告ID、问题等）
     * @param httpRequest HTTP请求对象
     * @return SseEmitter 事件类型：stage-阶段提示、delta-回答增量文本、done-完整回答、error-错误信息
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@RequestBody(required = false) AiCoachChatRequest request,
                                 HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return errorEmitter("未登录");
        }
        return aiReviewService.streamChat(userId, request);
    }

    /**
     * 查询指定复盘报告（或未绑定报告）的对话历史
     *
     * @param reviewId 复盘报告ID，为空时查询未绑定报告的对话
     * @param limit 最多返回的消息条数，默认 50
     * @param httpRequest HTTP请求对象
     * @return Result<List<AiChatMessageVO>> 按时间正序排列的历史消息
     */
    @GetMapping("/chat/history")
    public Result<List<AiChatMessageVO>> getChatHistory(
            @RequestParam(required = false) Long reviewId,
            @RequestParam(defaultValue = "50") Integer limit,
            HttpServletRequest httpRequest) {
        Long userId = getUserIdFromRequest(httpRequest);
        if (userId == null) {
            return Result.error("未登录");
        }
        try {
            return Result.success(aiReviewService.getChatHistory(userId, reviewId, limit));
        } catch (AiServiceException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            log.error("查询 AI 对话历史失败, userId={}, reviewId={}", userId, reviewId, e);
            return Result.error("查询对话历史失败，请稍后重试");
        }
    }

    private SseEmitter errorEmitter(String message) {
        SseEmitter emitter = new SseEmitter(5000L);
        try {
            emitter.send(SseEmitter.event().name("error").data(JSON.toJSONString(Map.of("message", message))));
            emitter.complete();
        } catch (Exception ignored) {
            // 忽略发送失败
        }
        return emitter;
    }

    private Long getUserIdFromRequest(HttpServletRequest request) {
        try {
            String bearerToken = request.getHeader("Authorization");
            if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
                return jwtUtil.getUserIdFromToken(bearerToken.substring(7));
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
