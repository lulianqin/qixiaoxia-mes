-- ============================================================
-- V248: 销售订单明细 - 材质/印刷/工艺 三字段拆分
--
-- 背景：ERP 采购单明细原「材质及工艺」是一个合并字段（Material），
--       MES 侧统一落在 printing_req 并展示为「材质及工艺」。
--       现拆成 材质 / 印刷 / 工艺 三列，字段名与 ERP 采购明细保持一致，
--       由 ERP 下发时按来源订单明细的三个字段分别赋值。
--
-- 含：
--   ① qxx_sal_order_line 新增 material / printing_mode / process_txt
--   ② 历史数据：合并值回填到 material，保证旧单据信息不丢失
--
-- 字符集：utf8mb4
-- 日期：2026-12-12
-- ============================================================

SET NAMES utf8mb4;

-- ① 三字段拆分（printing_req 保留，作为合并值与历史兼容列）
ALTER TABLE qxx_sal_order_line
    ADD COLUMN material      VARCHAR(200) DEFAULT NULL COMMENT '材质' AFTER product_size,
    ADD COLUMN printing_mode VARCHAR(200) DEFAULT NULL COMMENT '印刷' AFTER material,
    ADD COLUMN process_txt   VARCHAR(500) DEFAULT NULL COMMENT '工艺' AFTER printing_mode;

-- ② 历史合并值回填到材质列：旧 printing_req 存的是「材质；印刷；工艺」整合文本
UPDATE qxx_sal_order_line
   SET material = printing_req
 WHERE (material IS NULL OR material = '')
   AND printing_req IS NOT NULL
   AND printing_req <> '';
