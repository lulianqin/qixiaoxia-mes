-- =====================================================================
-- V247: 修正分类层级、恢复纸张原属性、清理本次新增的冗余扩展属性
--
-- 处理内容：
--   1) 提手、胶带/缠绕膜 归到「原料」下，并改为 RAW-* 编码；
--   2) 删除重复的「无纺布/帆布辅料」及其子分类、SPU；
--   3) 恢复纸张(RAW-PAPER)原有的 门幅/克重/来源品牌 扩展属性；
--   4) 删除 V245 新增的全部扩展属性及其分类绑定/选项；
--   5) 删除 V245 在纸张子分类上对原有纸张属性的重复绑定，改为从 RAW-PAPER 继承。
--
-- 保留：
--   - 卷筒原料(RAW-PAPER-ROLL)的门幅/克重/来源品牌/纸张等级及选项；
--   - V245 导入的分类、供应商、SPU（除重复的无纺布/帆布辅料）；
--   - 原有 MATERIAL_GRAM 等历史属性，不属于本次新增，未删除。
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 删除重复的「无纺布/帆布辅料」分类、子分类及 SPU
-- ---------------------------------------------------------------------
DELETE c
  FROM qxx_md_item c
  JOIN qxx_md_item p ON p.item_id = c.parent_id
  JOIN qxx_md_item_type t ON t.item_type_id = p.item_type_id
 WHERE t.item_type_code IN ('AUX-NONWOVEN', 'AUX-NONWOVEN-WFB', 'AUX-NONWOVEN-FBD');

DELETE i
  FROM qxx_md_item i
  JOIN qxx_md_item_type t ON t.item_type_id = i.item_type_id
 WHERE t.item_type_code IN ('AUX-NONWOVEN', 'AUX-NONWOVEN-WFB', 'AUX-NONWOVEN-FBD');

DELETE ta
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_item_type t ON t.item_type_id = ta.item_type_id
 WHERE t.item_type_code IN ('AUX-NONWOVEN', 'AUX-NONWOVEN-WFB', 'AUX-NONWOVEN-FBD');

DELETE o
  FROM qxx_md_item_spec_option o
  JOIN qxx_md_item_type t ON t.item_type_id = o.item_type_id
 WHERE t.item_type_code IN ('AUX-NONWOVEN', 'AUX-NONWOVEN-WFB', 'AUX-NONWOVEN-FBD');

DELETE FROM qxx_md_item_type
 WHERE item_type_code IN ('AUX-NONWOVEN-WFB', 'AUX-NONWOVEN-FBD', 'AUX-NONWOVEN');

-- ---------------------------------------------------------------------
-- 2. 提手、胶带/缠绕膜 归到「原料」下，并改为 RAW-* 编码
-- ---------------------------------------------------------------------
UPDATE qxx_md_item_type h
  JOIN qxx_md_item_type p ON p.item_type_code = 'RAW'
   SET h.item_type_code = 'RAW-HANDLE', h.parent_type_id = p.item_type_id, h.order_num = 50
 WHERE h.item_type_code = 'AUX-HANDLE';

UPDATE qxx_md_item_type
   SET item_type_code = REPLACE(item_type_code, 'AUX-HANDLE-', 'RAW-HANDLE-')
 WHERE item_type_code LIKE 'AUX-HANDLE-%';

UPDATE qxx_md_item_type h
  JOIN qxx_md_item_type p ON p.item_type_code = 'RAW'
   SET h.item_type_code = 'RAW-TAPE', h.parent_type_id = p.item_type_id, h.order_num = 60
 WHERE h.item_type_code = 'AUX-TAPE';

UPDATE qxx_md_item_type
   SET item_type_code = REPLACE(item_type_code, 'AUX-TAPE-', 'RAW-TAPE-')
 WHERE item_type_code LIKE 'AUX-TAPE-%';

UPDATE qxx_md_item i
  JOIN qxx_md_item_type t ON t.item_type_id = i.item_type_id
   SET i.item_type_code = t.item_type_code
 WHERE t.item_type_code LIKE 'RAW-HANDLE%' OR t.item_type_code LIKE 'RAW-TAPE%';

-- ---------------------------------------------------------------------
-- 3. 删除 V245 新增的扩展属性及其所有绑定/选项
--    注意：MATERIAL_GRAM 等历史属性不在列表内，保留。
-- ---------------------------------------------------------------------
DELETE ta
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
 WHERE d.attr_code IN (
   'FABRIC_NAME', 'FABRIC_WEIGHT', 'FABRIC_THICKNESS', 'FABRIC_WIDTH',
   'AUX_NONWOVEN_WEIGHT', 'AUX_NONWOVEN_WIDTH',
   'HANDLE_MATERIAL', 'HANDLE_SHAPE', 'HANDLE_COLOR', 'HANDLE_DIAMETER', 'HANDLE_WEIGHT',
   'GRAY_THICKNESS',
   'GLUE_NAME', 'GLUE_MODEL', 'GLUE_UNIT', 'GLUE_WEIGHT',
   'INK_NAME', 'INK_UNIT', 'INK_WEIGHT',
   'BOX_NAME', 'BOX_MODEL', 'BOX_STANDARD', 'BOX_MARK', 'BOX_SIZE',
   'TAPE_MODEL', 'TAPE_UNIT',
   'BAG_MODEL', 'BAG_SIZE', 'BAG_REQ'
 );

DELETE o
  FROM qxx_md_item_spec_option o
  JOIN qxx_md_attr_def d ON d.attr_id = o.attr_id
 WHERE d.attr_code IN (
   'FABRIC_NAME', 'FABRIC_WEIGHT', 'FABRIC_THICKNESS', 'FABRIC_WIDTH',
   'AUX_NONWOVEN_WEIGHT', 'AUX_NONWOVEN_WIDTH',
   'HANDLE_MATERIAL', 'HANDLE_SHAPE', 'HANDLE_COLOR', 'HANDLE_DIAMETER', 'HANDLE_WEIGHT',
   'GRAY_THICKNESS',
   'GLUE_NAME', 'GLUE_MODEL', 'GLUE_UNIT', 'GLUE_WEIGHT',
   'INK_NAME', 'INK_UNIT', 'INK_WEIGHT',
   'BOX_NAME', 'BOX_MODEL', 'BOX_STANDARD', 'BOX_MARK', 'BOX_SIZE',
   'TAPE_MODEL', 'TAPE_UNIT',
   'BAG_MODEL', 'BAG_SIZE', 'BAG_REQ'
 );

DELETE FROM qxx_md_attr_def
 WHERE attr_code IN (
   'FABRIC_NAME', 'FABRIC_WEIGHT', 'FABRIC_THICKNESS', 'FABRIC_WIDTH',
   'AUX_NONWOVEN_WEIGHT', 'AUX_NONWOVEN_WIDTH',
   'HANDLE_MATERIAL', 'HANDLE_SHAPE', 'HANDLE_COLOR', 'HANDLE_DIAMETER', 'HANDLE_WEIGHT',
   'GRAY_THICKNESS',
   'GLUE_NAME', 'GLUE_MODEL', 'GLUE_UNIT', 'GLUE_WEIGHT',
   'INK_NAME', 'INK_UNIT', 'INK_WEIGHT',
   'BOX_NAME', 'BOX_MODEL', 'BOX_STANDARD', 'BOX_MARK', 'BOX_SIZE',
   'TAPE_MODEL', 'TAPE_UNIT',
   'BAG_MODEL', 'BAG_SIZE', 'BAG_REQ'
 );

-- ---------------------------------------------------------------------
-- 4. 纸张子分类去掉对原有纸张属性的重复绑定，统一改为继承 RAW-PAPER
-- ---------------------------------------------------------------------
DELETE ta
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_item_type t ON t.item_type_id = ta.item_type_id
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
 WHERE t.item_type_code IN ('RAW-PAPER-EDGE', 'RAW-PAPER-SHEET', 'RAW-PAPER-GRAY')
   AND d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');

DELETE o
  FROM qxx_md_item_spec_option o
  JOIN qxx_md_item_type t ON t.item_type_id = o.item_type_id
  JOIN qxx_md_attr_def d ON d.attr_id = o.attr_id
 WHERE t.item_type_code IN ('RAW-PAPER-EDGE', 'RAW-PAPER-SHEET', 'RAW-PAPER-GRAY')
   AND d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');

-- ---------------------------------------------------------------------
-- 5. 恢复纸张(RAW-PAPER)原有扩展属性：门幅/克重/来源品牌
-- ---------------------------------------------------------------------
INSERT INTO qxx_md_item_type_attr
    (factory_id, item_type_id, attr_id, required, sku_dimension, sort_order, enable_flag, create_by, create_time)
SELECT t.factory_id, t.item_type_id, d.attr_id, v.required, '1', v.sort_order, '1', 'flyway', NOW()
  FROM qxx_md_item_type t
  JOIN (
        SELECT 'PAPER_WIDTH' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL SELECT 'PAPER_WEIGHT', '1', 2
        UNION ALL SELECT 'PAPER_SOURCE', '1', 3
       ) v
  JOIN qxx_md_attr_def d ON d.attr_code = v.attr_code
 WHERE t.item_type_code = 'RAW-PAPER'
   AND NOT EXISTS (SELECT 1 FROM qxx_md_item_type_attr x
                    WHERE x.factory_id = t.factory_id AND x.item_type_id = t.item_type_id AND x.attr_id = d.attr_id);

-- ---------------------------------------------------------------------
-- 6. 把卷筒原纸的规格选项复制到 RAW-PAPER，供纸张子分类继承
-- ---------------------------------------------------------------------
INSERT IGNORE INTO qxx_md_item_spec_option
    (factory_id, item_type_id, attr_id, option_value, sort_order, enable_flag, create_by, create_time)
SELECT o.factory_id, t_raw.item_type_id, o.attr_id, o.option_value, o.sort_order, '1', 'flyway', NOW()
  FROM qxx_md_item_spec_option o
  JOIN qxx_md_item_type t_roll ON t_roll.item_type_id = o.item_type_id
       AND t_roll.item_type_code = 'RAW-PAPER-ROLL'
  JOIN qxx_md_item_type t_raw ON t_raw.item_type_code = 'RAW-PAPER'
  JOIN qxx_md_attr_def d ON d.attr_id = o.attr_id
 WHERE d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');
