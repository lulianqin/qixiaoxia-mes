-- =====================================================================
-- V243: 规格身份维度与“必填”解耦
--
-- 背景：
--   sku_dimension=1 只表示该属性参与 SKU 身份（进入指纹），
--   是否必须填写由 required 控制。纸张三个规格维度保持必填。
--
-- 字符集：utf8mb4
-- 日期：2026-12-07
-- =====================================================================

SET NAMES utf8mb4;

UPDATE qxx_md_item_type_attr ta
  JOIN qxx_md_item_type t ON t.item_type_id = ta.item_type_id
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
   SET ta.required = '1'
 WHERE t.item_type_code = 'RAW-PAPER'
   AND d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');
