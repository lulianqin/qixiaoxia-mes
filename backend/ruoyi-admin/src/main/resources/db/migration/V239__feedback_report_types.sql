-- ============================================================
-- V239：报工报表改为 3 张固定报表
--   1) 印刷日报 PRINT_DAILY
--   2) 制袋日报 BAG_DAILY
--   3) 总表 ORDER_SUMMARY
-- 模板仍可配置显示列和顺序；扩展属性列由后端自动追加。
-- 幂等：ALTER 前查 information_schema；模板/列先删后插。
-- ============================================================

SET NAMES utf8mb4;

-- ── 1. 模板增加报表类型 ──
SET @exists := (SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'qxx_pro_report_template' AND column_name = 'report_type');
SET @ddl := IF(@exists = 0,
  'ALTER TABLE qxx_pro_report_template ADD COLUMN report_type VARCHAR(32) NOT NULL DEFAULT ''PRINT_DAILY'' COMMENT ''报表类型:PRINT_DAILY/BAG_DAILY/ORDER_SUMMARY'' AFTER process_name',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE qxx_pro_report_template SET report_type = 'PRINT_DAILY' WHERE template_id = 900001;
UPDATE qxx_pro_report_template SET report_type = 'BAG_DAILY' WHERE template_id = 900002;

-- 总表模板
INSERT INTO qxx_pro_report_template (template_id, factory_id, template_code, template_name, process_id, process_name, report_type, description, enable_flag, create_by, create_time)
SELECT 900003, 1, 'ORDER_SUMMARY', '印刷制袋总表', NULL, NULL, 'ORDER_SUMMARY', '订单维度印刷/制袋产量与入库汇总', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900003);

-- ── 2. 重建三张模板的列（固定列；扩展属性列后端自动追加）──
DELETE FROM qxx_pro_report_template_column WHERE template_id IN (900001, 900002, 900003);

-- 印刷日报
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time) VALUES
(901001, 1, 900001, 'statDate', '日期', 'FIELD', 'NONE', 'center', 100, 1, 'Y', 'admin', NOW()),
(901002, 1, 900001, 'shiftName', '班次', 'FIELD', 'NONE', 'center', 80, 2, 'Y', 'admin', NOW()),
(901003, 1, 900001, 'teamMembers', '班组人员', 'FIELD', 'NONE', 'center', 110, 3, 'Y', 'admin', NOW()),
(901004, 1, 900001, 'workstationName', '机台号', 'FIELD', 'NONE', 'center', 90, 4, 'Y', 'admin', NOW()),
(901005, 1, 900001, 'orderCode', '订单号', 'FIELD', 'NONE', 'center', 140, 5, 'Y', 'admin', NOW()),
(901006, 1, 900001, 'orderName', '订单名称', 'FIELD', 'NONE', 'left', 150, 6, 'Y', 'admin', NOW()),
(901007, 1, 900001, 'productSize', '订单尺寸', 'FIELD', 'NONE', 'center', 130, 7, 'Y', 'admin', NOW()),
(901008, 1, 900001, 'paperGram', '克重', 'FIELD', 'NONE', 'center', 80, 8, 'Y', 'admin', NOW()),
(901009, 1, 900001, 'paperType', '纸张', 'FIELD', 'NONE', 'center', 100, 9, 'Y', 'admin', NOW()),
(901010, 1, 900001, 'paperWidth', '门幅', 'FIELD', 'NONE', 'center', 80, 10, 'Y', 'admin', NOW()),
(901011, 1, 900001, 'cutLength', '切段长度', 'FIELD', 'NONE', 'center', 90, 11, 'Y', 'admin', NOW()),
(901012, 1, 900001, 'quantityInput', '上机数量kg', 'FIELD', 'SUM', 'right', 110, 12, 'Y', 'admin', NOW()),
(901013, 1, 900001, 'quantityReturn', '退料数量kg', 'FIELD', 'SUM', 'right', 110, 13, 'Y', 'admin', NOW()),
(901014, 1, 900001, 'theoreticalMeters', '应有下机米数', 'FIELD', 'SUM', 'right', 120, 14, 'Y', 'admin', NOW()),
(901015, 1, 900001, 'actualMeters', '实际下机米数', 'FIELD', 'SUM', 'right', 120, 15, 'Y', 'admin', NOW()),
(901016, 1, 900001, 'theoreticalBags', '应有纸袋数', 'FIELD', 'SUM', 'right', 110, 16, 'Y', 'admin', NOW()),
(901017, 1, 900001, 'lossRate', '损耗%', 'FIELD', 'NONE', 'right', 90, 17, 'Y', 'admin', NOW()),
(901018, 1, 900001, 'lossKg', '损耗kg', 'FIELD', 'SUM', 'right', 90, 18, 'Y', 'admin', NOW()),
(901019, 1, 900001, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 19, 'Y', 'admin', NOW());

-- 制袋日报
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time) VALUES
(901101, 1, 900002, 'statDate', '日期', 'FIELD', 'NONE', 'center', 100, 1, 'Y', 'admin', NOW()),
(901102, 1, 900002, 'shiftName', '班次', 'FIELD', 'NONE', 'center', 80, 2, 'Y', 'admin', NOW()),
(901103, 1, 900002, 'teamMembers', '机组人员', 'FIELD', 'NONE', 'center', 110, 3, 'Y', 'admin', NOW()),
(901104, 1, 900002, 'bagReceiver', '收袋工', 'FIELD', 'NONE', 'center', 100, 4, 'Y', 'admin', NOW()),
(901105, 1, 900002, 'workstationName', '机台号', 'FIELD', 'NONE', 'center', 90, 5, 'Y', 'admin', NOW()),
(901106, 1, 900002, 'orderCode', '订单号', 'FIELD', 'NONE', 'center', 140, 6, 'Y', 'admin', NOW()),
(901107, 1, 900002, 'orderName', '产品名称', 'FIELD', 'NONE', 'left', 150, 7, 'Y', 'admin', NOW()),
(901108, 1, 900002, 'productSize', '产品规格', 'FIELD', 'NONE', 'center', 130, 8, 'Y', 'admin', NOW()),
(901109, 1, 900002, 'orderQty', '订单数量', 'FIELD', 'SUM', 'right', 100, 9, 'Y', 'admin', NOW()),
(901110, 1, 900002, 'paperGram', '克重', 'FIELD', 'NONE', 'center', 80, 10, 'Y', 'admin', NOW()),
(901111, 1, 900002, 'paperWidth', '门幅', 'FIELD', 'NONE', 'center', 80, 11, 'Y', 'admin', NOW()),
(901112, 1, 900002, 'cutLength', '切段长度', 'FIELD', 'NONE', 'center', 90, 12, 'Y', 'admin', NOW()),
(901113, 1, 900002, 'quantityInput', '上机重量kg', 'FIELD', 'SUM', 'right', 110, 13, 'Y', 'admin', NOW()),
(901114, 1, 900002, 'inputMeters', '上机米数', 'FIELD', 'SUM', 'right', 110, 14, 'Y', 'admin', NOW()),
(901115, 1, 900002, 'theoreticalQty', '理论数量', 'FIELD', 'SUM', 'right', 110, 15, 'Y', 'admin', NOW()),
(901116, 1, 900002, 'actualQty', '下机数量', 'FIELD', 'SUM', 'right', 110, 16, 'Y', 'admin', NOW()),
(901117, 1, 900002, 'quantityReturn', '退料', 'FIELD', 'SUM', 'right', 90, 17, 'Y', 'admin', NOW()),
(901118, 1, 900002, 'overQty', '超产', 'FIELD', 'SUM', 'right', 90, 18, 'Y', 'admin', NOW()),
(901119, 1, 900002, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 19, 'Y', 'admin', NOW());

-- 总表
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time) VALUES
(901201, 1, 900003, 'orderCode', '订单号', 'FIELD', 'NONE', 'center', 140, 1, 'Y', 'admin', NOW()),
(901202, 1, 900003, 'orderName', '订单名称', 'FIELD', 'NONE', 'left', 160, 2, 'Y', 'admin', NOW()),
(901203, 1, 900003, 'orderQty', '订单数量', 'FIELD', 'SUM', 'right', 100, 3, 'Y', 'admin', NOW()),
(901204, 1, 900003, 'printMeters', '印刷下机米数', 'FIELD', 'SUM', 'right', 120, 4, 'Y', 'admin', NOW()),
(901205, 1, 900003, 'printInputTons', '卷筒上机重量(吨)', 'FIELD', 'SUM', 'right', 130, 5, 'Y', 'admin', NOW()),
(901206, 1, 900003, 'theoreticalBags', '印刷下机应有纸袋数量', 'FIELD', 'SUM', 'right', 150, 6, 'Y', 'admin', NOW()),
(901207, 1, 900003, 'bagLossRate', '制袋损耗比例%', 'FIELD', 'NONE', 'right', 110, 7, 'Y', 'admin', NOW()),
(901208, 1, 900003, 'expectedQty', '预计下机数量', 'FIELD', 'SUM', 'right', 110, 8, 'Y', 'admin', NOW()),
(901209, 1, 900003, 'actualBagQty', '制袋实际下机数量', 'FIELD', 'SUM', 'right', 130, 9, 'Y', 'admin', NOW()),
(901210, 1, 900003, 'overLossQty', '超损纸袋个数', 'FIELD', 'SUM', 'right', 120, 10, 'Y', 'admin', NOW()),
(901211, 1, 900003, 'actualInboundQty', '实际入库数量', 'FIELD', 'SUM', 'right', 120, 11, 'Y', 'admin', NOW()),
(901212, 1, 900003, 'completeFlag', '是否完结', 'FIELD', 'NONE', 'center', 90, 12, 'Y', 'admin', NOW()),
(901213, 1, 900003, 'inboundDiff', '入库数制袋数差额', 'FIELD', 'SUM', 'right', 130, 13, 'Y', 'admin', NOW()),
(901214, 1, 900003, 'flowSheet', '流转单', 'FIELD', 'NONE', 'center', 150, 14, 'Y', 'admin', NOW());
