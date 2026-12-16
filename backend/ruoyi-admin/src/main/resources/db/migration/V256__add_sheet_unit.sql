-- ============================================================
-- V256: 计量单位新增「张」（SHEET）
--
-- 背景：印刷/模切等工序按「张」计量，单位主数据缺少该单位，
--       导致录入物料/单据时无法选择。
-- 幂等：unit_code 全局唯一，已存在则跳过。
-- ============================================================

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

INSERT INTO qxx_md_unit_measure
  (factory_id, unit_code, unit_name, primary_unit, conversion_rate, enable_flag, remark,
   create_by, create_time)
SELECT 1, 'SHEET', '张', NULL, 1.000000, 'Y', '计数单位，用于印刷/模切等按张计量的物料',
       'migration', NOW()
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_unit_measure WHERE unit_code = 'SHEET');
