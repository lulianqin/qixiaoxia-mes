-- ============================================================
-- V228：新增独立的「免机台」标记（need_workstation）
--
-- 背景：产品入库/销售出库/内部备料等工序没有机台概念，
--       但过去只能按厂内工序排产，开工校验强制要求机台，导致开工被卡。
--       不能复用外协 VENDOR 占位（会污染外协收货/对账链路）。
-- 方案：工序主数据、路线工序、工单工序快照、任务各加独立标记。
--       need_workstation='1'（默认）需要机台；'0' 免机台（仍要求负责人）。
-- 注意：本迁移只做 ALTER，无 DML，既有工序保持需要机台，需用户自行打开免机台开关。
-- ============================================================

SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS add_col_if_missing;
CREATE PROCEDURE add_col_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=col) THEN
        SET @s = ddl; PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END;

CALL add_col_if_missing('qxx_pro_process', 'need_workstation',
    'ALTER TABLE qxx_pro_process ADD COLUMN need_workstation CHAR(1) DEFAULT ''1'' COMMENT ''是否需要机台：1-是(默认) 0-免机台'' AFTER biz_type');
CALL add_col_if_missing('qxx_pro_route_process', 'need_workstation',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN need_workstation CHAR(1) DEFAULT ''1'' COMMENT ''是否需要机台：1-是(默认) 0-免机台'' AFTER is_outsource');
CALL add_col_if_missing('qxx_pro_workorder_process', 'need_workstation',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN need_workstation CHAR(1) DEFAULT ''1'' COMMENT ''是否需要机台：1-是(默认) 0-免机台'' AFTER is_outsource');
CALL add_col_if_missing('qxx_pro_task', 'need_workstation',
    'ALTER TABLE qxx_pro_task ADD COLUMN need_workstation CHAR(1) DEFAULT ''1'' COMMENT ''是否需要机台：1-是(默认) 0-免机台'' AFTER workstation_name');

DROP PROCEDURE IF EXISTS add_col_if_missing;
