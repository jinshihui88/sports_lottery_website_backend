-- AI 复盘报告表
CREATE TABLE IF NOT EXISTS `ai_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `range_code` varchar(20) NOT NULL COMMENT '统计区间编码：7d/30d/90d/all/custom',
  `period_start` date DEFAULT NULL COMMENT '统计开始日期',
  `period_end` date DEFAULT NULL COMMENT '统计结束日期',
  `headline` varchar(200) DEFAULT NULL COMMENT '一句话结论',
  `snapshot_json` longtext COMMENT '生成时使用的数据快照 JSON',
  `content_json` longtext COMMENT '结构化复盘内容 JSON',
  `raw_content` longtext COMMENT '模型原始输出',
  `structured` tinyint DEFAULT 1 COMMENT '是否解析为结构化内容：1-是，0-否',
  `model` varchar(64) DEFAULT NULL COMMENT '使用的模型',
  `prompt_tokens` int DEFAULT NULL COMMENT '输入 token 数',
  `completion_tokens` int DEFAULT NULL COMMENT '输出 token 数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`),
  KEY `idx_ai_review_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 复盘报告表';
