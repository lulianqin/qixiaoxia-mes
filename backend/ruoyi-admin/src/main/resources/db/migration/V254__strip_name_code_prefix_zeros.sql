-- ============================================================
-- V254: 名称/冗余字段中的 00 前缀清理（工单名称、来源销售订单、任务名称等）
--
-- 背景：V253 已把「编号列」的前导 0 清掉，但历史名称字段仍冗余保存了旧编号文本，
--       如工单名称「橙色苹果纸袋-00SO20261207008」、来源销售订单「00SO20260715001」、
--       排产任务名称「00WO20260702002-001」、领料单名称、采购单名称等。
-- 处理：对所有 qxx_* 表中「承载编号/名称」的列，把「连续 2 个及以上 0 + 大写字母」
--       收敛为只保留字母（0{2,}([A-Z]) → $1），只影响带前导 0 的编号片段，
--       纯数字/正常编号/普通中文名称不受影响。
-- 幂等：带 REGEXP 过滤条件，重复执行无副作用；列不存在时游标自然跳过。
-- 字符集：utf8mb4
-- 日期：2026-12-14
-- ============================================================

SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS strip_name_code_leading_zeros;
CREATE PROCEDURE strip_name_code_leading_zeros()
BEGIN
    DECLARE done INT DEFAULT 0;
    DECLARE tname VARCHAR(64);
    DECLARE cname VARCHAR(64);
    DECLARE cur CURSOR FOR
        SELECT TABLE_NAME, COLUMN_NAME
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME LIKE 'qxx\_%'
          AND COLUMN_NAME IN ('workorder_name', 'task_name', 'source_code', 'source_order_code',
                              'client_order_code', 'order_name', 'issue_name');
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;

    OPEN cur;
    read_loop: LOOP
        FETCH cur INTO tname, cname;
        IF done = 1 THEN
            LEAVE read_loop;
        END IF;
        SET @sql = CONCAT('UPDATE `', tname, '` SET `', cname, '` = REGEXP_REPLACE(`', cname,
                          '`, ''0{2,}([A-Z])'', ''$1'') WHERE `', cname, '` REGEXP ''0{2,}[A-Z]''');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE cur;
END;

CALL strip_name_code_leading_zeros();
DROP PROCEDURE IF EXISTS strip_name_code_leading_zeros;
