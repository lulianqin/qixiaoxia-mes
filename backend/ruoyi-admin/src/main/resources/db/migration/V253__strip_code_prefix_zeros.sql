-- ============================================================
-- V253: 单据编号去掉前导 0 + 关闭编码规则左补 0
--
-- 背景：编码规则（sys_auto_code_rule）配置了 is_padded=1 / padded_char=0 / padded_method=L，
--       生成时会按 max_length 用 0 左补齐，导致 00SO20261212008 / 00WO20261209002 这类编号。
-- 处理：
--   ① 规则改为不补齐（新生成编号不再带前导 0）
--   ② 历史数据：所有业务编码列去掉前导 0（仅匹配「0+字母」开头，避免误改纯数字编码）
--   ③ 编码生成结果快照 sys_auto_code_result.last_result 同步去前导 0
-- 幂等：UPDATE 带条件，重复执行无副作用；列不存在时游标自然跳过。
-- 字符集：utf8mb4
-- 日期：2026-12-12
-- ============================================================

SET NAMES utf8mb4;

-- ① 编码规则：不再左补 0
UPDATE sys_auto_code_rule
SET is_padded = '0'
WHERE is_padded = '1'
  AND (padded_char = '0' OR padded_char IS NULL OR padded_char = '');

-- ② 历史数据：业务编码列去掉前导 0
DROP PROCEDURE IF EXISTS strip_code_leading_zeros;
CREATE PROCEDURE strip_code_leading_zeros()
BEGIN
    DECLARE done INT DEFAULT 0;
    DECLARE tname VARCHAR(64);
    DECLARE cname VARCHAR(64);
    DECLARE cur CURSOR FOR
        SELECT TABLE_NAME, COLUMN_NAME
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME LIKE 'qxx\_%'
          AND COLUMN_NAME IN ('workorder_code', 'task_code', 'feedback_code', 'issue_code',
                              'recpt_code', 'card_code', 'order_code', 'process_code', 'route_code');
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;

    OPEN cur;
    read_loop: LOOP
        FETCH cur INTO tname, cname;
        IF done = 1 THEN
            LEAVE read_loop;
        END IF;
        SET @sql = CONCAT('UPDATE `', tname, '` SET `', cname, '` = TRIM(LEADING ''0'' FROM `', cname, '`) ',
                          'WHERE `', cname, '` REGEXP ''^0+[A-Za-z]''');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE cur;
END;

CALL strip_code_leading_zeros();
DROP PROCEDURE IF EXISTS strip_code_leading_zeros;

-- ③ 编码生成结果快照
UPDATE sys_auto_code_result
SET last_result = TRIM(LEADING '0' FROM last_result)
WHERE last_result REGEXP '^0+[A-Za-z]';
