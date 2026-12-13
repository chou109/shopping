-- 在 customer_shop_support.sql 后运行。历史会话由最后一条消息区分待回复与已回复。
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
    AND table_name = 'customer_message' AND column_name = 'shop_resolved_at'),
    'SELECT 1', 'ALTER TABLE customer_message ADD COLUMN shop_resolved_at DATETIME NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
