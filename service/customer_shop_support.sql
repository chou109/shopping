-- Select the existing shopping database first. A NULL shop_id preserves legacy and platform conversations.
SET @schema_name = DATABASE();

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = @schema_name AND table_name = 'customer_message' AND column_name = 'shop_id') = 0,
  'ALTER TABLE customer_message ADD COLUMN shop_id BIGINT NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = @schema_name AND table_name = 'customer_message' AND index_name = 'idx_support_shop_session') = 0,
  'ALTER TABLE customer_message ADD INDEX idx_support_shop_session (shop_id, session_id, status)', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;
