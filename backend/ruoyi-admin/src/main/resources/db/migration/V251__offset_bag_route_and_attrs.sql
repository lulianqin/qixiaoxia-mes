-- ============================================================
-- V251: 新增胶印纸袋工艺路线 + 优惠纸袋生产属性配置
--
-- 背景：
--   ① 新增「胶印纸袋生产工艺路线」：原纸-辅料-印刷-覆膜-UV-烫金-模切-压痕-制袋-贴绳-包装-产品入库-销售出库
--      缺失工序补充到工序管理（重名不重复：「模切」复用已存在的 PRC-DIECUT 并恢复启用）
--   ② 卷筒路线生产属性：订单材质后新增「材料品牌」；「口部提袋」改名「口部提拔」并改为文本框
--   ③ 胶印路线生产属性：绳料规格/口部提拔/底板类型/口板类型/订单材质/材料品牌/材质克重/材料规格/订单张数
--      顺序按业务给定，可在路线「生产属性」页签上下移动调整
--
-- 字符集：utf8mb4
-- 日期：2026-12-12
-- ============================================================

SET NAMES utf8mb4;

-- ① 补充缺失工序（按编码判重，避免重复建档）
INSERT INTO qxx_pro_process (factory_id, process_code, process_name, order_num, biz_type, need_workstation, enable_flag, create_by, create_time)
SELECT 1, v.code, v.name, v.ord, 'NORMAL', '1', '1', 'migration', NOW()
  FROM (
      SELECT 'PRC-BAG-FM' AS code, '覆膜' AS name, 40 AS ord
      UNION ALL SELECT 'PRC-BAG-UV', 'UV', 50
      UNION ALL SELECT 'PRC-BAG-TJ', '烫金', 60
      UNION ALL SELECT 'PRC-BAG-YH', '压痕', 80
  ) v
 WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_process p WHERE p.process_code = v.code);

-- 「模切」已存在（PRC-DIECUT），恢复启用，不重复新增
UPDATE qxx_pro_process
   SET del_flag = '0', enable_flag = '1', need_workstation = '1'
 WHERE process_code = 'PRC-DIECUT';

-- ② 新增胶印纸袋工艺路线（按编码判重）
INSERT INTO qxx_pro_route (factory_id, route_code, route_name, route_desc, enable_flag, remark, create_by, create_time)
SELECT 1, 'ROUTE-OFFSET-BAG', '胶印纸袋生产工艺路线',
       '原纸-辅料-印刷-覆膜-UV-烫金-模切-压痕-制袋-贴绳-包装-产品入库-销售出库',
       '1', '', 'migration', NOW()
 WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_route r WHERE r.route_code = 'ROUTE-OFFSET-BAG');

-- ③ 胶印路线工序组成（顺序与工艺节点一致）
INSERT INTO qxx_pro_route_process
    (factory_id, route_id, process_id, process_code, process_name, order_num, link_type,
     key_flag, is_check, is_outsource, need_workstation, is_production_end,
     default_pre_time, default_suf_time, color_code, create_by, create_time)
SELECT r.factory_id, r.route_id, p.process_id, p.process_code, p.process_name, v.ord, 'SS',
       'N', 'N', v.outsource, v.ws, v.is_end, 0, 0, '#00AEF3', 'migration', NOW()
  FROM qxx_pro_route r
  JOIN (
      SELECT 'PRC-BAG-YL' AS code, 10 AS ord, '1' AS outsource, '0' AS ws, 'N' AS is_end
      UNION ALL SELECT 'PRC-BAG-FL', 20, '1', '0', 'N'
      UNION ALL SELECT 'PRC-BAG-YS', 30, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-FM', 40, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-UV', 50, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-TJ', 60, '0', '1', 'N'
      UNION ALL SELECT 'PRC-DIECUT', 70, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-YH', 80, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-ZD', 90, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-TS', 100, '0', '1', 'N'
      UNION ALL SELECT 'PRC-BAG-BZ', 110, '0', '1', 'Y'
      UNION ALL SELECT 'PRC-BAG-CPRK', 120, '0', '0', 'N'
      UNION ALL SELECT 'PRC-BAG-XSCK', 130, '0', '0', 'N'
  ) v ON 1 = 1
  JOIN qxx_pro_process p ON p.process_code = v.code
 WHERE r.route_code = 'ROUTE-OFFSET-BAG'
   AND NOT EXISTS (
       SELECT 1 FROM qxx_pro_route_process x
        WHERE x.route_id = r.route_id AND x.process_id = p.process_id
   );

-- ④ 新增生产属性字典（全局共享，factory_id=0）
INSERT INTO qxx_md_attr_def
    (factory_id, attr_code, attr_name, attr_type, attr_scope, widget_type, attr_unit, sort_order, enable_flag, create_by, create_time)
SELECT 0, v.code, v.name, v.attr_type, 'PRODUCTION', v.widget, v.unit, v.ord, '1', 'migration', NOW()
  FROM (
      SELECT 'MATERIAL_BRAND' AS code, '材料品牌' AS name, 'TEXT' AS attr_type, 'TEXT' AS widget, NULL AS unit, 160 AS ord
      UNION ALL SELECT 'BAG_MOUTH_BOARD_TYPE', '口板类型', 'TEXT', 'TEXT', NULL, 161
      UNION ALL SELECT 'MATERIAL_SPEC', '材料规格', 'TEXT', 'TEXT', NULL, 162
      UNION ALL SELECT 'ORDER_SHEET_COUNT', '订单张数', 'NUMBER', 'NUMBER', NULL, 163
  ) v
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_attr_def d WHERE d.attr_code = v.code);

-- ⑤ 「口部提袋」→「口部提拔」，控件改为文本框
UPDATE qxx_md_attr_def
   SET attr_name = '口部提拔', attr_type = 'TEXT', widget_type = 'TEXT', options_json = NULL
 WHERE attr_code = 'BAG_MOUTH_TYPE';

-- ⑥ 卷筒牛皮纸袋路线：生产属性重排（订单材质后插入材料品牌）
DELETE ra FROM qxx_pro_route_attr ra
  JOIN qxx_pro_route r ON r.route_id = ra.route_id
 WHERE r.route_name LIKE '卷筒牛皮纸袋生产工艺路线%';

INSERT INTO qxx_pro_route_attr (factory_id, route_id, attr_id, required, sort_order, enable_flag, create_by, create_time)
SELECT r.factory_id, r.route_id, d.attr_id, '0', v.sort_order, '1', 'migration', NOW()
  FROM qxx_pro_route r
  JOIN (
      SELECT 'BAG_ROPE_SPEC' AS code, 0 AS sort_order
      UNION ALL SELECT 'BAG_MOUTH_TYPE', 1
      UNION ALL SELECT 'BAG_BOTTOM_TYPE', 2
      UNION ALL SELECT 'ORDER_MATERIAL', 3
      UNION ALL SELECT 'MATERIAL_BRAND', 4
      UNION ALL SELECT 'MATERIAL_GRAM', 5
      UNION ALL SELECT 'ROLL_WIDTH', 6
      UNION ALL SELECT 'LOSS_RATE', 7
      UNION ALL SELECT 'ORDER_WEIGHT', 8
      UNION ALL SELECT 'PLATE_CIRCUMFERENCE', 9
  ) v ON 1 = 1
  JOIN qxx_md_attr_def d ON d.attr_code = v.code AND d.enable_flag = '1'
 WHERE r.route_name LIKE '卷筒牛皮纸袋生产工艺路线%';

-- ⑦ 胶印纸袋路线：生产属性按业务给定顺序
DELETE ra FROM qxx_pro_route_attr ra
  JOIN qxx_pro_route r ON r.route_id = ra.route_id
 WHERE r.route_code = 'ROUTE-OFFSET-BAG';

INSERT INTO qxx_pro_route_attr (factory_id, route_id, attr_id, required, sort_order, enable_flag, create_by, create_time)
SELECT r.factory_id, r.route_id, d.attr_id, '0', v.sort_order, '1', 'migration', NOW()
  FROM qxx_pro_route r
  JOIN (
      SELECT 'BAG_ROPE_SPEC' AS code, 0 AS sort_order
      UNION ALL SELECT 'BAG_MOUTH_TYPE', 1
      UNION ALL SELECT 'BAG_BOTTOM_TYPE', 2
      UNION ALL SELECT 'BAG_MOUTH_BOARD_TYPE', 3
      UNION ALL SELECT 'ORDER_MATERIAL', 4
      UNION ALL SELECT 'MATERIAL_BRAND', 5
      UNION ALL SELECT 'MATERIAL_GRAM', 6
      UNION ALL SELECT 'MATERIAL_SPEC', 7
      UNION ALL SELECT 'ORDER_SHEET_COUNT', 8
  ) v ON 1 = 1
  JOIN qxx_md_attr_def d ON d.attr_code = v.code AND d.enable_flag = '1'
 WHERE r.route_code = 'ROUTE-OFFSET-BAG';
