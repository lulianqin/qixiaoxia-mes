-- ============================================================
-- V241：按 11 月产量报表附件对齐三张报表列
--   印刷日报：补“个人合计”
--   制袋日报：门幅→长、切段长度→宽，去掉隐藏的“退料”，补“一天合计”
--   总表：仅修正列标题文字
-- 隐藏列（工资/损耗明细/用料/退料等）不进入默认报表。
-- ============================================================

SET NAMES utf8mb4;

DELETE FROM qxx_pro_report_template_column WHERE template_id IN (900001, 900002);

-- 印刷日报（对应 印刷机1号 可见列 A-K、M-Q、X-Z、AG）
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time) VALUES
(902001, 1, 900001, 'statDate', '日期', 'FIELD', 'NONE', 'center', 100, 1, 'Y', 'admin', NOW()),
(902002, 1, 900001, 'shiftName', '班次', 'FIELD', 'NONE', 'center', 80, 2, 'Y', 'admin', NOW()),
(902003, 1, 900001, 'teamMembers', '班组人员', 'FIELD', 'NONE', 'center', 110, 3, 'Y', 'admin', NOW()),
(902004, 1, 900001, 'workstationName', '机台号', 'FIELD', 'NONE', 'center', 90, 4, 'Y', 'admin', NOW()),
(902005, 1, 900001, 'orderCode', '订单号', 'FIELD', 'NONE', 'center', 140, 5, 'Y', 'admin', NOW()),
(902006, 1, 900001, 'orderName', '订单名称', 'FIELD', 'NONE', 'left', 150, 6, 'Y', 'admin', NOW()),
(902007, 1, 900001, 'productSize', '订单尺寸', 'FIELD', 'NONE', 'center', 130, 7, 'Y', 'admin', NOW()),
(902008, 1, 900001, 'paperGram', '克重', 'FIELD', 'NONE', 'center', 80, 8, 'Y', 'admin', NOW()),
(902009, 1, 900001, 'paperType', '纸张', 'FIELD', 'NONE', 'center', 100, 9, 'Y', 'admin', NOW()),
(902010, 1, 900001, 'paperWidth', '门幅', 'FIELD', 'NONE', 'center', 80, 10, 'Y', 'admin', NOW()),
(902011, 1, 900001, 'cutLength', '切段长度', 'FIELD', 'NONE', 'center', 90, 11, 'Y', 'admin', NOW()),
(902012, 1, 900001, 'quantityInput', '上机数量kg', 'FIELD', 'SUM', 'right', 110, 12, 'Y', 'admin', NOW()),
(902013, 1, 900001, 'quantityReturn', '退料数量kg', 'FIELD', 'SUM', 'right', 110, 13, 'Y', 'admin', NOW()),
(902014, 1, 900001, 'theoreticalMeters', '应有下机米数', 'FIELD', 'SUM', 'right', 120, 14, 'Y', 'admin', NOW()),
(902015, 1, 900001, 'actualMeters', '实际下机米数', 'FIELD', 'SUM', 'right', 120, 15, 'Y', 'admin', NOW()),
(902016, 1, 900001, 'personalTotal', '个人合计', 'FIELD', 'NONE', 'right', 100, 16, 'Y', 'admin', NOW()),
(902017, 1, 900001, 'theoreticalBags', '应有纸袋数', 'FIELD', 'SUM', 'right', 110, 17, 'Y', 'admin', NOW()),
(902018, 1, 900001, 'lossRate', '损耗%', 'FIELD', 'NONE', 'right', 90, 18, 'Y', 'admin', NOW()),
(902019, 1, 900001, 'lossKg', '损耗kg', 'FIELD', 'SUM', 'right', 90, 19, 'Y', 'admin', NOW()),
(902020, 1, 900001, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 20, 'Y', 'admin', NOW());

-- 制袋日报（对应 1号全自动 可见列 A-O、R、S、AR）
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time) VALUES
(902101, 1, 900002, 'statDate', '日期', 'FIELD', 'NONE', 'center', 100, 1, 'Y', 'admin', NOW()),
(902102, 1, 900002, 'shiftName', '班次', 'FIELD', 'NONE', 'center', 80, 2, 'Y', 'admin', NOW()),
(902103, 1, 900002, 'teamMembers', '机组人员', 'FIELD', 'NONE', 'center', 110, 3, 'Y', 'admin', NOW()),
(902104, 1, 900002, 'bagReceiver', '收袋工', 'FIELD', 'NONE', 'center', 100, 4, 'Y', 'admin', NOW()),
(902105, 1, 900002, 'workstationName', '机台号', 'FIELD', 'NONE', 'center', 90, 5, 'Y', 'admin', NOW()),
(902106, 1, 900002, 'orderCode', '订单号', 'FIELD', 'NONE', 'center', 140, 6, 'Y', 'admin', NOW()),
(902107, 1, 900002, 'orderName', '产品名称', 'FIELD', 'NONE', 'left', 150, 7, 'Y', 'admin', NOW()),
(902108, 1, 900002, 'productSize', '产品规格', 'FIELD', 'NONE', 'center', 130, 8, 'Y', 'admin', NOW()),
(902109, 1, 900002, 'orderQty', '订单数量', 'FIELD', 'SUM', 'right', 100, 9, 'Y', 'admin', NOW()),
(902110, 1, 900002, 'paperGram', '克重', 'FIELD', 'NONE', 'center', 80, 10, 'Y', 'admin', NOW()),
(902111, 1, 900002, 'paperWidth', '长', 'FIELD', 'NONE', 'center', 80, 11, 'Y', 'admin', NOW()),
(902112, 1, 900002, 'cutLength', '宽', 'FIELD', 'NONE', 'center', 90, 12, 'Y', 'admin', NOW()),
(902113, 1, 900002, 'quantityInput', '上机重量kg', 'FIELD', 'SUM', 'right', 110, 13, 'Y', 'admin', NOW()),
(902114, 1, 900002, 'inputMeters', '上机米数', 'FIELD', 'SUM', 'right', 110, 14, 'Y', 'admin', NOW()),
(902115, 1, 900002, 'theoreticalQty', '理论数量', 'FIELD', 'SUM', 'right', 110, 15, 'Y', 'admin', NOW()),
(902116, 1, 900002, 'actualQty', '下机数量', 'FIELD', 'SUM', 'right', 110, 16, 'Y', 'admin', NOW()),
(902117, 1, 900002, 'dayTotal', '一天合计', 'FIELD', 'NONE', 'right', 100, 17, 'Y', 'admin', NOW()),
(902118, 1, 900002, 'overQty', '超产', 'FIELD', 'SUM', 'right', 90, 18, 'Y', 'admin', NOW()),
(902119, 1, 900002, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 19, 'Y', 'admin', NOW());

-- 总表：列标题与附件完全一致
UPDATE qxx_pro_report_template_column SET column_label = '卷筒上机重量（吨）' WHERE template_id = 900003 AND column_key = 'printInputTons';
UPDATE qxx_pro_report_template_column SET column_label = '入库数 制袋数差额' WHERE template_id = 900003 AND column_key = 'inboundDiff';
