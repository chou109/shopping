-- Select the existing local shopping database first. This migration preserves existing records.
SET @schema_name = DATABASE();

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'order_info' AND column_name = 'shipping_company') = 0,
  'ALTER TABLE order_info ADD COLUMN shipping_company VARCHAR(60) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'order_info' AND column_name = 'tracking_no') = 0,
  'ALTER TABLE order_info ADD COLUMN tracking_no VARCHAR(80) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'order_info' AND column_name = 'buyer_hidden') = 0,
  'ALTER TABLE order_info ADD COLUMN buyer_hidden TINYINT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'refund_record' AND column_name = 'platform_requested_at') = 0,
  'ALTER TABLE refund_record ADD COLUMN platform_requested_at DATETIME NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'refund_record' AND column_name = 'return_instructions') = 0,
  'ALTER TABLE refund_record ADD COLUMN return_instructions VARCHAR(500) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'refund_record' AND column_name = 'return_carrier') = 0,
  'ALTER TABLE refund_record ADD COLUMN return_carrier VARCHAR(60) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'refund_record' AND column_name = 'return_tracking_no') = 0,
  'ALTER TABLE refund_record ADD COLUMN return_tracking_no VARCHAR(80) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'product' AND column_name = 'recommendation_rank') = 0,
  'ALTER TABLE product ADD COLUMN recommendation_rank INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'shop' AND column_name = 'recommendation_rank') = 0,
  'ALTER TABLE shop ADD COLUMN recommendation_rank INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'product' AND column_name = 'description_text') = 0,
  'ALTER TABLE product ADD COLUMN description_text TEXT NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'product' AND column_name = 'specifications_text') = 0,
  'ALTER TABLE product ADD COLUMN specifications_text TEXT NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @statement = IF((SELECT numeric_precision FROM information_schema.columns WHERE table_schema = @schema_name AND table_name = 'order_info' AND column_name = 'refund_amount') < 20,
  'ALTER TABLE order_info MODIFY COLUMN refund_amount DECIMAL(20,2) NULL', 'SELECT 1');
PREPARE migration FROM @statement;
EXECUTE migration;
DEALLOCATE PREPARE migration;
