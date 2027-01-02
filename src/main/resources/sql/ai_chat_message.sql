-- AI 复盘教练对话消息表
CREATE TABLE IF NOT EXISTS `ai_chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `review_id` bigint DEFAULT NULL COMMENT '关联的复盘报告ID，为空表示未绑定报告',
  `role` varchar(16) NOT NULL COMMENT '角色：user / assistant',
  `content` longtext NOT NULL COMMENT '消息内容',
  `model` varchar(64) DEFAULT NULL COMMENT '生成该回答的模型（仅 assistant）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_user_review` (`user_id`, `review_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 复盘教练对话消息表';
