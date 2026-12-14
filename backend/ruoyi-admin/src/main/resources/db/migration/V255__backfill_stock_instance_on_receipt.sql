-- ============================================================
-- V255: 外协收货补建实物实例 + 校正实例物料辅助数量
--
-- 背景：
--   强制逐件/自动单实例物料（纸张按卷、钢管按根、油墨按桶）收货时，
--   历史外协收货只写了主单位库存与流水，没有落实物实例，
--   导致库存页出现「主单位数量 1.0000 千克、辅助单位数量 0 卷、无实物件」。
--   本次修复代码已在外协收货时补建实例，此脚本回填存量数据：
--     1) 已开实例管理、有库存但一条实例都没有的库存桶，按当前库存量补 1 件；
--     2) 已开实例管理的库存桶，辅助数量统一刷成「在库实例数」。
--
-- 幂等：只对没有任何实例记录的库存桶补建，重复执行不会重复插入。
-- ============================================================

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

INSERT INTO qxx_wm_stock_instance
  (factory_id, instance_code, instance_type, item_id, item_code, item_name, specification,
   batch_id, batch_code, vendor_id, vendor_code, vendor_name,
   original_quantity, remaining_quantity, quantity_uom,
   warehouse_id, warehouse_code, warehouse_name, location_id, area_id,
   material_stock_id, status, create_by, create_time)
SELECT s.factory_id,
       CONCAT(LEFT(s.item_code, 45), '-BCK', s.material_stock_id),
       COALESCE(i.unit2, s.unit2),
       s.item_id, s.item_code, s.item_name, s.specification,
       s.batch_id, s.batch_code, s.vendor_id, s.vendor_code, s.vendor_name,
       s.quantity_onhand, s.quantity_onhand, s.unit_of_measure,
       s.warehouse_id, s.warehouse_code, s.warehouse_name, s.location_id, s.area_id,
       s.material_stock_id, 'IN_STOCK', 'migration', NOW()
  FROM qxx_wm_material_stock s
  JOIN qxx_md_item i ON i.item_id = s.item_id
  JOIN qxx_md_item_batch_config c ON c.item_id = s.item_id AND c.instance_flag IN ('1', '2')
 WHERE s.quantity_onhand > 0
   AND NOT EXISTS (
       SELECT 1 FROM qxx_wm_stock_instance x
        WHERE x.material_stock_id = s.material_stock_id
   );

UPDATE qxx_wm_material_stock s
  JOIN qxx_md_item_batch_config c ON c.item_id = s.item_id AND c.instance_flag IN ('1', '2')
   SET s.quantity_onhand2 = (
           SELECT COUNT(1) FROM qxx_wm_stock_instance x
            WHERE x.material_stock_id = s.material_stock_id
              AND x.remaining_quantity > 0
              AND x.status NOT IN ('CONSUMED', 'SCRAPPED')),
       s.quantity_available2 = (
           SELECT COUNT(1) FROM qxx_wm_stock_instance x
            WHERE x.material_stock_id = s.material_stock_id
              AND x.remaining_quantity > 0
              AND x.status NOT IN ('CONSUMED', 'SCRAPPED'))
 WHERE s.quantity_onhand > 0;
