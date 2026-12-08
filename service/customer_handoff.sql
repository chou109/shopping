-- 客服受理状态。可在已有客服消息的数据库重复执行，无需重导客服消息表。
CREATE TABLE IF NOT EXISTS `customer_handoff` (
    `session_id` varchar(64) NOT NULL,
    `request_message_id` bigint NOT NULL,
    `state` enum('pending', 'in_progress', 'resolved') NOT NULL,
    `requested_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `accepted_at` datetime DEFAULT NULL,
    `accepted_by` bigint DEFAULT NULL,
    `resolved_at` datetime DEFAULT NULL,
    `resolved_by` bigint DEFAULT NULL,
    PRIMARY KEY (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='人工客服会话的当前受理状态';
