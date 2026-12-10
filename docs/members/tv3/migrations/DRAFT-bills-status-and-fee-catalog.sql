-- DRAFT | INT-MIGRATION-02C | Chờ TV5 duyệt trước khi chạy.
-- MySQL 8.4. Chỉ chạy bằng mysql batch, một kết nối, không --force.
-- Xem DRAFT-bills-status-and-fee-catalog-runbook.md về cổng vận hành và MT01–MT18.
-- Mỗi ABORT_* bên dưới là lỗi MySQL thật tại PREPARE; không tiếp tục sau lỗi.
-- Không dùng SELECT/SHOW dữ liệu nghiệp vụ. Log chỉ chứa phase và số đếm.

-- 1. Environment guard | PRE-01, PRE-02, PRE-12.
SET @bm_db = CONVERT(DATABASE() USING utf8mb3) COLLATE utf8mb3_tolower_ci;
SET @bm_sql = IF(COALESCE((@bm_db IS NOT NULL AND BINARY @bm_db = BINARY @bm02c_approved_schema
    AND REGEXP_LIKE(@bm_db, '^bluemoon_test(_[a-z0-9_]+)?$', 'c')
    AND CHAR_LENGTH(@bm_db) <= 58
    AND BINARY @bm_db <> BINARY 'bluemoon_db'
    AND BINARY @@server_uuid = BINARY @bm02c_approved_server_uuid), 0), 'DO 0',
    'SELECT `ABORT_PRE01_TARGET` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((REGEXP_LIKE(VERSION(), '^8[.]4[.][0-9]+', 'c')
    AND LOWER(VERSION()) NOT LIKE '%mariadb%'
    AND (FIND_IN_SET('STRICT_ALL_TABLES', @@session.sql_mode) > 0
         OR FIND_IN_SET('STRICT_TRANS_TABLES', @@session.sql_mode) > 0)
    AND FIND_IN_SET('NO_BACKSLASH_ESCAPES', @@session.sql_mode) = 0
    AND @@session.autocommit = 1 AND @@session.foreign_key_checks = 1
    AND @@session.unique_checks = 1), 0), 'DO 0',
    'SELECT `ABORT_PRE02_VERSION_OR_SESSION` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm02c_writers_stopped = 1
    AND GET_LOCK(CONCAT('bm02c:', @bm_db), 0) = 1), 0), 'DO 0',
    'SELECT `ABORT_PRE12_WRITERS_OR_LOCK` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'ENVIRONMENT_OK' AS migration_phase;

-- 2. Read-only preflight. No schema objects are created in this phase.
-- PRE-03/04: table and column compatibility. Optional means known missing column,
-- not a waiver for a present incompatible definition. Other bill fields are preserved.
SET @bm_has_fee_types = EXISTS(SELECT 1 FROM information_schema.tables
    WHERE table_schema = @bm_db AND table_name = 'fee_types');
SET @bm_has_fee_campaigns = EXISTS(SELECT 1 FROM information_schema.tables
    WHERE table_schema = @bm_db AND table_name = 'fee_campaigns');
SET @bm_has_pending_initial_fee_requests = EXISTS(SELECT 1 FROM information_schema.tables
    WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests');
SET @bm_has_bills = EXISTS(SELECT 1 FROM information_schema.tables
    WHERE table_schema = @bm_db AND table_name = 'bills');
SET @bm_sql = IF(COALESCE((@bm_has_bills AND NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = @bm_db
      AND table_name IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
      AND (BINARY table_name NOT IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
           OR table_type <> 'BASE TABLE' OR COALESCE(engine, '') <> 'InnoDB'
           OR table_collation NOT LIKE 'utf8mb4%'))
    AND EXISTS (SELECT 1 FROM information_schema.schemata
                WHERE schema_name = @bm_db AND default_character_set_name = 'utf8mb4')
    AND NOT EXISTS (SELECT 1 FROM information_schema.partitions WHERE table_schema = @bm_db
      AND table_name IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
      AND partition_name IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_PRE03_ENGINE_OR_TABLE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_fields = JSON_ARRAY(
    JSON_ARRAY('fee_types', 'id', 'bigint', 0, 0),
    JSON_ARRAY('fee_types', 'fee_code', 'varchar(32)', 0, 0),
    JSON_ARRAY('fee_types', 'name', 'varchar(120)', 0, 0),
    JSON_ARRAY('fee_types', 'unit', 'varchar(40)', 0, 0),
    JSON_ARRAY('fee_types', 'default_amount', 'bigint', 1, 0),
    JSON_ARRAY('fee_types', 'mandatory', 'bit(1)', 0, 0),
    JSON_ARRAY('fee_types', 'active', 'bit(1)', 0, 0),
    JSON_ARRAY('fee_types', 'description', 'varchar(255)', 1, 0),
    JSON_ARRAY('fee_campaigns', 'id', 'bigint', 0, 0),
    JSON_ARRAY('fee_campaigns', 'campaign_code', 'varchar(64)', 0, 0),
    JSON_ARRAY('fee_campaigns', 'name', 'varchar(160)', 0, 0),
    JSON_ARRAY('fee_campaigns', 'fee_type_id', 'bigint', 1, 1),
    JSON_ARRAY('fee_campaigns', 'fee_code', 'varchar(32)', 0, 0),
    JSON_ARRAY('fee_campaigns', 'billing_period', 'varchar(7)', 0, 0),
    JSON_ARRAY('fee_campaigns', 'due_date', 'date', 0, 0),
    JSON_ARRAY('fee_campaigns', 'default_amount', 'bigint', 1, 0),
    JSON_ARRAY('fee_campaigns', 'mandatory', 'bit(1)', 0, 0),
    JSON_ARRAY('fee_campaigns', 'status', 'status', 0, 0),
    JSON_ARRAY('fee_campaigns', 'open_mandatory_key', 'varchar(48)', 1, 1),
    JSON_ARRAY('fee_campaigns', 'description', 'varchar(255)', 1, 0),
    JSON_ARRAY('fee_campaigns', 'created_at', 'datetime(6)', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'id', 'bigint', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'household_id', 'bigint', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'effective_from', 'date', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'billing_period', 'varchar(7)', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'fee_code', 'varchar(32)', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'status', 'status', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'bill_id', 'bigint', 1, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'reason', 'varchar(255)', 1, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'created_at', 'datetime(6)', 0, 0),
    JSON_ARRAY('pending_initial_fee_requests', 'updated_at', 'datetime(6)', 0, 0),
    JSON_ARRAY('bills', 'id', 'bigint', 0, 0),
    JSON_ARRAY('bills', 'amount', 'amount', 0, 0),
    JSON_ARRAY('bills', 'due_date', 'date', 1, 0),
    JSON_ARRAY('bills', 'status', 'status', 0, 0),
    JSON_ARRAY('bills', 'apartment_number', 'varchar', 0, 0),
    JSON_ARRAY('bills', 'issue_apartment_id', 'bigint', 1, 1),
    JSON_ARRAY('bills', 'billing_period', 'varchar(7)', 1, 1),
    JSON_ARRAY('bills', 'fee_code', 'varchar(32)', 1, 1),
    JSON_ARRAY('bills', 'campaign_id', 'varchar(64)', 1, 1),
    JSON_ARRAY('bills', 'household_id', 'bigint', 1, 1),
    JSON_ARRAY('bills', 'representative_resident_id_at_issue', 'bigint', 1, 1),
    JSON_ARRAY('bills', 'payment_method', 'payment', 1, 1)
);

-- This probe is executed again after DDL. At preflight it accepts safe legacy
-- ENUM/VARCHAR states; the postcheck below additionally requires exact target types.
SET @bm_columns_probe = '
    SELECT COUNT(*) INTO @bm_bad_columns
    FROM JSON_TABLE(@bm_fields, ''$[*]'' COLUMNS(
        table_id VARCHAR(64) PATH ''$[0]'', col VARCHAR(64) PATH ''$[1]'',
        kind VARCHAR(32) PATH ''$[2]'', nullable INT PATH ''$[3]'', optional_col INT PATH ''$[4]''
    )) f
    JOIN information_schema.tables t ON t.table_schema = @bm_db AND t.table_name = f.table_id
    LEFT JOIN information_schema.columns c ON c.table_schema = t.table_schema
        AND c.table_name = t.table_name AND c.column_name = f.col
    WHERE CASE WHEN c.column_name IS NULL THEN f.optional_col = 0 OR @bm_post = 1
          ELSE NOT (
            BINARY c.column_name = BINARY f.col
            AND (c.is_nullable = IF(f.nullable, ''YES'', ''NO'')
             OR (@bm_post = 0 AND f.kind = ''status'' AND c.is_nullable = ''YES''))
            AND (c.character_set_name IS NULL OR c.character_set_name = ''utf8mb4'')
            AND c.generation_expression = ''''
            AND CASE
              WHEN f.col = ''id'' THEN c.column_type = ''bigint'' AND c.extra = ''auto_increment''
              WHEN f.kind = ''status'' THEN c.data_type IN (''enum'', ''varchar'')
                   AND c.column_default IS NULL AND c.extra = ''''
              WHEN f.kind = ''payment'' THEN c.data_type IN (''enum'', ''varchar'')
                   AND c.column_default IS NULL AND c.extra = ''''
              WHEN f.kind = ''amount'' THEN c.data_type IN (''double'', ''decimal'')
              WHEN f.kind = ''varchar'' THEN c.data_type = ''varchar''
              ELSE c.column_type = f.kind
            END
          ) END';
SET @bm_post = 0;
PREPARE bm_columns_probe FROM @bm_columns_probe;
EXECUTE bm_columns_probe;
SET @bm_sql = IF(COALESCE((@bm_bad_columns = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE04_COLUMN_SHAPE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT JSON_OBJECTAGG(table_name, columns_present) INTO @bm_columns
FROM (
    SELECT table_name, JSON_OBJECTAGG(column_name, 1) AS columns_present
    FROM information_schema.columns
    WHERE table_schema = @bm_db
      AND table_name IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
    GROUP BY table_name
) AS existing_columns;

-- Scoped schema objects must be ordinary tables with a single signed ID PK.
SET @bm_indexes_probe = '
    SELECT COALESCE(JSON_ARRAYAGG(JSON_ARRAY(t, n, parts, nu, usable, has_open, has_expression)), JSON_ARRAY())
    INTO @bm_indexes
    FROM (
        SELECT table_name AS t, index_name AS n, non_unique AS nu,
          GROUP_CONCAT(COALESCE(column_name, ''?'') ORDER BY seq_in_index) AS parts,
          MIN(index_type = ''BTREE'' AND is_visible = ''YES'' AND collation = ''A''
                  AND sub_part IS NULL AND expression IS NULL AND column_name IS NOT NULL) AS usable,
          MAX(COALESCE(column_name = ''open_mandatory_key'', 0)) AS has_open,
          MAX(expression IS NOT NULL) AS has_expression
        FROM information_schema.statistics
        WHERE table_schema = @bm_db
          AND table_name IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'')
        GROUP BY table_name, index_name, non_unique
    ) AS found_indexes';
PREPARE bm_indexes_probe FROM @bm_indexes_probe;
EXECUTE bm_indexes_probe;
SET @bm_expected_keys = JSON_ARRAY(
    JSON_ARRAY('U01', 'bills', 'uq_bill_apartment_period_fee', 'issue_apartment_id,billing_period,fee_code', 0),
    JSON_ARRAY('U02', 'bills', 'uq_bill_household_campaign', 'household_id,campaign_id', 0),
    JSON_ARRAY('U03', 'fee_types', 'uq_fee_type_code', 'fee_code', 0),
    JSON_ARRAY('U04', 'fee_campaigns', 'uq_fee_campaign_code', 'campaign_code', 0),
    JSON_ARRAY('U05', 'fee_campaigns', 'uq_fee_campaign_open_mandatory', 'open_mandatory_key', 0),
    JSON_ARRAY('U06', 'pending_initial_fee_requests', 'uq_pending_initial_fee_household_period_code', 'household_id,billing_period,fee_code', 0),
    JSON_ARRAY('I01', 'bills', 'idx_bill_rep_status', 'representative_resident_id_at_issue,status', 1),
    JSON_ARRAY('I02', 'bills', 'idx_bill_status_due_date', 'status,due_date', 1),
    JSON_ARRAY('I03', 'fee_campaigns', 'idx_fee_campaign_period_code_status', 'billing_period,fee_code,status', 1),
    JSON_ARRAY('I04', 'pending_initial_fee_requests', 'idx_pending_fee_period_code_status', 'billing_period,fee_code,status', 1),
    JSON_ARRAY('I05', 'pending_initial_fee_requests', 'idx_pending_fee_status', 'status', 1)
);
SET @bm_key_probe = '
    SELECT COALESCE(JSON_OBJECTAGG(k.key_id, IF(EXISTS (
        SELECT 1 FROM JSON_TABLE(@bm_indexes, ''$[*]'' COLUMNS(
            t VARCHAR(64) PATH ''$[0]'', n VARCHAR(64) PATH ''$[1]'', parts VARCHAR(2048) PATH ''$[2]'',
            nu INT PATH ''$[3]'', usable INT PATH ''$[4]''
        )) i
        WHERE i.t = k.t AND i.parts = k.parts AND i.nu = k.nu AND i.usable = 1
    ), 1, 0)), JSON_OBJECT()) INTO @bm_keys_ready
    FROM JSON_TABLE(@bm_expected_keys, ''$[*]'' COLUMNS(
        key_id VARCHAR(4) PATH ''$[0]'', t VARCHAR(64) PATH ''$[1]'', n VARCHAR(64) PATH ''$[2]'',
        parts VARCHAR(2048) PATH ''$[3]'', nu INT PATH ''$[4]''
    )) k';
PREPARE bm_key_probe FROM @bm_key_probe;
EXECUTE bm_key_probe;
SET @bm_sql = IF(COALESCE((NOT EXISTS (
    SELECT 1 FROM information_schema.tables t
    WHERE t.table_schema = @bm_db
      AND t.table_name IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
      AND NOT EXISTS (
        SELECT 1 FROM JSON_TABLE(@bm_indexes, '$[*]' COLUMNS(
            t VARCHAR(64) PATH '$[0]', n VARCHAR(64) PATH '$[1]', parts VARCHAR(2048) PATH '$[2]',
            nu INT PATH '$[3]', usable INT PATH '$[4]'
        )) i WHERE i.t = t.table_name AND i.n = 'PRIMARY' AND i.parts = 'id' AND i.nu = 0 AND i.usable = 1
      )
) AND NOT EXISTS (
    SELECT 1 FROM JSON_TABLE(@bm_expected_keys, '$[*]' COLUMNS(
        key_id VARCHAR(4) PATH '$[0]', t VARCHAR(64) PATH '$[1]', n VARCHAR(64) PATH '$[2]',
        parts VARCHAR(2048) PATH '$[3]', nu INT PATH '$[4]'
    )) k JOIN JSON_TABLE(@bm_indexes, '$[*]' COLUMNS(
        t VARCHAR(64) PATH '$[0]', n VARCHAR(64) PATH '$[1]', parts VARCHAR(2048) PATH '$[2]',
        nu INT PATH '$[3]', usable INT PATH '$[4]'
    )) i ON i.t = k.t AND i.n = k.n
    WHERE i.parts <> k.parts OR i.nu <> k.nu OR i.usable <> 1
)), 0), 'DO 0',
    'SELECT `ABORT_PRE04_PRIMARY_OR_INDEX_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-05/06: validate exact status bytes before any narrowing or enum conversion.
-- Normalize MySQL's CHECK rendering outside string literals only; keep literal bytes.
-- MySQL 8.4 metadata can escape each quote as backslash + quote (D-R08).
SET @bm_check_normalizer = CONCAT(
    '(?:_utf8mb4|_utf8mb3|_latin1|_binary|[[:space:]`()])+(?=[^', CHAR(39),
    ']*(?:', CHAR(39), '[^', CHAR(39), ']*', CHAR(39), '[^', CHAR(39), ']*)*$)');
-- Unknown checks on rewritten status/derived columns are a blocker, never dropped.
SET @bm_invalid = 0;
SET @bm_sql = IF(@bm_has_bills, 'SELECT COUNT(*) INTO @bm_invalid FROM bills
    WHERE status IS NULL OR CAST(status AS BINARY) NOT IN (''UNPAID'', ''PAID'', ''CANCELLED'')
       OR CHAR_LENGTH(status) > 20', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE05_BILLS_STATUS` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_bad_checks
FROM (
    SELECT tc.constraint_name AS n, tc.enforced AS enforced, c.check_clause,
           REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) AS signature
    FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = 'bills' AND tc.constraint_type = 'CHECK'
) AS checks_found
WHERE (n = 'chk_bills_status' OR REGEXP_LIKE(LOWER(check_clause), '(^|[^a-z0-9_])status([^a-z0-9_]|$)'))
      AND NOT ((BINARY signature IN ('caststatusasbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'caststatusascharcharsetbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'binarystatusin''UNPAID'',''PAID'',''CANCELLED''') AND enforced = 'YES')
        OR (n = 'chk_bills_status' AND BINARY signature IN ('caststatusasbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'caststatusascharcharsetbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'binarystatusin''UNPAID'',''PAID'',''CANCELLED''', 'caststatusasbinaryin''PAID'',''UNPAID''', 'caststatusascharcharsetbinaryin''PAID'',''UNPAID''', 'binarystatusin''PAID'',''UNPAID''', 'caststatusasbinaryin''UNPAID'',''PAID''', 'caststatusascharcharsetbinaryin''UNPAID'',''PAID''', 'binarystatusin''UNPAID'',''PAID''', 'statusin''UNPAID'',''PAID'',''CANCELLED''', 'statusin''PAID'',''UNPAID''', 'statusin''UNPAID'',''PAID''')));
SET @bm_sql = IF(COALESCE((@bm_bad_checks = 0 AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND constraint_name = 'chk_bills_status' AND constraint_type = 'CHECK'
      AND table_name <> 'bills'
)), 0), 'DO 0',
    'SELECT `ABORT_PRE04_BILLS_CHECK_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_check_bills = 'SELECT EXISTS(
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = ''bills'' AND tc.constraint_type = ''CHECK'' AND tc.enforced = ''YES''
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '''', 1, 0, ''i''), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN (''caststatusasbinaryin''''UNPAID'''',''''PAID'''',''''CANCELLED'''''', ''caststatusascharcharsetbinaryin''''UNPAID'''',''''PAID'''',''''CANCELLED'''''', ''binarystatusin''''UNPAID'''',''''PAID'''',''''CANCELLED'''''')
) INTO @bm_bills_check_ok';
PREPARE bm_check_bills FROM @bm_check_bills;
EXECUTE bm_check_bills;
SET @bm_bills_status_ok = EXISTS (SELECT 1 FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'bills' AND column_name = 'status'
      AND column_type = 'varchar(20)' AND is_nullable = 'NO');
SET @bm_bills_remove_named = EXISTS (SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND table_name = 'bills' AND constraint_type = 'CHECK'
      AND constraint_name = 'chk_bills_status') AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.constraint_name = 'chk_bills_status' AND tc.table_schema = @bm_db AND tc.table_name = 'bills' AND tc.constraint_type = 'CHECK' AND tc.enforced = 'YES'
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN ('caststatusasbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'caststatusascharcharsetbinaryin''UNPAID'',''PAID'',''CANCELLED''', 'binarystatusin''UNPAID'',''PAID'',''CANCELLED''')
);

SET @bm_invalid = 0;
SET @bm_sql = IF(@bm_has_fee_campaigns, 'SELECT COUNT(*) INTO @bm_invalid FROM fee_campaigns
    WHERE status IS NULL OR CAST(status AS BINARY) NOT IN (''OPEN'', ''CLOSED'')
       OR CHAR_LENGTH(status) > 20', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE05_FEE_CAMPAIGNS_STATUS` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_bad_checks
FROM (
    SELECT tc.constraint_name AS n, tc.enforced AS enforced, c.check_clause,
           REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) AS signature
    FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = 'fee_campaigns' AND tc.constraint_type = 'CHECK'
) AS checks_found
WHERE (n = 'chk_fee_campaigns_status' OR REGEXP_LIKE(LOWER(check_clause), '(^|[^a-z0-9_])status([^a-z0-9_]|$)'))
      AND NOT ((BINARY signature IN ('caststatusasbinaryin''OPEN'',''CLOSED''', 'caststatusascharcharsetbinaryin''OPEN'',''CLOSED''', 'binarystatusin''OPEN'',''CLOSED''') AND enforced = 'YES')
        OR (n = 'chk_fee_campaigns_status' AND BINARY signature IN ('caststatusasbinaryin''OPEN'',''CLOSED''', 'caststatusascharcharsetbinaryin''OPEN'',''CLOSED''', 'binarystatusin''OPEN'',''CLOSED''', 'statusin''OPEN'',''CLOSED''')));
SET @bm_sql = IF(COALESCE((@bm_bad_checks = 0 AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND constraint_name = 'chk_fee_campaigns_status' AND constraint_type = 'CHECK'
      AND table_name <> 'fee_campaigns'
)), 0), 'DO 0',
    'SELECT `ABORT_PRE04_FEE_CAMPAIGNS_CHECK_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_check_fee_campaigns = 'SELECT EXISTS(
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = ''fee_campaigns'' AND tc.constraint_type = ''CHECK'' AND tc.enforced = ''YES''
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '''', 1, 0, ''i''), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN (''caststatusasbinaryin''''OPEN'''',''''CLOSED'''''', ''caststatusascharcharsetbinaryin''''OPEN'''',''''CLOSED'''''', ''binarystatusin''''OPEN'''',''''CLOSED'''''')
) INTO @bm_fee_campaigns_check_ok';
PREPARE bm_check_fee_campaigns FROM @bm_check_fee_campaigns;
EXECUTE bm_check_fee_campaigns;
SET @bm_fee_campaigns_status_ok = EXISTS (SELECT 1 FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'fee_campaigns' AND column_name = 'status'
      AND column_type = 'varchar(20)' AND is_nullable = 'NO');
SET @bm_fee_campaigns_remove_named = EXISTS (SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND table_name = 'fee_campaigns' AND constraint_type = 'CHECK'
      AND constraint_name = 'chk_fee_campaigns_status') AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.constraint_name = 'chk_fee_campaigns_status' AND tc.table_schema = @bm_db AND tc.table_name = 'fee_campaigns' AND tc.constraint_type = 'CHECK' AND tc.enforced = 'YES'
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN ('caststatusasbinaryin''OPEN'',''CLOSED''', 'caststatusascharcharsetbinaryin''OPEN'',''CLOSED''', 'binarystatusin''OPEN'',''CLOSED''')
);

SET @bm_invalid = 0;
SET @bm_sql = IF(@bm_has_pending_initial_fee_requests, 'SELECT COUNT(*) INTO @bm_invalid FROM pending_initial_fee_requests
    WHERE status IS NULL OR CAST(status AS BINARY) NOT IN (''WAITING_FOR_PERIOD'', ''COMPLETED'', ''NEEDS_REVIEW'', ''SKIPPED'')
       OR CHAR_LENGTH(status) > 32', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE05_PENDING_STATUS` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_bad_checks
FROM (
    SELECT tc.constraint_name AS n, tc.enforced AS enforced, c.check_clause,
           REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) AS signature
    FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = 'pending_initial_fee_requests' AND tc.constraint_type = 'CHECK'
) AS checks_found
WHERE (n = 'chk_pending_initial_fee_status' OR REGEXP_LIKE(LOWER(check_clause), '(^|[^a-z0-9_])status([^a-z0-9_]|$)'))
      AND NOT ((BINARY signature IN ('caststatusasbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'caststatusascharcharsetbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'binarystatusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''') AND enforced = 'YES')
        OR (n = 'chk_pending_initial_fee_status' AND BINARY signature IN ('caststatusasbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'caststatusascharcharsetbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'binarystatusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'caststatusasbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW''', 'caststatusascharcharsetbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW''', 'binarystatusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW''', 'statusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'statusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW''')));
SET @bm_sql = IF(COALESCE((@bm_bad_checks = 0 AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND constraint_name = 'chk_pending_initial_fee_status' AND constraint_type = 'CHECK'
      AND table_name <> 'pending_initial_fee_requests'
)), 0), 'DO 0',
    'SELECT `ABORT_PRE04_PENDING_CHECK_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_check_pending = 'SELECT EXISTS(
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = ''pending_initial_fee_requests'' AND tc.constraint_type = ''CHECK'' AND tc.enforced = ''YES''
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '''', 1, 0, ''i''), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN (''caststatusasbinaryin''''WAITING_FOR_PERIOD'''',''''COMPLETED'''',''''NEEDS_REVIEW'''',''''SKIPPED'''''', ''caststatusascharcharsetbinaryin''''WAITING_FOR_PERIOD'''',''''COMPLETED'''',''''NEEDS_REVIEW'''',''''SKIPPED'''''', ''binarystatusin''''WAITING_FOR_PERIOD'''',''''COMPLETED'''',''''NEEDS_REVIEW'''',''''SKIPPED'''''')
) INTO @bm_pending_check_ok';
PREPARE bm_check_pending FROM @bm_check_pending;
EXECUTE bm_check_pending;
SET @bm_pending_status_ok = EXISTS (SELECT 1 FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests' AND column_name = 'status'
      AND column_type = 'varchar(32)' AND is_nullable = 'NO');
SET @bm_pending_remove_named = EXISTS (SELECT 1 FROM information_schema.table_constraints
    WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests' AND constraint_type = 'CHECK'
      AND constraint_name = 'chk_pending_initial_fee_status') AND NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints tc
    JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.constraint_name = 'chk_pending_initial_fee_status' AND tc.table_schema = @bm_db AND tc.table_name = 'pending_initial_fee_requests' AND tc.constraint_type = 'CHECK' AND tc.enforced = 'YES'
      AND BINARY REPLACE(REGEXP_REPLACE(c.check_clause, @bm_check_normalizer, '', 1, 0, 'i'), CONCAT(CHAR(92), CHAR(39)), CHAR(39)) IN ('caststatusasbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'caststatusascharcharsetbinaryin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''', 'binarystatusin''WAITING_FOR_PERIOD'',''COMPLETED'',''NEEDS_REVIEW'',''SKIPPED''')
);

SET @bm_invalid = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.payment_method'), 'SELECT COUNT(*) INTO @bm_invalid FROM bills
    WHERE payment_method IS NOT NULL
      AND (CHAR_LENGTH(payment_method) > 20 OR CAST(payment_method AS BINARY) NOT IN (''CASH'', ''SEPAY''))', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE06_PAYMENT_METHOD` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_payment_ok = EXISTS (SELECT 1 FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'bills' AND column_name = 'payment_method'
      AND column_type = 'varchar(20)' AND is_nullable = 'YES');
SET @bm_sql = IF(COALESCE((@bm_payment_ok OR NOT EXISTS (
    SELECT 1 FROM information_schema.table_constraints tc JOIN information_schema.check_constraints c
      ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
    WHERE tc.table_schema = @bm_db AND tc.table_name = 'bills' AND tc.constraint_type = 'CHECK'
      AND REGEXP_LIKE(LOWER(c.check_clause), '(^|[^a-z0-9_])payment_method([^a-z0-9_]|$)')
)), 0), 'DO 0',
    'SELECT `ABORT_PRE06_PAYMENT_CHECK_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- Unknown prefix/functional dependencies could change semantics or break
-- MODIFY after expand. Ordinary full-column indexes are retained.
SET @bm_sql = IF(NOT EXISTS (
    SELECT 1 FROM information_schema.statistics i
    WHERE i.table_schema = @bm_db AND (
       (i.table_name = 'bills' AND NOT @bm_payment_ok AND (
           (i.column_name = 'payment_method' AND i.sub_part IS NOT NULL)
           OR REGEXP_LIKE(LOWER(i.expression), '(^|[^a-z0-9_])payment_method([^a-z0-9_]|$)')))
       OR (((i.table_name = 'bills' AND NOT @bm_bills_status_ok)
            OR (i.table_name = 'fee_campaigns' AND NOT @bm_fee_campaigns_status_ok)
            OR (i.table_name = 'pending_initial_fee_requests' AND NOT @bm_pending_status_ok)) AND (
           (i.column_name = 'status' AND i.sub_part IS NOT NULL)
           OR REGEXP_LIKE(LOWER(i.expression), '(^|[^a-z0-9_])status([^a-z0-9_]|$)')))
    )
), 'DO 0', 'SELECT `ABORT_PRE06_REWRITE_INDEX_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-07: GROUP BY uses each index column's original collation. Composite
-- UNIQUE permits multiple rows when any member is NULL. An absent optional
-- key member will be added nullable and therefore cannot create a duplicate.
SET @bm_dup_U01 = 'SELECT COUNT(*) INTO @bm_U01_duplicates FROM (
    SELECT 1 FROM bills WHERE issue_apartment_id IS NOT NULL AND billing_period IS NOT NULL AND fee_code IS NOT NULL
    GROUP BY issue_apartment_id, billing_period, fee_code HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U01_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.issue_apartment_id') AND JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.billing_period') AND JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.fee_code'), @bm_dup_U01, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U01_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U01_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_dup_U02 = 'SELECT COUNT(*) INTO @bm_U02_duplicates FROM (
    SELECT 1 FROM bills WHERE household_id IS NOT NULL AND campaign_id IS NOT NULL
    GROUP BY household_id, campaign_id HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U02_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.household_id') AND JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.campaign_id'), @bm_dup_U02, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U02_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U02_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_dup_U03 = 'SELECT COUNT(*) INTO @bm_U03_duplicates FROM (
    SELECT 1 FROM fee_types WHERE fee_code IS NOT NULL
    GROUP BY fee_code HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U03_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_types.fee_code'), @bm_dup_U03, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U03_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U03_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_dup_U04 = 'SELECT COUNT(*) INTO @bm_U04_duplicates FROM (
    SELECT 1 FROM fee_campaigns WHERE campaign_code IS NOT NULL
    GROUP BY campaign_code HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U04_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.campaign_code'), @bm_dup_U04, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U04_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U04_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_dup_U05 = 'SELECT COUNT(*) INTO @bm_U05_duplicates FROM (
    SELECT 1 FROM fee_campaigns WHERE open_mandatory_key IS NOT NULL
    GROUP BY open_mandatory_key HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U05_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.open_mandatory_key'), @bm_dup_U05, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U05_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U05_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_dup_U06 = 'SELECT COUNT(*) INTO @bm_U06_duplicates FROM (
    SELECT 1 FROM pending_initial_fee_requests WHERE household_id IS NOT NULL AND billing_period IS NOT NULL AND fee_code IS NOT NULL
    GROUP BY household_id, billing_period, fee_code HAVING COUNT(*) > 1
) AS duplicate_keys';
SET @bm_U06_duplicates = 0;
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.pending_initial_fee_requests.household_id') AND JSON_CONTAINS_PATH(@bm_columns, 'one', '$.pending_initial_fee_requests.billing_period') AND JSON_CONTAINS_PATH(@bm_columns, 'one', '$.pending_initial_fee_requests.fee_code'), @bm_dup_U06, 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U06_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE07_U06_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-08: inspect whole FK, including every column and both rules.
-- RESTRICT and NO ACTION have the same immediate enforcement in InnoDB.
SET @bm_fk_probe = '
    SELECT COUNT(*), COALESCE(SUM(valid_fk), 0) INTO @bm_total_fks, @bm_good_fks
    FROM (
        SELECT COUNT(*) = 1 AND MAX(k.ordinal_position = 1
                   AND k.position_in_unique_constraint = 1
                   AND k.column_name = ''fee_type_id''
                   AND k.referenced_table_schema = @bm_db
                   AND k.referenced_table_name = ''fee_types''
                   AND k.referenced_column_name = ''id''
                   AND r.update_rule IN (''RESTRICT'', ''NO ACTION'')
                   AND r.delete_rule IN (''RESTRICT'', ''NO ACTION'')) AS valid_fk
        FROM information_schema.key_column_usage k
        JOIN information_schema.referential_constraints r
          ON r.constraint_schema = k.constraint_schema AND r.constraint_name = k.constraint_name
         AND r.table_name = k.table_name
        WHERE k.table_schema = @bm_db AND k.table_name = ''fee_campaigns''
        GROUP BY k.constraint_name
        HAVING SUM(k.column_name = ''fee_type_id'') > 0
    ) AS scoped_fks';
PREPARE bm_fk_probe FROM @bm_fk_probe;
EXECUTE bm_fk_probe;
SET @bm_sql = IF(COALESCE((@bm_total_fks = @bm_good_fks AND @bm_good_fks <= 1
    AND (@bm_good_fks = 1 OR NOT EXISTS (
        SELECT 1 FROM information_schema.referential_constraints
        WHERE constraint_schema = @bm_db AND constraint_name = 'fk_fee_campaign_fee_type'
    ))
    AND NOT EXISTS (SELECT 1 FROM information_schema.key_column_usage k
        WHERE k.referenced_table_name IS NOT NULL AND (
           (k.table_schema = @bm_db AND (
              (k.table_name = 'bills' AND k.column_name = 'payment_method' AND NOT @bm_payment_ok)
              OR (k.table_name = 'bills' AND k.column_name = 'status' AND NOT @bm_bills_status_ok)
              OR (k.table_name = 'fee_campaigns' AND k.column_name = 'status' AND NOT @bm_fee_campaigns_status_ok)
              OR (k.table_name = 'pending_initial_fee_requests' AND k.column_name = 'status' AND NOT @bm_pending_status_ok)))
           OR (k.referenced_table_schema = @bm_db AND (
              (k.referenced_table_name = 'bills' AND k.referenced_column_name = 'payment_method' AND NOT @bm_payment_ok)
              OR (k.referenced_table_name = 'bills' AND k.referenced_column_name = 'status' AND NOT @bm_bills_status_ok)
              OR (k.referenced_table_name = 'fee_campaigns' AND k.referenced_column_name = 'status' AND NOT @bm_fee_campaigns_status_ok)
              OR (k.referenced_table_name = 'pending_initial_fee_requests' AND k.referenced_column_name = 'status' AND NOT @bm_pending_status_ok)))
        )
    )), 0), 'DO 0',
    'SELECT `ABORT_PRE08_FK_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-09: align with the application's case-insensitive lookup over ASCII codes.
-- Do not infer a match by trimming, accent folding, or picking one of several IDs.
SET @bm_invalid = 0;
SET @bm_sql = IF(@bm_has_fee_types, 'SELECT COUNT(*) INTO @bm_invalid FROM fee_types
    WHERE NOT REGEXP_LIKE(fee_code, ''^[A-Za-z0-9_-]{1,32}$'', ''c'')', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE09_FEE_TYPES_CODE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_campaigns, 'SELECT COUNT(*) INTO @bm_invalid FROM fee_campaigns
    WHERE NOT REGEXP_LIKE(fee_code, ''^[A-Za-z0-9_-]{1,32}$'', ''c'')', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE09_FEE_CAMPAIGNS_CODE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_fc_rows = 0;
SET @bm_sql = IF(@bm_has_fee_campaigns, 'SELECT COUNT(*) INTO @bm_fc_rows FROM fee_campaigns', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_fc_rows = 0 OR @bm_has_fee_types), 0), 'DO 0',
    'SELECT `ABORT_PRE09_MISSING_CATALOG` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_mapping_join = 'CAST(UPPER(ft.fee_code COLLATE utf8mb4_0900_as_cs) AS BINARY)
                       = CAST(UPPER(fc.fee_code COLLATE utf8mb4_0900_as_cs) AS BINARY)';
SET @bm_fee_id_expr = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.fee_type_id'), 'fc.fee_type_id', 'NULL');
SET @bm_bad_mapping = 0;
SET @bm_fee_updates = 0;
SET @bm_sql = IF(@bm_fc_rows > 0, CONCAT(
    'SELECT COUNT(*) INTO @bm_bad_mapping FROM (
        SELECT fc.id FROM fee_campaigns fc LEFT JOIN fee_types ft ON ', @bm_mapping_join, '
        GROUP BY fc.id, ', IF(@bm_fee_id_expr = 'NULL', 'fc.fee_code', @bm_fee_id_expr), '
        HAVING COUNT(ft.id) <> 1 OR (', @bm_fee_id_expr, ' IS NOT NULL
             AND NOT (MIN(ft.id) <=> ', @bm_fee_id_expr, '))
    ) AS mapping_issues'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_bad_mapping = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE09_MISSING_AMBIGUOUS_OR_WRONG_MAPPING` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_fc_rows > 0, CONCAT('SELECT COUNT(*) INTO @bm_fee_updates FROM fee_campaigns fc WHERE ',
    @bm_fee_id_expr, ' IS NULL'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- U03 must guard future case-insensitive FeeType lookups as well.
SET @bm_lookup_collation = COALESCE(
    (SELECT collation_name FROM information_schema.columns WHERE table_schema = @bm_db
     AND table_name = 'fee_types' AND column_name = 'fee_code'),
    (SELECT default_collation_name FROM information_schema.schemata WHERE schema_name = @bm_db));
SET @bm_sql = IF(REGEXP_LIKE(@bm_lookup_collation, '^utf8mb4_[a-z0-9_]+$', 'c'), 'DO 0',
    'SELECT `ABORT_PRE09_LOOKUP_COLLATION` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = CONCAT(
    'WITH RECURSIVE letters(n) AS (SELECT 65 UNION ALL SELECT n + 1 FROM letters WHERE n < 90)
     SELECT COUNT(*) INTO @bm_lookup_case_mismatch FROM letters
     WHERE CONVERT(CHAR(n) USING utf8mb4) COLLATE ', @bm_lookup_collation,
     ' <> CONVERT(CHAR(n + 32) USING utf8mb4) COLLATE ', @bm_lookup_collation);
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_lookup_case_mismatch = 0, 'DO 0',
    'SELECT `ABORT_PRE09_LOOKUP_CASE_SENSITIVE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-10: compare projected values using the exact destination collation.
-- Use bytes to identify changes, so a case-only change is not skipped.
SET @bm_key_collation = COALESCE(
    (SELECT collation_name FROM information_schema.columns
        WHERE table_schema = @bm_db AND table_name = 'fee_campaigns' AND column_name = 'open_mandatory_key'),
    (SELECT table_collation FROM information_schema.tables WHERE table_schema = @bm_db AND table_name = 'fee_campaigns'),
    (SELECT default_collation_name FROM information_schema.schemata WHERE schema_name = @bm_db)
);
SET @bm_sql = IF(COALESCE((REGEXP_LIKE(@bm_key_collation, '^utf8mb4_[a-z0-9_]+$', 'c')
    AND NOT EXISTS (SELECT 1 FROM information_schema.columns
        WHERE table_schema = @bm_db AND table_name = 'fee_campaigns'
          AND column_name = 'open_mandatory_key' AND collation_name IS NULL)), 0), 'DO 0',
    'SELECT `ABORT_PRE10_KEY_COLLATION` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_projection = 'CASE WHEN fc.mandatory <> 0 AND CAST(fc.status AS BINARY) = ''OPEN''
                       THEN CONCAT(fc.billing_period COLLATE utf8mb4_0900_as_cs, '':'',
                                   fc.fee_code COLLATE utf8mb4_0900_as_cs) ELSE NULL END';
SET @bm_key_expr = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.open_mandatory_key'), 'fc.open_mandatory_key', 'NULL');
SET @bm_key_changes = CONCAT('NOT (CAST(', @bm_key_expr, ' AS BINARY) <=> CAST((', @bm_projection, ') AS BINARY))');
SET @bm_preview_invalid = 0;
SET @bm_preview_dup = 0;
SET @bm_key_updates = 0;
SET @bm_sql = IF(@bm_fc_rows > 0, CONCAT(
    'SELECT COUNT(*) INTO @bm_preview_invalid FROM fee_campaigns fc
        WHERE CHAR_LENGTH((', @bm_projection, ')) > 48 OR fc.mandatory IS NULL
          OR (fc.mandatory <> 0 AND CAST(fc.status AS BINARY) = ''OPEN''
               AND NOT REGEXP_LIKE(fc.billing_period, ''^[0-9]{4}-(0[1-9]|1[0-2])$'', ''c''))'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_preview_invalid = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE10_PROJECTED_LENGTH_OR_PERIOD` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
-- Count groups, including zero, without relying on SELECT INTO on an empty result.
SET @bm_sql = IF(@bm_fc_rows > 0, CONCAT(
    'SELECT COUNT(*) INTO @bm_preview_dup FROM (
        SELECT p.projected FROM (
            SELECT CONVERT((', @bm_projection, ') USING utf8mb4) COLLATE ', @bm_key_collation, ' AS projected
            FROM fee_campaigns fc
        ) p WHERE p.projected IS NOT NULL GROUP BY p.projected HAVING COUNT(*) > 1
    ) AS duplicate_projection'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_preview_dup = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE10_DUPLICATE_PROJECTED_KEY` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_fc_rows > 0, CONCAT('SELECT COUNT(*) INTO @bm_key_updates FROM fee_campaigns fc WHERE ',
    @bm_key_changes), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- Leave any unexpected unique index or CHECK touching the derived values for review.
-- An existing full unique key also blocks a transient collision with another row's old key.
SET @bm_sql = IF(COALESCE(((@bm_key_updates = 0 AND @bm_fee_updates = 0) OR (
    NOT EXISTS (SELECT 1 FROM information_schema.triggers
        WHERE event_object_schema = @bm_db AND event_object_table = 'fee_campaigns'
          AND event_manipulation = 'UPDATE')
    AND NOT EXISTS (SELECT 1 FROM information_schema.columns
        WHERE table_schema = @bm_db AND table_name = 'fee_campaigns'
          AND (extra LIKE '%on update%' OR generation_expression <> ''))
    AND NOT EXISTS (SELECT 1 FROM information_schema.table_constraints tc
        JOIN information_schema.check_constraints c
          ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
        WHERE tc.table_schema = @bm_db AND tc.table_name = 'fee_campaigns' AND tc.constraint_type = 'CHECK'
          AND REGEXP_LIKE(LOWER(c.check_clause), '(^|[^a-z0-9_])(open_mandatory_key|fee_type_id)([^a-z0-9_]|$)'))
    AND NOT EXISTS (SELECT 1 FROM information_schema.statistics
        WHERE table_schema = @bm_db AND table_name = 'fee_campaigns' AND non_unique = 0
          AND (expression IS NOT NULL OR column_name = 'fee_type_id'))
    AND NOT EXISTS (SELECT 1 FROM JSON_TABLE(@bm_indexes, '$[*]' COLUMNS(
        t VARCHAR(64) PATH '$[0]', parts VARCHAR(2048) PATH '$[2]', nu INT PATH '$[3]',
        usable INT PATH '$[4]', has_open INT PATH '$[5]'
    )) i WHERE i.t = 'fee_campaigns' AND i.nu = 0 AND i.has_open = 1
           AND (i.parts <> 'open_mandatory_key' OR i.usable <> 1))
    AND NOT EXISTS (SELECT 1 FROM information_schema.key_column_usage k
        WHERE (k.table_schema = @bm_db AND k.table_name = 'fee_campaigns'
               AND k.column_name = 'open_mandatory_key' AND k.referenced_table_name IS NOT NULL)
           OR (k.referenced_table_schema = @bm_db AND k.referenced_table_name = 'fee_campaigns'
               AND k.referenced_column_name IN ('open_mandatory_key', 'fee_type_id')))
)), 0), 'DO 0',
    'SELECT `ABORT_PRE10_BACKFILL_SCHEMA_CONFLICT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_transient = 0;
SET @bm_sql = IF(@bm_key_updates > 0 AND JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U05')) = '1', CONCAT(
    'SELECT COUNT(*) INTO @bm_transient FROM fee_campaigns fc
     JOIN fee_campaigns other ON other.id <> fc.id AND other.open_mandatory_key =
          CONVERT((', @bm_projection, ') USING utf8mb4) COLLATE ', @bm_key_collation, '
     WHERE ', @bm_key_changes), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_transient = 0), 0), 'DO 0',
    'SELECT `ABORT_PRE10_TRANSIENT_UNIQUE_COLLISION` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- PRE-11: no bill backfill. A known missing snapshot column expands as NULL.
SELECT 'PREFLIGHT_OK' AS migration_phase, @bm_fee_updates AS expected_fee_type_updates,
       @bm_key_updates AS expected_mandatory_key_updates;

-- 3. Verified backup / restore gate. Manual attestations bind the reviewed
-- manifest to this schema and server. DDL below is unreachable in probe mode.
SET @bm_sql = IF(COALESCE((@bm02c_execute = 1
    AND REGEXP_LIKE(CONVERT(COALESCE(@bm02c_backup_sha256, '') USING utf8mb4), '^[0-9a-f]{64}$', 'c')
    AND BINARY @bm02c_backup_sha256 = BINARY @bm02c_rehearsed_backup_sha256
    AND @bm02c_rehearsal_verified = 1 AND @bm02c_baseline_verified = 1
    AND IS_USED_LOCK(CONCAT('bm02c:', @bm_db)) = CONNECTION_ID()), 0), 'DO 0',
    'SELECT `ABORT_GATE_BACKUP_RESTORE_OR_PROBE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'BACKUP_GATE_OK' AS migration_phase;

-- Snapshot original data by table and ID. The digest includes every original
-- column except the two explicitly backfilled campaign columns. Binary casts
-- preserve case/trailing spaces; JSON arrays distinguish NULL from empty text.
-- Session-local tables never persist if the mysql batch exits on error.
SET SESSION group_concat_max_len = 1048576;
CREATE TEMPORARY TABLE bm02c_rows_before (
    table_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    row_id BIGINT NOT NULL,
    row_hash BINARY(32) NOT NULL,
    PRIMARY KEY (table_id, row_id)
) ENGINE=InnoDB;

SELECT GROUP_CONCAT(CONCAT('HEX(CAST(r.`', REPLACE(column_name, '`', '``'), '` AS BINARY))')
                    ORDER BY ordinal_position SEPARATOR ',')
INTO @bm_digest_fee_types
FROM information_schema.columns
WHERE table_schema = @bm_db AND table_name = 'fee_types';
SET @bm_sql = IF(COALESCE((NOT @bm_has_fee_types OR (@bm_digest_fee_types IS NOT NULL
    AND OCTET_LENGTH(@bm_digest_fee_types) < @@session.group_concat_max_len)), 0), 'DO 0',
    'SELECT `ABORT_SNAPSHOT_FEE_TYPES_SIZE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_types, CONCAT('INSERT INTO bm02c_rows_before
    SELECT ''fee_types'', r.id, UNHEX(SHA2(JSON_ARRAY(', @bm_digest_fee_types, '), 256)) FROM fee_types r'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT GROUP_CONCAT(CONCAT('HEX(CAST(r.`', REPLACE(column_name, '`', '``'), '` AS BINARY))')
                    ORDER BY ordinal_position SEPARATOR ',')
INTO @bm_digest_fee_campaigns
FROM information_schema.columns
WHERE table_schema = @bm_db AND table_name = 'fee_campaigns'
      AND column_name NOT IN ('fee_type_id','open_mandatory_key');
SET @bm_sql = IF(COALESCE((NOT @bm_has_fee_campaigns OR (@bm_digest_fee_campaigns IS NOT NULL
    AND OCTET_LENGTH(@bm_digest_fee_campaigns) < @@session.group_concat_max_len)), 0), 'DO 0',
    'SELECT `ABORT_SNAPSHOT_FEE_CAMPAIGNS_SIZE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_campaigns, CONCAT('INSERT INTO bm02c_rows_before
    SELECT ''fee_campaigns'', r.id, UNHEX(SHA2(JSON_ARRAY(', @bm_digest_fee_campaigns, '), 256)) FROM fee_campaigns r'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT GROUP_CONCAT(CONCAT('HEX(CAST(r.`', REPLACE(column_name, '`', '``'), '` AS BINARY))')
                    ORDER BY ordinal_position SEPARATOR ',')
INTO @bm_digest_pending_initial_fee_requests
FROM information_schema.columns
WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests';
SET @bm_sql = IF(COALESCE((NOT @bm_has_pending_initial_fee_requests OR (@bm_digest_pending_initial_fee_requests IS NOT NULL
    AND OCTET_LENGTH(@bm_digest_pending_initial_fee_requests) < @@session.group_concat_max_len)), 0), 'DO 0',
    'SELECT `ABORT_SNAPSHOT_PENDING_INITIAL_FEE_REQUESTS_SIZE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_pending_initial_fee_requests, CONCAT('INSERT INTO bm02c_rows_before
    SELECT ''pending_initial_fee_requests'', r.id, UNHEX(SHA2(JSON_ARRAY(', @bm_digest_pending_initial_fee_requests, '), 256)) FROM pending_initial_fee_requests r'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT GROUP_CONCAT(CONCAT('HEX(CAST(r.`', REPLACE(column_name, '`', '``'), '` AS BINARY))')
                    ORDER BY ordinal_position SEPARATOR ',')
INTO @bm_digest_bills
FROM information_schema.columns
WHERE table_schema = @bm_db AND table_name = 'bills';
SET @bm_sql = IF(COALESCE((NOT @bm_has_bills OR (@bm_digest_bills IS NOT NULL
    AND OCTET_LENGTH(@bm_digest_bills) < @@session.group_concat_max_len)), 0), 'DO 0',
    'SELECT `ABORT_SNAPSHOT_BILLS_SIZE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills, CONCAT('INSERT INTO bm02c_rows_before
    SELECT ''bills'', r.id, UNHEX(SHA2(JSON_ARRAY(', @bm_digest_bills, '), 256)) FROM bills r'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- POST-15: protect unrelated metadata, including within the four target tables.
-- Record the exact names that may be added or replaced; keep existing equivalents.
SELECT COALESCE(JSON_ARRAYAGG(CONCAT(k.t, '.', k.n)), JSON_ARRAY()) INTO @bm_new_indexes
FROM JSON_TABLE(@bm_expected_keys, '$[*]' COLUMNS(
    t VARCHAR(64) PATH '$[1]', n VARCHAR(64) PATH '$[2]'
)) k WHERE NOT EXISTS (
    SELECT 1 FROM information_schema.statistics i
    WHERE i.table_schema = @bm_db AND i.table_name = k.t AND i.index_name = k.n
);
SET @bm_new_indexes = IF(@bm_good_fks = 0 AND NOT EXISTS (
    SELECT 1 FROM information_schema.statistics WHERE table_schema = @bm_db
    AND table_name = 'fee_campaigns' AND index_name = 'fk_fee_campaign_fee_type'
), JSON_ARRAY_APPEND(@bm_new_indexes, '$', 'fee_campaigns.fk_fee_campaign_fee_type'), @bm_new_indexes);
SET @bm_changed_checks = JSON_ARRAY(
    IF(NOT @bm_bills_check_ok OR @bm_bills_remove_named, 'bills.chk_bills_status', NULL),
    IF(NOT @bm_fee_campaigns_check_ok OR @bm_fee_campaigns_remove_named, 'fee_campaigns.chk_fee_campaigns_status', NULL),
    IF(NOT @bm_pending_check_ok OR @bm_pending_remove_named, 'pending_initial_fee_requests.chk_pending_initial_fee_status', NULL)
);
SET @bm_new_fk = IF(@bm_good_fks = 0, 'fee_campaigns.fk_fee_campaign_fee_type', '');
-- Exclude estimated row counts and other mutable optimizer statistics.
SET @bm_outside_query = 'SELECT UNHEX(SHA2(JSON_ARRAY(''TABLE'',table_name,table_type,engine,row_format,table_collation,create_options,table_comment), 256)) AS object_hash
     FROM information_schema.tables WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name)))
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''COLUMN'',table_name,ordinal_position,column_name,IF(((table_name = ''bills'' AND ((column_name = ''status'' AND NOT @bm_bills_status_ok)
                  OR (column_name = ''payment_method'' AND NOT @bm_payment_ok)))
               OR (table_name = ''fee_campaigns'' AND column_name = ''status'' AND NOT @bm_fee_campaigns_status_ok)
               OR (table_name = ''pending_initial_fee_requests'' AND column_name = ''status'' AND NOT @bm_pending_status_ok)), NULL, column_type),IF(((table_name = ''bills'' AND ((column_name = ''status'' AND NOT @bm_bills_status_ok)
                  OR (column_name = ''payment_method'' AND NOT @bm_payment_ok)))
               OR (table_name = ''fee_campaigns'' AND column_name = ''status'' AND NOT @bm_fee_campaigns_status_ok)
               OR (table_name = ''pending_initial_fee_requests'' AND column_name = ''status'' AND NOT @bm_pending_status_ok)), NULL, is_nullable),column_default,character_set_name,collation_name,extra,generation_expression,column_comment), 256)) AS object_hash
     FROM information_schema.columns WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name))) AND (JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name, ''.'', JSON_QUOTE(column_name)))
          OR NOT ((table_name = ''bills'' AND column_name IN
            (''issue_apartment_id'',''billing_period'',''fee_code'',''campaign_id'',''household_id'',''representative_resident_id_at_issue'',''payment_method''))
            OR (table_name = ''fee_campaigns'' AND column_name IN (''fee_type_id'',''open_mandatory_key''))))
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''INDEX'',table_name,index_name,seq_in_index,column_name,expression,collation,sub_part,non_unique,index_type,is_visible,index_comment), 256)) AS object_hash
     FROM information_schema.statistics WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name))) AND NOT JSON_CONTAINS(@bm_new_indexes, JSON_QUOTE(CONCAT(table_name, ''.'', index_name)))
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''CONSTRAINT'',table_name,constraint_name,constraint_type,enforced), 256)) AS object_hash
     FROM information_schema.table_constraints WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name))) AND NOT JSON_CONTAINS(@bm_new_indexes, JSON_QUOTE(CONCAT(table_name, ''.'', constraint_name)))
          AND NOT JSON_CONTAINS(@bm_changed_checks, JSON_QUOTE(CONCAT(table_name, ''.'', constraint_name)))
          AND CONCAT(table_name, ''.'', constraint_name) <> @bm_new_fk
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''KEY_COLUMN'',table_name,constraint_name,column_name,ordinal_position,position_in_unique_constraint,referenced_table_schema,referenced_table_name,referenced_column_name), 256)) AS object_hash
     FROM information_schema.key_column_usage WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name))) AND NOT JSON_CONTAINS(@bm_new_indexes, JSON_QUOTE(CONCAT(table_name, ''.'', constraint_name)))
          AND NOT JSON_CONTAINS(@bm_changed_checks, JSON_QUOTE(CONCAT(table_name, ''.'', constraint_name)))
          AND CONCAT(table_name, ''.'', constraint_name) <> @bm_new_fk
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''FK'',table_name,constraint_name,referenced_table_name,unique_constraint_schema,unique_constraint_name,match_option,update_rule,delete_rule), 256)) AS object_hash
     FROM information_schema.referential_constraints WHERE constraint_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name))) AND CONCAT(table_name, ''.'', constraint_name) <> @bm_new_fk
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''PARTITION'',table_name,partition_name,subpartition_name,partition_ordinal_position,subpartition_ordinal_position,partition_method,subpartition_method,partition_expression,subpartition_expression,partition_description), 256)) AS object_hash
     FROM information_schema.partitions WHERE table_schema = @bm_db AND (table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', table_name)))
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''VIEW'',table_name,view_definition,check_option,is_updatable,definer,security_type,character_set_client,collation_connection), 256)) AS object_hash
     FROM information_schema.views WHERE table_schema = @bm_db
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''TRIGGER'',trigger_name,event_manipulation,event_object_table,action_order,action_statement,action_timing,sql_mode,definer), 256)) AS object_hash
     FROM information_schema.triggers WHERE trigger_schema = @bm_db
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''ROUTINE'',specific_name,routine_name,routine_type,dtd_identifier,routine_definition,is_deterministic,sql_data_access,security_type,sql_mode,definer), 256)) AS object_hash
     FROM information_schema.routines WHERE routine_schema = @bm_db
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''EVENT'',event_name,event_definition,event_type,execute_at,interval_value,interval_field,starts,ends,status,on_completion,sql_mode,definer), 256)) AS object_hash
     FROM information_schema.events WHERE event_schema = @bm_db
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''CHECK'',tc.table_name,tc.constraint_name,c.check_clause),256)) AS object_hash
     FROM information_schema.table_constraints tc JOIN information_schema.check_constraints c
       ON c.constraint_schema = tc.constraint_schema AND c.constraint_name = tc.constraint_name
     WHERE tc.table_schema = @bm_db AND tc.constraint_type = ''CHECK'' AND (tc.table_name NOT IN (''bills'',''fee_types'',''fee_campaigns'',''pending_initial_fee_requests'') OR JSON_CONTAINS_PATH(@bm_columns, ''one'', CONCAT(''$.'', tc.table_name))) AND NOT JSON_CONTAINS(@bm_changed_checks, JSON_QUOTE(CONCAT(tc.table_name, ''.'', tc.constraint_name)))
     UNION ALL
     SELECT UNHEX(SHA2(JSON_ARRAY(''SCHEMA'',schema_name,default_character_set_name,default_collation_name,default_encryption),256)) AS object_hash
     FROM information_schema.schemata WHERE schema_name = @bm_db';
CREATE TEMPORARY TABLE bm02c_outside_before (
    object_hash BINARY(32) NOT NULL, INDEX (object_hash)
) ENGINE=InnoDB;
SET @bm_sql = CONCAT('INSERT INTO bm02c_outside_before (object_hash) ', @bm_outside_query);
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'BASELINE_SNAPSHOT_OK' AS migration_phase;

-- 4. Expand only known missing tables/columns. Keys and CHECKs are added later.
SET @bm_sql = IF(NOT @bm_has_fee_types, 'CREATE TABLE fee_types (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fee_code VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    unit VARCHAR(40) NOT NULL,
    default_amount BIGINT NULL,
    mandatory BIT(1) NOT NULL,
    active BIT(1) NOT NULL,
    description VARCHAR(255) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT @bm_has_fee_campaigns, 'CREATE TABLE fee_campaigns (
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
    PRIMARY KEY (id)
) ENGINE=InnoDB', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT @bm_has_pending_initial_fee_requests, 'CREATE TABLE pending_initial_fee_requests (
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
    PRIMARY KEY (id)
) ENGINE=InnoDB', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_campaigns AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.fee_type_id'), 'ALTER TABLE fee_campaigns ADD COLUMN fee_type_id BIGINT NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_campaigns AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.fee_campaigns.open_mandatory_key'), 'ALTER TABLE fee_campaigns ADD COLUMN open_mandatory_key VARCHAR(48) NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.issue_apartment_id'), 'ALTER TABLE bills ADD COLUMN issue_apartment_id BIGINT NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.billing_period'), 'ALTER TABLE bills ADD COLUMN billing_period VARCHAR(7) NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.fee_code'), 'ALTER TABLE bills ADD COLUMN fee_code VARCHAR(32) NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.campaign_id'), 'ALTER TABLE bills ADD COLUMN campaign_id VARCHAR(64) NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.household_id'), 'ALTER TABLE bills ADD COLUMN household_id BIGINT NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.representative_resident_id_at_issue'), 'ALTER TABLE bills ADD COLUMN representative_resident_id_at_issue BIGINT NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills AND NOT JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.payment_method'), 'ALTER TABLE bills ADD COLUMN payment_method VARCHAR(20) NULL', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'EXPAND_OK' AS migration_phase;

-- 5. Controlled DML is one transaction. The backup is the recovery path for
-- earlier DDL. In batch mode any failed assertion closes this session and
-- rolls back uncommitted DML. Never continue in the same session after error.
START TRANSACTION;
SET @bm_sql = IF(@bm_fee_updates > 0, CONCAT(
    'UPDATE fee_campaigns fc JOIN fee_types ft ON ', @bm_mapping_join, '
     SET fc.fee_type_id = ft.id WHERE fc.fee_type_id IS NULL'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql;
EXECUTE bm_stmt;
SET @bm_fee_actual = IF(@bm_fee_updates = 0, 0, ROW_COUNT());
DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_fee_actual = @bm_fee_updates), 0), 'DO 0',
    'SELECT `ABORT_DML_FEE_TYPE_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_key_updates > 0, CONCAT(
    'UPDATE fee_campaigns fc SET open_mandatory_key = ', @bm_projection, '
     WHERE NOT (CAST(fc.open_mandatory_key AS BINARY) <=> CAST((', @bm_projection, ') AS BINARY))'), 'DO 0');
PREPARE bm_stmt FROM @bm_sql;
EXECUTE bm_stmt;
SET @bm_key_actual = IF(@bm_key_updates = 0, 0, ROW_COUNT());
DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_key_actual = @bm_key_updates), 0), 'DO 0',
    'SELECT `ABORT_DML_MANDATORY_KEY_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
-- Verify exact derived values before committing and again in the postcheck.
SET @bm_mapping_final_sql = CONCAT(
    'SELECT COUNT(*) INTO @bm_mapping_errors FROM (
        SELECT fc.id FROM fee_campaigns fc LEFT JOIN fee_types ft ON ', @bm_mapping_join, '
        GROUP BY fc.id, fc.fee_type_id
        HAVING COUNT(ft.id) <> 1 OR fc.fee_type_id IS NULL OR NOT (MIN(ft.id) <=> fc.fee_type_id)
    ) AS mapping_issues');
PREPARE bm_mapping_final FROM @bm_mapping_final_sql;
SET @bm_keys_final_sql = CONCAT(
    'SELECT COUNT(*) INTO @bm_projection_errors FROM fee_campaigns fc
     WHERE NOT (CAST(fc.open_mandatory_key AS BINARY) <=> CAST((', @bm_projection, ') AS BINARY))');
PREPARE bm_keys_final FROM @bm_keys_final_sql;
EXECUTE bm_mapping_final;
EXECUTE bm_keys_final;
SET @bm_sql = IF(COALESCE((@bm_mapping_errors = 0 AND @bm_projection_errors = 0), 0), 'DO 0',
    'SELECT `ABORT_DML_DERIVED_VALUE_MISMATCH` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
COMMIT;
SELECT 'BACKFILL_OK' AS migration_phase, @bm_fee_actual AS updated_fee_type_ids,
       @bm_key_actual AS updated_mandatory_keys;

-- 6. Normalize only known incompatible status/payment types. Retain current
-- character set and collation. Replace only the recognized named legacy
-- CHECK when target CHECK semantics are absent, in the same ALTER.
SELECT collation_name, column_comment INTO @bm_status_collation, @bm_column_comment FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'bills' AND column_name = 'status';
SET @bm_sql = IF(@bm_has_bills AND (NOT @bm_bills_status_ok OR NOT @bm_bills_check_ok OR @bm_bills_remove_named), CONCAT('ALTER TABLE bills ', CONCAT_WS(', ',
    IF(@bm_bills_remove_named, 'DROP CHECK chk_bills_status', NULL),
    IF(@bm_bills_status_ok, NULL, CONCAT('MODIFY COLUMN status VARCHAR(20) CHARACTER SET utf8mb4 COLLATE ',
        @bm_status_collation, ' NOT NULL COMMENT ', QUOTE(@bm_column_comment))),
    IF(@bm_bills_check_ok, NULL, 'ADD CONSTRAINT chk_bills_status CHECK (CAST(status AS BINARY) IN (''UNPAID'', ''PAID'', ''CANCELLED''))'))), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT collation_name, column_comment INTO @bm_status_collation, @bm_column_comment FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'fee_campaigns' AND column_name = 'status';
SET @bm_sql = IF(@bm_has_fee_campaigns AND (NOT @bm_fee_campaigns_status_ok OR NOT @bm_fee_campaigns_check_ok OR @bm_fee_campaigns_remove_named), CONCAT('ALTER TABLE fee_campaigns ', CONCAT_WS(', ',
    IF(@bm_fee_campaigns_remove_named, 'DROP CHECK chk_fee_campaigns_status', NULL),
    IF(@bm_fee_campaigns_status_ok, NULL, CONCAT('MODIFY COLUMN status VARCHAR(20) CHARACTER SET utf8mb4 COLLATE ',
        @bm_status_collation, ' NOT NULL COMMENT ', QUOTE(@bm_column_comment))),
    IF(@bm_fee_campaigns_check_ok, NULL, 'ADD CONSTRAINT chk_fee_campaigns_status CHECK (CAST(status AS BINARY) IN (''OPEN'', ''CLOSED''))'))), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT @bm_has_fee_campaigns, 'ALTER TABLE fee_campaigns ADD CONSTRAINT chk_fee_campaigns_status CHECK (CAST(status AS BINARY) IN (''OPEN'', ''CLOSED''))', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT collation_name, column_comment INTO @bm_status_collation, @bm_column_comment FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests' AND column_name = 'status';
SET @bm_sql = IF(@bm_has_pending_initial_fee_requests AND (NOT @bm_pending_status_ok OR NOT @bm_pending_check_ok OR @bm_pending_remove_named), CONCAT('ALTER TABLE pending_initial_fee_requests ', CONCAT_WS(', ',
    IF(@bm_pending_remove_named, 'DROP CHECK chk_pending_initial_fee_status', NULL),
    IF(@bm_pending_status_ok, NULL, CONCAT('MODIFY COLUMN status VARCHAR(32) CHARACTER SET utf8mb4 COLLATE ',
        @bm_status_collation, ' NOT NULL COMMENT ', QUOTE(@bm_column_comment))),
    IF(@bm_pending_check_ok, NULL, 'ADD CONSTRAINT chk_pending_initial_fee_status CHECK (CAST(status AS BINARY) IN (''WAITING_FOR_PERIOD'', ''COMPLETED'', ''NEEDS_REVIEW'', ''SKIPPED''))'))), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT @bm_has_pending_initial_fee_requests, 'ALTER TABLE pending_initial_fee_requests ADD CONSTRAINT chk_pending_initial_fee_status CHECK (CAST(status AS BINARY) IN (''WAITING_FOR_PERIOD'', ''COMPLETED'', ''NEEDS_REVIEW'', ''SKIPPED''))', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT collation_name, column_comment INTO @bm_payment_collation, @bm_column_comment FROM information_schema.columns
    WHERE table_schema = @bm_db AND table_name = 'bills' AND column_name = 'payment_method';
SET @bm_sql = IF(JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.payment_method') AND NOT @bm_payment_ok, CONCAT('ALTER TABLE bills MODIFY COLUMN payment_method VARCHAR(20) CHARACTER SET utf8mb4 COLLATE ',
           @bm_payment_collation, ' NULL COMMENT ', QUOTE(@bm_column_comment)), 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'NORMALIZE_OK' AS migration_phase;

-- 7. Install missing keys and full, visible BTREE indexes. Keep any existing
-- idx_bill_household_id because dependent FK/index usage has not been proven.
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U01')) = '1'), 'ALTER TABLE bills ADD CONSTRAINT uq_bill_apartment_period_fee UNIQUE (issue_apartment_id, billing_period, fee_code)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U02')) = '1'), 'ALTER TABLE bills ADD CONSTRAINT uq_bill_household_campaign UNIQUE (household_id, campaign_id)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U03')) = '1'), 'ALTER TABLE fee_types ADD CONSTRAINT uq_fee_type_code UNIQUE (fee_code)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U04')) = '1'), 'ALTER TABLE fee_campaigns ADD CONSTRAINT uq_fee_campaign_code UNIQUE (campaign_code)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U05')) = '1'), 'ALTER TABLE fee_campaigns ADD CONSTRAINT uq_fee_campaign_open_mandatory UNIQUE (open_mandatory_key)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U06')) = '1'), 'ALTER TABLE pending_initial_fee_requests ADD CONSTRAINT uq_pending_initial_fee_household_period_code UNIQUE (household_id, billing_period, fee_code)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I01')) = '1'), 'CREATE INDEX idx_bill_rep_status ON bills (representative_resident_id_at_issue, status)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I02')) = '1'), 'CREATE INDEX idx_bill_status_due_date ON bills (status, due_date)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I03')) = '1'), 'CREATE INDEX idx_fee_campaign_period_code_status ON fee_campaigns (billing_period, fee_code, status)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I04')) = '1'), 'CREATE INDEX idx_pending_fee_period_code_status ON pending_initial_fee_requests (billing_period, fee_code, status)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(NOT (JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I05')) = '1'), 'CREATE INDEX idx_pending_fee_status ON pending_initial_fee_requests (status)', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_good_fks = 0, 'ALTER TABLE fee_campaigns ADD CONSTRAINT fk_fee_campaign_fee_type
    FOREIGN KEY (fee_type_id) REFERENCES fee_types (id) ON DELETE RESTRICT ON UPDATE RESTRICT', 'DO 0');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT 'CONSTRAINTS_OK' AS migration_phase;

-- 8. Postcheck (all assertions abort the mysql batch, not just display rows).
-- POST-01/02: equal counts plus matching ID for every current row prove the
-- same ID set (primary keys were checked). POST-03–06: compare digest per ID.
SELECT COUNT(*) INTO @bm_after_count FROM fee_types;
SET @bm_sql = IF(COALESCE((@bm_after_count = (SELECT COUNT(*) FROM bm02c_rows_before WHERE table_id = 'fee_types')), 0), 'DO 0',
    'SELECT `ABORT_POST01_FEE_TYPES_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_types, CONCAT('SELECT COUNT(*) INTO @bm_mismatch FROM fee_types r
    LEFT JOIN bm02c_rows_before b ON b.table_id = ''fee_types'' AND b.row_id = r.id
    WHERE b.row_id IS NULL OR NOT (b.row_hash <=> UNHEX(SHA2(JSON_ARRAY(',
    @bm_digest_fee_types, '), 256)))'), 'SELECT 0 INTO @bm_mismatch');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_mismatch = 0), 0), 'DO 0',
    'SELECT `ABORT_POST02_06_FEE_TYPES_ROW_OR_VALUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_after_count FROM fee_campaigns;
SET @bm_sql = IF(COALESCE((@bm_after_count = (SELECT COUNT(*) FROM bm02c_rows_before WHERE table_id = 'fee_campaigns')), 0), 'DO 0',
    'SELECT `ABORT_POST01_FEE_CAMPAIGNS_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_fee_campaigns, CONCAT('SELECT COUNT(*) INTO @bm_mismatch FROM fee_campaigns r
    LEFT JOIN bm02c_rows_before b ON b.table_id = ''fee_campaigns'' AND b.row_id = r.id
    WHERE b.row_id IS NULL OR NOT (b.row_hash <=> UNHEX(SHA2(JSON_ARRAY(',
    @bm_digest_fee_campaigns, '), 256)))'), 'SELECT 0 INTO @bm_mismatch');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_mismatch = 0), 0), 'DO 0',
    'SELECT `ABORT_POST02_06_FEE_CAMPAIGNS_ROW_OR_VALUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_after_count FROM pending_initial_fee_requests;
SET @bm_sql = IF(COALESCE((@bm_after_count = (SELECT COUNT(*) FROM bm02c_rows_before WHERE table_id = 'pending_initial_fee_requests')), 0), 'DO 0',
    'SELECT `ABORT_POST01_PENDING_INITIAL_FEE_REQUESTS_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_pending_initial_fee_requests, CONCAT('SELECT COUNT(*) INTO @bm_mismatch FROM pending_initial_fee_requests r
    LEFT JOIN bm02c_rows_before b ON b.table_id = ''pending_initial_fee_requests'' AND b.row_id = r.id
    WHERE b.row_id IS NULL OR NOT (b.row_hash <=> UNHEX(SHA2(JSON_ARRAY(',
    @bm_digest_pending_initial_fee_requests, '), 256)))'), 'SELECT 0 INTO @bm_mismatch');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_mismatch = 0), 0), 'DO 0',
    'SELECT `ABORT_POST02_06_PENDING_INITIAL_FEE_REQUESTS_ROW_OR_VALUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_after_count FROM bills;
SET @bm_sql = IF(COALESCE((@bm_after_count = (SELECT COUNT(*) FROM bm02c_rows_before WHERE table_id = 'bills')), 0), 'DO 0',
    'SELECT `ABORT_POST01_BILLS_ROW_COUNT` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(@bm_has_bills, CONCAT('SELECT COUNT(*) INTO @bm_mismatch FROM bills r
    LEFT JOIN bm02c_rows_before b ON b.table_id = ''bills'' AND b.row_id = r.id
    WHERE b.row_id IS NULL OR NOT (b.row_hash <=> UNHEX(SHA2(JSON_ARRAY(',
    @bm_digest_bills, '), 256)))'), 'SELECT 0 INTO @bm_mismatch');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_mismatch = 0), 0), 'DO 0',
    'SELECT `ABORT_POST02_06_BILLS_ROW_OR_VALUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.issue_apartment_id') OR NOT EXISTS (SELECT 1 FROM bills WHERE issue_apartment_id IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_ISSUE_APARTMENT_ID_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.billing_period') OR NOT EXISTS (SELECT 1 FROM bills WHERE billing_period IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_BILLING_PERIOD_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.fee_code') OR NOT EXISTS (SELECT 1 FROM bills WHERE fee_code IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_FEE_CODE_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.campaign_id') OR NOT EXISTS (SELECT 1 FROM bills WHERE campaign_id IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_CAMPAIGN_ID_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.household_id') OR NOT EXISTS (SELECT 1 FROM bills WHERE household_id IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_HOUSEHOLD_ID_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.representative_resident_id_at_issue') OR NOT EXISTS (SELECT 1 FROM bills WHERE representative_resident_id_at_issue IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_REPRESENTATIVE_RESIDENT_ID_AT_ISSUE_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_CONTAINS_PATH(@bm_columns, 'one', '$.bills.payment_method') OR NOT EXISTS (SELECT 1 FROM bills WHERE payment_method IS NOT NULL)), 0), 'DO 0',
    'SELECT `ABORT_POST05_NEW_PAYMENT_METHOD_MUST_BE_NULL` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- POST-07/08: target column definitions and exact enforced CHECK semantics.
SET @bm_post = 1;
EXECUTE bm_columns_probe;
SET @bm_sql = IF(COALESCE((@bm_bad_columns = 0 AND (
    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = @bm_db
      AND table_type = 'BASE TABLE' AND engine = 'InnoDB'
      AND table_name IN ('bills','fee_types','fee_campaigns','pending_initial_fee_requests')
) = 4 AND EXISTS (
    SELECT 1 FROM information_schema.columns WHERE table_schema = @bm_db AND table_name = 'bills'
      AND column_name = 'payment_method' AND column_type = 'varchar(20)' AND is_nullable = 'YES'
)), 0), 'DO 0',
    'SELECT `ABORT_POST07_COLUMN_OR_TABLE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
EXECUTE bm_check_bills;
SET @bm_sql = IF(COALESCE((@bm_bills_check_ok AND EXISTS (
    SELECT 1 FROM information_schema.columns WHERE table_schema = @bm_db AND table_name = 'bills'
      AND column_name = 'status' AND column_type = 'varchar(20)' AND is_nullable = 'NO'
)), 0), 'DO 0',
    'SELECT `ABORT_POST08_BILLS_STATUS_CHECK` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
EXECUTE bm_check_fee_campaigns;
SET @bm_sql = IF(COALESCE((@bm_fee_campaigns_check_ok AND EXISTS (
    SELECT 1 FROM information_schema.columns WHERE table_schema = @bm_db AND table_name = 'fee_campaigns'
      AND column_name = 'status' AND column_type = 'varchar(20)' AND is_nullable = 'NO'
)), 0), 'DO 0',
    'SELECT `ABORT_POST08_FEE_CAMPAIGNS_STATUS_CHECK` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
EXECUTE bm_check_pending;
SET @bm_sql = IF(COALESCE((@bm_pending_check_ok AND EXISTS (
    SELECT 1 FROM information_schema.columns WHERE table_schema = @bm_db AND table_name = 'pending_initial_fee_requests'
      AND column_name = 'status' AND column_type = 'varchar(32)' AND is_nullable = 'NO'
)), 0), 'DO 0',
    'SELECT `ABORT_POST08_PENDING_STATUS_CHECK` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- POST-09/10 and POST-14: check structure again, then recompute duplicates.
EXECUTE bm_indexes_probe;
EXECUTE bm_key_probe;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U01')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U01_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U01; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U01_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U01_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U02')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U02_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U02; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U02_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U02_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U03')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U03_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U03; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U03_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U03_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U04')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U04_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U04; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U04_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U04_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U05')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U05_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U05; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U05_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U05_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.U06')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST09_U06_UNIQUE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
PREPARE bm_stmt FROM @bm_dup_U06; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_U06_duplicates = 0), 0), 'DO 0',
    'SELECT `ABORT_POST10_U06_DUPLICATE` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I01')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST14_I01_QUERY_INDEX` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I02')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST14_I02_QUERY_INDEX` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I03')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST14_I03_QUERY_INDEX` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I04')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST14_I04_QUERY_INDEX` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((JSON_UNQUOTE(JSON_EXTRACT(@bm_keys_ready, '$.I05')) = '1'), 0), 'DO 0',
    'SELECT `ABORT_POST14_I05_QUERY_INDEX` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- POST-11/12/13: exact mapping, restrictive FK and calculated key.
EXECUTE bm_mapping_final;
EXECUTE bm_fk_probe;
EXECUTE bm_keys_final;
SET @bm_sql = IF(COALESCE((@bm_mapping_errors = 0), 0), 'DO 0',
    'SELECT `ABORT_POST11_MISSING_AMBIGUOUS_OR_WRONG_MAPPING` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_total_fks = 1 AND @bm_good_fks = 1), 0), 'DO 0',
    'SELECT `ABORT_POST12_RESTRICT_FK` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SET @bm_sql = IF(COALESCE((@bm_projection_errors = 0), 0), 'DO 0',
    'SELECT `ABORT_POST13_PROJECTED_KEY` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;

-- POST-15: bidirectional, order-independent difference over metadata hashes.
CREATE TEMPORARY TABLE bm02c_outside_after (
    object_hash BINARY(32) NOT NULL, INDEX (object_hash)
) ENGINE=InnoDB;
SET @bm_sql = CONCAT('INSERT INTO bm02c_outside_after (object_hash) ', @bm_outside_query);
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
SELECT COUNT(*) INTO @bm_outside_before_count FROM bm02c_outside_before;
SELECT COUNT(*) INTO @bm_outside_after_count FROM bm02c_outside_after;
SELECT COUNT(*) INTO @bm_missing_objects FROM bm02c_outside_before b LEFT JOIN bm02c_outside_after a
    ON a.object_hash = b.object_hash WHERE a.object_hash IS NULL;
SELECT COUNT(*) INTO @bm_added_objects FROM bm02c_outside_after a LEFT JOIN bm02c_outside_before b
    ON b.object_hash = a.object_hash WHERE b.object_hash IS NULL;
SET @bm_sql = IF(COALESCE((@bm_outside_before_count = @bm_outside_after_count
    AND @bm_missing_objects = 0 AND @bm_added_objects = 0), 0), 'DO 0',
    'SELECT `ABORT_POST15_OUTSIDE_SCHEMA_CHANGED` FROM DUAL');
PREPARE bm_stmt FROM @bm_sql; EXECUTE bm_stmt; DEALLOCATE PREPARE bm_stmt;
DEALLOCATE PREPARE bm_columns_probe;
DEALLOCATE PREPARE bm_indexes_probe;
DEALLOCATE PREPARE bm_key_probe;
DEALLOCATE PREPARE bm_fk_probe;
DEALLOCATE PREPARE bm_mapping_final;
DEALLOCATE PREPARE bm_keys_final;
DEALLOCATE PREPARE bm_check_bills;
DEALLOCATE PREPARE bm_check_fee_campaigns;
DEALLOCATE PREPARE bm_check_pending;

DROP TEMPORARY TABLE bm02c_rows_before, bm02c_outside_before, bm02c_outside_after;
DO RELEASE_LOCK(CONCAT('bm02c:', @bm_db));
SELECT 'POSTCHECK_OK' AS migration_phase;
