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
    `source` varchar(16) NOT NULL DEFAULT 'gogo',
    `resolution` varchar(500) DEFAULT NULL,
    PRIMARY KEY (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='人工客服会话的当前受理状态';

-- 旧版仅在逛逛转人工时建立受理记录，保留原来源和受理人。
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
    AND table_name = 'customer_handoff' AND column_name = 'source'),
    'SELECT 1', 'ALTER TABLE customer_handoff ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT ''gogo''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
    AND table_name = 'customer_handoff' AND column_name = 'resolution'),
    'SELECT 1', 'ALTER TABLE customer_handoff ADD COLUMN resolution VARCHAR(500) NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 将尚未回复的历史平台咨询纳入待受理队列，跳过店铺会话和已有受理记录。
INSERT INTO customer_handoff (session_id, request_message_id, state, requested_at, source)
SELECT m.session_id, m.id, 'pending', m.create_time, IF(m.order_id IS NULL, 'direct', 'order')
FROM customer_message m
JOIN (SELECT session_id, MAX(id) last_id FROM customer_message
      WHERE status = 1 AND shop_id IS NULL GROUP BY session_id) latest ON latest.last_id = m.id
LEFT JOIN customer_handoff h ON h.session_id = m.session_id
WHERE m.sender_type = 1 AND m.receiver_id = 1 AND m.session_id = CONCAT('CS_', m.sender_id, '_TO_1')
  AND h.session_id IS NULL;
