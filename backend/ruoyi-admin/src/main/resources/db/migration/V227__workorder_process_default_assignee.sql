-- ============================================================
-- V227：工单工序快照增加「默认机台 / 默认负责人」
--
-- 背景：自动排产按工序创建任务时机台靠动态匹配、负责人为空，
--       开工前必须逐个点甘特图补齐，开单页无法一次配置。
-- 方案：qxx_pro_workorder_process 增加工单级默认值，
--       生成任务时优先取快照默认值，没有才回退动态匹配；
--       保存工单时同步覆盖该工单已生成的任务。
-- 注意：本迁移只做 ALTER，无 DML，不需要显式 factory_id。
-- ============================================================

SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS add_col_if_missing;
CREATE PROCEDURE add_col_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=col) THEN
        SET @s = ddl; PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END;

CALL add_col_if_missing('qxx_pro_workorder_process', 'default_workstation_id',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_workstation_id BIGINT NULL COMMENT ''默认机台ID(开工条件,空则自动匹配)'' AFTER vendor_name');
CALL add_col_if_missing('qxx_pro_workorder_process', 'default_workstation_code',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_workstation_code VARCHAR(64) NULL COMMENT ''默认机台编码快照'' AFTER default_workstation_id');
CALL add_col_if_missing('qxx_pro_workorder_process', 'default_workstation_name',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_workstation_name VARCHAR(128) NULL COMMENT ''默认机台名称快照'' AFTER default_workstation_code');
CALL add_col_if_missing('qxx_pro_workorder_process', 'default_leader_id',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_leader_id BIGINT NULL COMMENT ''默认负责人ID(开工条件)'' AFTER default_workstation_name');
CALL add_col_if_missing('qxx_pro_workorder_process', 'default_leader_name',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_leader_name VARCHAR(64) NULL COMMENT ''默认负责人账号快照'' AFTER default_leader_id');
CALL add_col_if_missing('qxx_pro_workorder_process', 'default_leader_nick',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN default_leader_nick VARCHAR(64) NULL COMMENT ''默认负责人姓名快照'' AFTER default_leader_name');

DROP PROCEDURE IF EXISTS add_col_if_missing;
