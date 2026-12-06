-- ============================================================
-- V236：报工单位 / 生产末道 / 完工勾选 / 退料按报工 / 人工入库关联
--
-- 背景：
--   1) 不同工序的投入/产出单位不同（印刷上机 kg、下机米；制袋上机张、下机个），
--      单位需配置在工艺路线工序节点，并快照到工单工序与报工。
--   2) 取消自动入库：下机数量不一定是最终成品，入库由人工录入。
--   3) 完工改为报工人勾选（is_production_end 工序），不再按数量自动判定。
--   4) 退料按报工独立生成退料单，审核独立过账。
--
-- 幂等：ALTER 前查 information_schema；字典 INSERT 用 WHERE NOT EXISTS。
-- 说明：本迁移只做 DDL + 字典，无业务 DML，不需要显式 factory_id。
-- ============================================================

SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS add_col_if_missing;
CREATE PROCEDURE add_col_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=col) THEN
        SET @s = ddl; PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END;

-- ── 1. 工艺路线工序：单位 / 报表模板 / 生产末道 ──
CALL add_col_if_missing('qxx_pro_route_process', 'input_unit_code',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN input_unit_code VARCHAR(32) NULL COMMENT ''投入单位编码(空=取物料主单位)'' AFTER need_workstation');
CALL add_col_if_missing('qxx_pro_route_process', 'input_unit_name',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN input_unit_name VARCHAR(32) NULL COMMENT ''投入单位名称'' AFTER input_unit_code');
CALL add_col_if_missing('qxx_pro_route_process', 'output_unit_code',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN output_unit_code VARCHAR(32) NULL COMMENT ''产出单位编码(空=取物料主单位)'' AFTER input_unit_name');
CALL add_col_if_missing('qxx_pro_route_process', 'output_unit_name',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN output_unit_name VARCHAR(32) NULL COMMENT ''产出单位名称'' AFTER output_unit_code');
CALL add_col_if_missing('qxx_pro_route_process', 'report_template_id',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN report_template_id BIGINT NULL COMMENT ''报工报表模板ID(空=通用报表)'' AFTER output_unit_name');
CALL add_col_if_missing('qxx_pro_route_process', 'is_production_end',
    'ALTER TABLE qxx_pro_route_process ADD COLUMN is_production_end CHAR(1) NOT NULL DEFAULT ''N'' COMMENT ''是否生产末道(Y-是:报工可勾选完工,N-否)'' AFTER report_template_id');

-- ── 2. 工单工序快照（开单冻结）──
CALL add_col_if_missing('qxx_pro_workorder_process', 'input_unit_code',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN input_unit_code VARCHAR(32) NULL COMMENT ''投入单位编码快照'' AFTER need_workstation');
CALL add_col_if_missing('qxx_pro_workorder_process', 'input_unit_name',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN input_unit_name VARCHAR(32) NULL COMMENT ''投入单位名称快照'' AFTER input_unit_code');
CALL add_col_if_missing('qxx_pro_workorder_process', 'output_unit_code',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN output_unit_code VARCHAR(32) NULL COMMENT ''产出单位编码快照'' AFTER input_unit_name');
CALL add_col_if_missing('qxx_pro_workorder_process', 'output_unit_name',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN output_unit_name VARCHAR(32) NULL COMMENT ''产出单位名称快照'' AFTER output_unit_code');
CALL add_col_if_missing('qxx_pro_workorder_process', 'report_template_id',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN report_template_id BIGINT NULL COMMENT ''报工报表模板ID快照'' AFTER output_unit_name');
CALL add_col_if_missing('qxx_pro_workorder_process', 'is_production_end',
    'ALTER TABLE qxx_pro_workorder_process ADD COLUMN is_production_end CHAR(1) NOT NULL DEFAULT ''N'' COMMENT ''是否生产末道快照'' AFTER report_template_id');

-- ── 3. 报工：单位 / 班次 / 退料单 / 完工勾选 ──
CALL add_col_if_missing('qxx_pro_feedback', 'input_unit_code',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN input_unit_code VARCHAR(32) NULL COMMENT ''投入单位编码快照'' AFTER unit_name');
CALL add_col_if_missing('qxx_pro_feedback', 'input_unit_name',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN input_unit_name VARCHAR(32) NULL COMMENT ''投入单位名称快照'' AFTER input_unit_code');
CALL add_col_if_missing('qxx_pro_feedback', 'output_unit_code',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN output_unit_code VARCHAR(32) NULL COMMENT ''产出单位编码快照'' AFTER input_unit_name');
CALL add_col_if_missing('qxx_pro_feedback', 'output_unit_name',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN output_unit_name VARCHAR(32) NULL COMMENT ''产出单位名称快照'' AFTER output_unit_code');
CALL add_col_if_missing('qxx_pro_feedback', 'shift_id',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN shift_id BIGINT NULL COMMENT ''班次ID(快照)'' AFTER output_unit_name');
CALL add_col_if_missing('qxx_pro_feedback', 'shift_name',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN shift_name VARCHAR(64) NULL COMMENT ''班次名称(快照)'' AFTER shift_id');
CALL add_col_if_missing('qxx_pro_feedback', 'rt_issue_id',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN rt_issue_id BIGINT NULL COMMENT ''退料单ID(本次报工生成的退料单)'' AFTER shift_name');
CALL add_col_if_missing('qxx_pro_feedback', 'rt_issue_code',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN rt_issue_code VARCHAR(64) NULL COMMENT ''退料单编码(快照)'' AFTER rt_issue_id');
CALL add_col_if_missing('qxx_pro_feedback', 'complete_flag',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN complete_flag CHAR(1) NOT NULL DEFAULT ''N'' COMMENT ''是否触发完工(Y-本次报工审核后完工,N-不触发)'' AFTER rt_issue_code');
CALL add_col_if_missing('qxx_pro_feedback', 'complete_reason',
    'ALTER TABLE qxx_pro_feedback ADD COLUMN complete_reason VARCHAR(500) NULL COMMENT ''完工原因(欠产强制完工时填写)'' AFTER complete_flag');

-- ── 4. 退料单：关联报工/工序 ──
CALL add_col_if_missing('qxx_wm_rt_issue', 'feedback_id',
    'ALTER TABLE qxx_wm_rt_issue ADD COLUMN feedback_id BIGINT NULL COMMENT ''来源报工ID(报工生成时填写)'' AFTER rt_name');
CALL add_col_if_missing('qxx_wm_rt_issue', 'process_id',
    'ALTER TABLE qxx_wm_rt_issue ADD COLUMN process_id BIGINT NULL COMMENT ''工序ID'' AFTER workorder_name');
CALL add_col_if_missing('qxx_wm_rt_issue', 'process_code',
    'ALTER TABLE qxx_wm_rt_issue ADD COLUMN process_code VARCHAR(64) NULL COMMENT ''工序编码'' AFTER process_id');
CALL add_col_if_missing('qxx_wm_rt_issue_line', 'feedback_id',
    'ALTER TABLE qxx_wm_rt_issue_line ADD COLUMN feedback_id BIGINT NULL COMMENT ''来源报工ID'' AFTER issue_line_id');
CALL add_col_if_missing('qxx_wm_rt_issue_line', 'process_id',
    'ALTER TABLE qxx_wm_rt_issue_line ADD COLUMN process_id BIGINT NULL COMMENT ''工序ID'' AFTER feedback_id');
CALL add_col_if_missing('qxx_wm_rt_issue_line', 'process_code',
    'ALTER TABLE qxx_wm_rt_issue_line ADD COLUMN process_code VARCHAR(64) NULL COMMENT ''工序编码'' AFTER process_id');

-- ── 5. 人工入库关联工序/报工（workorder 已存在）──
CALL add_col_if_missing('qxx_wm_item_recpt', 'process_id',
    'ALTER TABLE qxx_wm_item_recpt ADD COLUMN process_id BIGINT NULL COMMENT ''来源工序ID(生产入库)'' AFTER workorder_code');
CALL add_col_if_missing('qxx_wm_item_recpt', 'process_code',
    'ALTER TABLE qxx_wm_item_recpt ADD COLUMN process_code VARCHAR(64) NULL COMMENT ''来源工序编码'' AFTER process_id');
CALL add_col_if_missing('qxx_wm_item_recpt', 'feedback_id',
    'ALTER TABLE qxx_wm_item_recpt ADD COLUMN feedback_id BIGINT NULL COMMENT ''来源报工ID'' AFTER process_code');

-- ── 6. 工序参数扩展：人员类型（PERSON）──
CALL add_col_if_missing('qxx_pro_feedback_param', 'actual_user_id',
    'ALTER TABLE qxx_pro_feedback_param ADD COLUMN actual_user_id BIGINT NULL COMMENT ''人员参数ID(PERSON类型时填写)'' AFTER actual_value');

DROP PROCEDURE IF EXISTS add_col_if_missing;

-- ── 7. 字典：工序计量单位 ──
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '工序计量单位', 'mes_process_unit', '0', 'admin', NOW(), '工艺路线工序投入/产出单位'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'mes_process_unit');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '千克', 'KG', 'mes_process_unit', '', 'primary', 'N', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'KG');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '米', 'M', 'mes_process_unit', '', 'primary', 'N', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'M');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '张', 'SHEET', 'mes_process_unit', '', 'primary', 'N', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'SHEET');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '个', 'PCS', 'mes_process_unit', '', 'primary', 'Y', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'PCS');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '卷', 'ROLL', 'mes_process_unit', '', 'primary', 'N', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'ROLL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '吨', 'TON', 'mes_process_unit', '', 'primary', 'N', '0', 'admin', NOW(), ''
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_process_unit' AND dict_value = 'TON');
