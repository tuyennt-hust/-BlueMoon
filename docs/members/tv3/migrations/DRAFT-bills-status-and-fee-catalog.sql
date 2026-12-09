-- ============================================================================
-- DRAFT MIGRATION — CHỜ TV5 REVIEW VÀ DUYỆT TRƯỚC KHI THỰC THI
-- Phạm vi: TV3 (feature/tv3-billing)
--   1. P0 R10: Chuyển bills.status sang VARCHAR(20) NOT NULL kết hợp CHECK
--      constraint ('UNPAID', 'PAID', 'CANCELLED') theo quyết định TV5 chốt.
--   2. R04 Tương thích schema cũ: Chuyển pending_initial_fee_requests.status
--      sang VARCHAR(32) NOT NULL + CHECK ('WAITING_FOR_PERIOD', 'COMPLETED',
--      'NEEDS_REVIEW', 'SKIPPED').
--   3. R05–R06: Đồng bộ fee_campaigns.status sang VARCHAR(20) NOT NULL + CHECK
--      ('OPEN', 'CLOSED'); tự kiểm tra metadata để lần lượt thêm cột thiếu
--      (fee_type_id, open_mandatory_key), backfill dữ liệu, kiểm tra orphan
--      trước khi tạo FK fk_fee_campaign_fee_type (ON DELETE RESTRICT, tuyệt đối
--      không dùng ON DELETE CASCADE), và tạo unique constraint
--      uq_fee_campaign_open_mandatory nếu thiếu.
--   4. Index: Gỡ index đơn idx_bill_household_id nếu trùng prefix cột đầu với
--      uq_bill_household_campaign (household_id, campaign_id), và chỉ tạo các
--      index truy vấn chưa tồn tại.
--
-- Điều kiện vận hành bắt buộc (TV5 chốt):
--   - Chỉ dùng mysql batch không có --force; dừng ngay tại lỗi đầu tiên.
--     Không dùng trình chạy SQL tiếp tục thực thi sau lỗi.
--   - Thực hiện BACKUP bluemoon_test ở [BƯỚC 0] trước khi chạy script này.
--   - Bảo toàn 100% dữ liệu hiện có; không xóa/reset bảng hay bản ghi.
-- ============================================================================

-- ============================================================================
-- [BƯỚC 0 — BACKUP BẮT BUỘC TRƯỚC KHI CHẠY TRÊN SHELL]
-- Chạy lệnh mysqldump ngoài terminal trước khi thực thi file SQL này:
--   mysqldump -h 127.0.0.1 -P 3306 -u <user> -p --single-transaction --routines --triggers bluemoon_test > backup_bluemoon_test_pre_tv3.sql
-- ============================================================================

-- [BƯỚC 1 — GUARD MÔI TRƯỜNG & KIỂM TRA DỮ LIỆU TRƯỚC MIGRATION]
SELECT DATABASE() AS target_schema;

-- Chỉ cho chạy trên đúng schema đã backup
SET @sql = IF(DATABASE() IS NULL OR BINARY DATABASE() <> BINARY 'bluemoon_test',
    'SELECT `ABORT_EXPECTED_BLUEMOON_TEST` FROM dual',
    'SELECT ''GUARD_OK: target schema allowed'' AS env_check');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Thống kê hiện trạng bills.status trước migration và dừng nếu có giá trị lạ ngoài ('UNPAID','PAID','CANCELLED')
SHOW COLUMNS FROM bills LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM bills GROUP BY status;

SET @invalid_bill_status = (
    SELECT COUNT(*) FROM bills
    WHERE status IS NULL OR BINARY status NOT IN ('UNPAID', 'PAID', 'CANCELLED')
);
SET @sql = IF(@invalid_bill_status > 0,
    'SELECT `ABORT_UNEXPECTED_BILLS_STATUS_VALUE_FOUND` FROM dual',
    'SELECT ''PRECHECK_OK: bills.status values valid'' AS bills_status_check');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Đảm bảo 3 bảng danh mục phí tồn tại nếu chạy trên schema cũ chưa qua Hibernate ddl-auto=update
CREATE TABLE IF NOT EXISTS fee_types (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fee_code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    unit VARCHAR(40) NOT NULL,
    default_amount BIGINT NULL,
    mandatory BIT(1) NOT NULL,
    active BIT(1) NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_fee_type_code UNIQUE (fee_code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS fee_campaigns (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campaign_code VARCHAR(64) NOT NULL,
    name VARCHAR(160) NOT NULL,
    fee_type_id BIGINT NULL,
    fee_code VARCHAR(32) NOT NULL,
    billing_period VARCHAR(7) NOT NULL,
    due_date DATE NOT NULL,
    default_amount BIGINT NULL,
    mandatory BIT(1) NOT NULL,
    status VARCHAR(20) NOT NULL,
    open_mandatory_key VARCHAR(48) NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_fee_campaign_code UNIQUE (campaign_code),
    CONSTRAINT uq_fee_campaign_open_mandatory UNIQUE (open_mandatory_key),
    CONSTRAINT fk_fee_campaign_fee_type FOREIGN KEY (fee_type_id)
        REFERENCES fee_types (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_fee_campaigns_status CHECK (BINARY status IN ('OPEN', 'CLOSED')),
    INDEX idx_fee_campaign_period_code_status (billing_period, fee_code, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS pending_initial_fee_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    household_id BIGINT NOT NULL,
    effective_from DATE NOT NULL,
    billing_period VARCHAR(7) NOT NULL,
    fee_code VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    bill_id BIGINT NULL,
    reason VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_pending_initial_fee_household_period_code
        UNIQUE (household_id, billing_period, fee_code),
    CONSTRAINT chk_pending_initial_fee_status
        CHECK (BINARY status IN ('WAITING_FOR_PERIOD', 'COMPLETED', 'NEEDS_REVIEW', 'SKIPPED')),
    INDEX idx_pending_fee_period_code_status (billing_period, fee_code, status),
    INDEX idx_pending_fee_status (status)
) ENGINE=InnoDB;

-- Thống kê hiện trạng pending_initial_fee_requests và fee_campaigns trước khi nâng cấp
SHOW COLUMNS FROM pending_initial_fee_requests LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM pending_initial_fee_requests GROUP BY status;

SHOW COLUMNS FROM fee_campaigns LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM fee_campaigns GROUP BY status;

SET @invalid_pending_status = (
    SELECT COUNT(*) FROM pending_initial_fee_requests
    WHERE status IS NULL OR BINARY status NOT IN ('WAITING_FOR_PERIOD', 'COMPLETED', 'NEEDS_REVIEW', 'SKIPPED')
);
SET @sql = IF(@invalid_pending_status > 0,
    'SELECT `ABORT_UNEXPECTED_PENDING_INITIAL_FEE_STATUS_FOUND` FROM dual',
    'SELECT ''PRECHECK_OK: pending_initial_fee_requests.status values valid'' AS pending_status_check');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @invalid_campaign_status = (
    SELECT COUNT(*) FROM fee_campaigns
    WHERE status IS NULL OR BINARY status NOT IN ('OPEN', 'CLOSED')
);
SET @sql = IF(@invalid_campaign_status > 0,
    'SELECT `ABORT_UNEXPECTED_FEE_CAMPAIGNS_STATUS_FOUND` FROM dual',
    'SELECT ''PRECHECK_OK: fee_campaigns.status values valid'' AS campaign_status_check');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Dừng nếu có hơn 1 đợt bắt buộc đang OPEN cho cùng (billing_period, fee_code)
SET @dup_open_mandatory = (
    SELECT COUNT(*) FROM (
        SELECT billing_period, fee_code
        FROM fee_campaigns
        WHERE mandatory <> 0 AND status = 'OPEN'
        GROUP BY billing_period, fee_code
        HAVING COUNT(*) > 1
    ) dup_rows
);
SET @sql = IF(@dup_open_mandatory > 0,
    'SELECT `ABORT_DUPLICATE_OPEN_MANDATORY_CAMPAIGNS_FOUND` FROM dual',
    'SELECT ''PRECHECK_OK: no duplicate OPEN mandatory campaigns'' AS campaign_dup_check');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- [BƯỚC 2 — P0 R10: BILLS.STATUS VARCHAR(20) NOT NULL + CHECK CONSTRAINT + INDEX KHÔNG TRÙNG]
-- Bổ sung các cột nullable trên bills nếu nâng cấp từ schema rất cũ
SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'issue_apartment_id') = 0,
    'ALTER TABLE bills ADD COLUMN issue_apartment_id BIGINT NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'billing_period') = 0,
    'ALTER TABLE bills ADD COLUMN billing_period VARCHAR(7) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'fee_code') = 0,
    'ALTER TABLE bills ADD COLUMN fee_code VARCHAR(32) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'campaign_id') = 0,
    'ALTER TABLE bills ADD COLUMN campaign_id VARCHAR(64) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'household_id') = 0,
    'ALTER TABLE bills ADD COLUMN household_id BIGINT NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'representative_resident_id_at_issue') = 0,
    'ALTER TABLE bills ADD COLUMN representative_resident_id_at_issue BIGINT NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'bills' AND column_name = 'payment_method') = 0,
    'ALTER TABLE bills ADD COLUMN payment_method VARCHAR(20) NULL',
    'ALTER TABLE bills MODIFY COLUMN payment_method VARCHAR(20) NULL');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Chuyển bills.status sang VARCHAR(20) NOT NULL bảo toàn toàn bộ bản ghi UNPAID / PAID
-- Replace a previous case-insensitive named CHECK atomically with the type change.
SET @drop_check = IF(EXISTS(SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'bills'
      AND constraint_type = 'CHECK' AND constraint_name = 'chk_bills_status'),
    'DROP CHECK chk_bills_status, ', '');
SET @sql = CONCAT('ALTER TABLE bills ', @drop_check,
    'MODIFY COLUMN status VARCHAR(20) NOT NULL, ADD CONSTRAINT chk_bills_status CHECK (BINARY status IN (''UNPAID'', ''PAID'', ''CANCELLED''))');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Bổ sung 2 unique constraint trên bills nếu chưa có
SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'bills' AND non_unique = 0
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND GROUP_CONCAT(column_name ORDER BY seq_in_index) = 'issue_apartment_id,billing_period,fee_code'),
    'ALTER TABLE bills ADD CONSTRAINT uq_bill_apartment_period_fee UNIQUE (issue_apartment_id, billing_period, fee_code)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'bills' AND non_unique = 0
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND GROUP_CONCAT(column_name ORDER BY seq_in_index) = 'household_id,campaign_id'),
    'ALTER TABLE bills ADD CONSTRAINT uq_bill_household_campaign UNIQUE (household_id, campaign_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Gỡ index đơn idx_bill_household_id nếu đã tạo trước đó vì trùng prefix cột đầu với uq_bill_household_campaign (household_id, campaign_id)
SET @sql = IF((SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'bills'
                 AND index_name = 'idx_bill_household_id') = 1
    AND EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
        AND table_name = 'bills' AND index_name = 'idx_bill_household_id'
        AND column_name = 'household_id' AND non_unique = 1),
    'DROP INDEX idx_bill_household_id ON bills',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Tạo idx_bill_rep_status nếu chưa có index nào bắt đầu bằng representative_resident_id_at_issue
SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'bills'
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND SUBSTRING_INDEX(GROUP_CONCAT(column_name ORDER BY seq_in_index), ',', 2) = 'representative_resident_id_at_issue,status'),
    'CREATE INDEX idx_bill_rep_status ON bills (representative_resident_id_at_issue, status)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Tạo idx_bill_status_due_date phục vụ truy vấn nhắc hạn nếu chưa có
SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'bills'
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND SUBSTRING_INDEX(GROUP_CONCAT(column_name ORDER BY seq_in_index), ',', 2) = 'status,due_date'),
    'CREATE INDEX idx_bill_status_due_date ON bills (status, due_date)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [BƯỚC 3 — R04: PENDING_INITIAL_FEE_REQUESTS.STATUS VARCHAR(32) NOT NULL + CHECK + INDEX]
-- Replace a previous case-insensitive named CHECK atomically with the type change.
SET @drop_check = IF(EXISTS(SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'pending_initial_fee_requests'
      AND constraint_type = 'CHECK' AND constraint_name = 'chk_pending_initial_fee_status'),
    'DROP CHECK chk_pending_initial_fee_status, ', '');
SET @sql = CONCAT('ALTER TABLE pending_initial_fee_requests ', @drop_check,
    'MODIFY COLUMN status VARCHAR(32) NOT NULL, ADD CONSTRAINT chk_pending_initial_fee_status CHECK (BINARY status IN (''WAITING_FOR_PERIOD'', ''COMPLETED'', ''NEEDS_REVIEW'', ''SKIPPED''))');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'pending_initial_fee_requests'
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND SUBSTRING_INDEX(GROUP_CONCAT(column_name ORDER BY seq_in_index), ',', 3) = 'billing_period,fee_code,status'),
    'CREATE INDEX idx_pending_fee_period_code_status ON pending_initial_fee_requests (billing_period, fee_code, status)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'pending_initial_fee_requests'
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND SUBSTRING_INDEX(GROUP_CONCAT(column_name ORDER BY seq_in_index), ',', 1) = 'status'),
    'CREATE INDEX idx_pending_fee_status ON pending_initial_fee_requests (status)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [BƯỚC 4 — R05/R06: FEE_CAMPAIGNS VARCHAR + CHECK, THÊM CỘT NẾU THIẾU, BACKFILL, ORPHAN CHECK, FK RESTRICT & UNIQUE]
-- Replace a previous case-insensitive named CHECK atomically with the type change.
SET @drop_check = IF(EXISTS(SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = DATABASE() AND table_name = 'fee_campaigns'
      AND constraint_type = 'CHECK' AND constraint_name = 'chk_fee_campaigns_status'),
    'DROP CHECK chk_fee_campaigns_status, ', '');
SET @sql = CONCAT('ALTER TABLE fee_campaigns ', @drop_check,
    'MODIFY COLUMN status VARCHAR(20) NOT NULL, ADD CONSTRAINT chk_fee_campaigns_status CHECK (BINARY status IN (''OPEN'', ''CLOSED''))');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4a) Thêm cột fee_type_id nếu bảng fee_campaigns cũ chưa có cột này
SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'fee_campaigns'
                 AND column_name = 'fee_type_id') = 0,
    'ALTER TABLE fee_campaigns ADD COLUMN fee_type_id BIGINT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4b) Đồng bộ fee_type_id từ fee_types theo fee_code cho các bản ghi cũ đang NULL
UPDATE fee_campaigns fc
JOIN fee_types ft ON UPPER(ft.fee_code) = UPPER(fc.fee_code)
SET fc.fee_type_id = ft.id
WHERE fc.fee_type_id IS NULL;

-- 4c) Kiểm tra dữ liệu orphan trên fee_campaigns trước khi tạo FK:
--     - fee_type_id khác NULL nhưng không tồn tại trong fee_types, hoặc
--     - fee_type_id vẫn NULL (tức fee_code không khớp bất kỳ dòng nào trong fee_types)
SELECT fc.id, fc.fee_code, fc.fee_type_id, ft.fee_code AS linked_fee_code
FROM fee_campaigns fc LEFT JOIN fee_types ft ON ft.id = fc.fee_type_id
WHERE ft.id IS NULL OR UPPER(ft.fee_code) <> UPPER(fc.fee_code);

SET @orphan_campaigns = (
    SELECT COUNT(*)
    FROM fee_campaigns fc
    LEFT JOIN fee_types ft ON fc.fee_type_id = ft.id
    WHERE ft.id IS NULL OR UPPER(ft.fee_code) <> UPPER(fc.fee_code)
);
SET @sql = IF(@orphan_campaigns > 0,
    'SELECT `ABORT_ORPHAN_FEE_CAMPAIGN_WITHOUT_MATCHING_FEE_TYPE` FROM dual',
    'SELECT ''PRECHECK_OK: zero orphan fee_campaigns rows'' AS orphan_check');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Replace only foreign keys on fee_type_id. Do not remove unrelated relationships.
SELECT GROUP_CONCAT(IF(is_valid, NULL,
           CONCAT('DROP FOREIGN KEY `', REPLACE(constraint_name, '`', '``'), '`'))
           ORDER BY constraint_name SEPARATOR ', '),
       COALESCE(MAX(is_valid), 0)
INTO @bad_fks, @valid_fk
FROM (
    SELECT k.constraint_name,
           COUNT(*) = 1 AND MAX(k.referenced_table_schema = DATABASE()
               AND k.referenced_table_name = 'fee_types' AND k.referenced_column_name = 'id'
               AND r.delete_rule IN ('RESTRICT', 'NO ACTION')
               AND r.update_rule IN ('RESTRICT', 'NO ACTION')) AS is_valid
    FROM information_schema.key_column_usage k
    JOIN information_schema.referential_constraints r
      USING (constraint_schema, constraint_name, table_name)
    WHERE k.table_schema = DATABASE() AND k.table_name = 'fee_campaigns'
    GROUP BY k.constraint_name
    HAVING SUM(k.column_name = 'fee_type_id') > 0
) AS target_fks;
SET @fk_changes = CONCAT_WS(', ', @bad_fks, IF(@valid_fk, NULL,
    'ADD CONSTRAINT fk_fee_campaign_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id) ON DELETE RESTRICT ON UPDATE RESTRICT'));
SET @sql = IF(@fk_changes = '', 'SELECT 1', CONCAT('ALTER TABLE fee_campaigns ', @fk_changes));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4e) Thêm cột open_mandatory_key nếu chưa tồn tại (chạy tuần tự trước bước backfill)
SET @sql = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'fee_campaigns'
                 AND column_name = 'open_mandatory_key') = 0,
    'ALTER TABLE fee_campaigns ADD COLUMN open_mandatory_key VARCHAR(48) NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4f) Backfill open_mandatory_key cho toàn bộ bản ghi hiện có (NULL cho đợt tự nguyện hoặc CLOSED)
UPDATE fee_campaigns
SET open_mandatory_key = CASE
    WHEN mandatory <> 0 AND status = 'OPEN' THEN CONCAT(billing_period, ':', fee_code)
    ELSE NULL
END;

-- 4g) Tạo unique constraint uq_fee_campaign_open_mandatory nếu chưa tồn tại
SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'fee_campaigns' AND non_unique = 0
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND GROUP_CONCAT(column_name ORDER BY seq_in_index) = 'open_mandatory_key'),
    'ALTER TABLE fee_campaigns ADD CONSTRAINT uq_fee_campaign_open_mandatory UNIQUE (open_mandatory_key)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4h) Tạo index truy vấn idx_fee_campaign_period_code_status nếu chưa tồn tại
SET @sql = IF(NOT EXISTS(SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'fee_campaigns'
    GROUP BY index_name HAVING COUNT(sub_part) = 0 AND SUBSTRING_INDEX(GROUP_CONCAT(column_name ORDER BY seq_in_index), ',', 3) = 'billing_period,fee_code,status'),
    'CREATE INDEX idx_fee_campaign_period_code_status ON fee_campaigns (billing_period, fee_code, status)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [BƯỚC 5 — ĐỐI SOÁT SAU MIGRATION: KIỂU CỘT, DỮ LIỆU, CHECK, FK & INDEX]
SHOW COLUMNS FROM bills LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM bills GROUP BY status;

SHOW COLUMNS FROM pending_initial_fee_requests LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM pending_initial_fee_requests GROUP BY status;

SHOW COLUMNS FROM fee_campaigns LIKE 'status';
SELECT status, COUNT(*) AS row_count FROM fee_campaigns GROUP BY status;

-- Xác minh các CHECK constraint đã có hiệu lực
SELECT tc.table_name, tc.constraint_name, cc.check_clause
FROM information_schema.table_constraints tc
JOIN information_schema.check_constraints cc
  ON tc.constraint_schema = cc.constraint_schema
 AND tc.constraint_name = cc.constraint_name
WHERE tc.table_schema = DATABASE()
  AND tc.table_name IN ('bills', 'fee_campaigns', 'pending_initial_fee_requests')
ORDER BY tc.table_name, tc.constraint_name;

-- Xác minh FK và quy tắc ON DELETE (phải là RESTRICT / NO ACTION, không có CASCADE)
SELECT kcu.table_name, kcu.constraint_name, kcu.column_name,
       kcu.referenced_table_name, kcu.referenced_column_name,
       rc.update_rule, rc.delete_rule
FROM information_schema.key_column_usage kcu
JOIN information_schema.referential_constraints rc
  ON kcu.constraint_schema = rc.constraint_schema
 AND kcu.constraint_name = rc.constraint_name
WHERE kcu.table_schema = DATABASE()
  AND kcu.table_name IN ('bills', 'fee_campaigns', 'pending_initial_fee_requests')
ORDER BY kcu.table_name, kcu.constraint_name;

-- Xác minh danh sách unique constraint và index (không còn idx_bill_household_id dư thừa)
SELECT table_name, index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_in_index
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND table_name IN ('bills', 'fee_types', 'fee_campaigns', 'pending_initial_fee_requests')
GROUP BY table_name, index_name, non_unique
ORDER BY table_name, non_unique, index_name;

-- ============================================================================
-- [BƯỚC 6 — PHƯƠNG ÁN ROLLBACK AN TOÀN (CHỈ CHẠY KHI CẦN HOÀN NGUYÊN TRÊN BLUEMOON_TEST)]
-- Ưu tiên 1: Khôi phục từ bản backup mysqldump đã tạo tại [BƯỚC 0]:
--   mysql -h 127.0.0.1 -P 3306 -u <user> -p bluemoon_test < backup_bluemoon_test_pre_tv3.sql
--
-- Ưu tiên 2 (Rollback DDL thủ công khi chưa phát sinh bản ghi CANCELLED / SKIPPED):
--   -- Kiểm tra bắt buộc trước khi hạ kiểu về ENUM cũ (phải trả về 0 cả hai câu):
--   SELECT COUNT(*) AS cancelled_bills FROM bills WHERE status = 'CANCELLED';
--   SELECT COUNT(*) AS skipped_pending FROM pending_initial_fee_requests WHERE status = 'SKIPPED';
--
--   -- Chỉ khi cả 2 kết quả trên đều bằng 0 mới được chạy các lệnh hoàn nguyên dưới đây:
--   ALTER TABLE fee_campaigns DROP INDEX uq_fee_campaign_open_mandatory;
--   ALTER TABLE fee_campaigns DROP COLUMN open_mandatory_key;
--   ALTER TABLE fee_campaigns DROP FOREIGN KEY fk_fee_campaign_fee_type;
--   ALTER TABLE fee_campaigns DROP CHECK chk_fee_campaigns_status;
--   ALTER TABLE pending_initial_fee_requests DROP CHECK chk_pending_initial_fee_status;
--   ALTER TABLE pending_initial_fee_requests
--       MODIFY COLUMN status ENUM('WAITING_FOR_PERIOD', 'COMPLETED', 'NEEDS_REVIEW') NOT NULL;
--   ALTER TABLE bills DROP CHECK chk_bills_status;
--   ALTER TABLE bills DROP INDEX idx_bill_status_due_date;
--   ALTER TABLE bills
--       MODIFY COLUMN status ENUM('PAID', 'UNPAID') NOT NULL;
-- ============================================================================
