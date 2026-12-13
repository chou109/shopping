-- 在 merchant_workspaces.sql 后执行。平台裁定不覆盖商家的原处理意见。
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
    AND table_name = 'refund_record' AND column_name = 'merchant_opinion'),
    'SELECT 1', 'ALTER TABLE refund_record ADD COLUMN merchant_opinion VARCHAR(500) NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
    AND table_name = 'refund_record' AND column_name = 'merchant_reviewer_id'),
    'SELECT 1', 'ALTER TABLE refund_record ADD COLUMN merchant_reviewer_id BIGINT NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
