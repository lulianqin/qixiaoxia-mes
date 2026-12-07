-- =====================================================================
-- V245: 其余 11 张物料 sheet 的主数据种子（供应商/分类/规格选项/SPU）
--
-- 说明：
--   1) 各 sheet 仍按“选项清单”导入，不预生成 SKU；SKU 按需生成。
--   2) 类别=物料分类；其余列按规格维度处理。
--   3) 供应商统一进 qxx_md_vendor；已存在的短名供应商会被复用。
--   4) Flyway 裸 JDBC，所有 INSERT 显式写 factory_id。
-- =====================================================================

SET NAMES utf8mb4;

-- 1. 供应商（其余 sheet，去重后导入）
INSERT IGNORE INTO qxx_md_vendor
    (factory_id, vendor_code, vendor_name, vendor_type, coop_status, enable_flag, create_by, create_time)
SELECT 1, v.vendor_code, v.vendor_name, 'MATERIAL', 'ACTIVE', '1', 'flyway', NOW()
  FROM (
        SELECT 'VEN-MD-001' AS vendor_code, '温州华百年纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-002' AS vendor_code, '浙江德欣纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-003' AS vendor_code, '上海井卿纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-004' AS vendor_code, '无锡市君茹贸易有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-005' AS vendor_code, '浙江赐方纸业有限公司（原以勒纸业）' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-006' AS vendor_code, '温州溢洋纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-007' AS vendor_code, '浙江美森纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-008' AS vendor_code, '龙港市正信纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-009' AS vendor_code, '龙港市宏利纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-010' AS vendor_code, '苍南县隆鳌纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-011' AS vendor_code, '龙港恒初纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-012' AS vendor_code, '龙港卉丰牛皮纸业' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-013' AS vendor_code, '温州正凯纸业有限责任公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-014' AS vendor_code, '温州绚彩科技有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-015' AS vendor_code, '浙江明鑫纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-016' AS vendor_code, '上海英恒纸业' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-017' AS vendor_code, '一树纸业' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-018' AS vendor_code, '中彩无纺布' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-019' AS vendor_code, '帆布材料' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-020' AS vendor_code, '温州元盈纸制品有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-021' AS vendor_code, '平阳萍萍织带有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-022' AS vendor_code, '绍本织带' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-023' AS vendor_code, '秋华织带' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-024' AS vendor_code, '广州市弘翔织带有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-025' AS vendor_code, '金田' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-026' AS vendor_code, '浙江曼殊沙华科技发展有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-027' AS vendor_code, '大连嘉实建材粘合剂有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-028' AS vendor_code, '昌德胶业' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-029' AS vendor_code, '固特（湖北省）新材料有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-030' AS vendor_code, '浙江征庆印刷科技有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-031' AS vendor_code, '温州东诚包装有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-032' AS vendor_code, '温州市铭途包装有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-033' AS vendor_code, '温州博浩柔印器材公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-034' AS vendor_code, '义乌鑫茂有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-MD-035' AS vendor_code, '义乌鑫卉有限公司' AS vendor_name
       ) v
 WHERE NOT EXISTS (
       SELECT 1 FROM qxx_md_vendor x
        WHERE x.factory_id = 1
          AND (x.vendor_name = v.vendor_name OR v.vendor_name LIKE CONCAT('%', x.vendor_name, '%'))
 );

-- 2.一级 分类
INSERT INTO qxx_md_item_type
    (factory_id, item_type_code, item_type_name, parent_type_id, item_or_product, order_num, enable_flag, create_by, create_time)
SELECT p.factory_id, v.item_type_code, v.item_type_name, p.item_type_id, v.item_or_product, v.order_num, '1', 'flyway', NOW()
  FROM (
        SELECT 'RAW-PAPER-EDGE' AS item_type_code, '纸边' AS item_type_name, 'RAW-PAPER' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS item_type_code, '平张原纸' AS item_type_name, 'RAW-PAPER' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS item_type_code, '无纺布/帆布' AS item_type_name, 'RAW' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS item_type_code, '无纺布/帆布辅料' AS item_type_name, 'AUXILIARY' AS parent_code, 'AUXILIARY' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'AUX-HANDLE' AS item_type_code, '提手' AS item_type_name, 'AUXILIARY' AS parent_code, 'AUXILIARY' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS item_type_code, '灰板' AS item_type_name, 'RAW-PAPER' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'AUX-TAPE' AS item_type_code, '胶带/缠绕膜' AS item_type_name, 'AUXILIARY' AS parent_code, 'AUXILIARY' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'PACK-BAG' AS item_type_code, 'OPP袋/箱底袋' AS item_type_name, 'PACK' AS parent_code, 'PACK' AS item_or_product, 10 AS order_num
       ) v
  JOIN qxx_md_item_type p ON p.item_type_code = v.parent_code
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_item_type x WHERE x.factory_id = p.factory_id AND x.item_type_code = v.item_type_code);

-- 2.二级 分类
INSERT INTO qxx_md_item_type
    (factory_id, item_type_code, item_type_name, parent_type_id, item_or_product, order_num, enable_flag, create_by, create_time)
SELECT p.factory_id, v.item_type_code, v.item_type_name, p.item_type_id, v.item_or_product, v.order_num, '1', 'flyway', NOW()
  FROM (
        SELECT 'RAW-PAPER-EDGE-HNP' AS item_type_code, '黄牛皮' AS item_type_name, 'RAW-PAPER-EDGE' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-EDGE-BNP' AS item_type_code, '白牛皮' AS item_type_name, 'RAW-PAPER-EDGE' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-EDGE-XBZ' AS item_type_code, '箱板纸' AS item_type_name, 'RAW-PAPER-EDGE' AS parent_code, 'RAW' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-SJZ' AS item_type_code, '双胶纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-HZB' AS item_type_code, '灰板纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-TZZ' AS item_type_code, '特种纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-BKZ' AS item_type_code, '白卡纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 40 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-TBZ' AS item_type_code, '铜版纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 50 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-BNPZ' AS item_type_code, '白牛皮纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 60 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-HNPZ' AS item_type_code, '黄牛皮纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 70 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-HDDBBZ' AS item_type_code, '灰底白板纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 80 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-SHEET-BDBBZ' AS item_type_code, '白底白板纸' AS item_type_name, 'RAW-PAPER-SHEET' AS parent_code, 'RAW' AS item_or_product, 90 AS order_num
        UNION ALL
        SELECT 'RAW-NONWOVEN-WFB' AS item_type_code, '无纺布' AS item_type_name, 'RAW-NONWOVEN' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-NONWOVEN-FB' AS item_type_code, '帆布' AS item_type_name, 'RAW-NONWOVEN' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'AUX-NONWOVEN-WFB' AS item_type_code, '无纺布' AS item_type_name, 'AUX-NONWOVEN' AS parent_code, 'AUXILIARY' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'AUX-NONWOVEN-FBD' AS item_type_code, '帆布袋' AS item_type_name, 'AUX-NONWOVEN' AS parent_code, 'AUXILIARY' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-GRAY-SG' AS item_type_code, '双灰' AS item_type_name, 'RAW-PAPER-GRAY' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-GRAY-DB' AS item_type_code, '单白' AS item_type_name, 'RAW-PAPER-GRAY' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-GRAY-DH' AS item_type_code, '单黑' AS item_type_name, 'RAW-PAPER-GRAY' AS parent_code, 'RAW' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'RAW-PAPER-GRAY-GG' AS item_type_code, '高光双灰' AS item_type_name, 'RAW-PAPER-GRAY' AS parent_code, 'RAW' AS item_or_product, 40 AS order_num
        UNION ALL
        SELECT 'RAW-GLUE-EDGE' AS item_type_code, '边胶' AS item_type_name, 'RAW-GLUE' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-GLUE-HOT' AS item_type_code, '热熔胶' AS item_type_name, 'RAW-GLUE' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-GLUE-EMUL' AS item_type_code, '机制乳白胶' AS item_type_name, 'RAW-GLUE' AS parent_code, 'RAW' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'RAW-INK-ADD' AS item_type_code, '助剂' AS item_type_name, 'RAW-INK' AS parent_code, 'RAW' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'RAW-INK-PASTE' AS item_type_code, '色浆' AS item_type_name, 'RAW-INK' AS parent_code, 'RAW' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'RAW-INK-WATER' AS item_type_code, '常规水墨' AS item_type_name, 'RAW-INK' AS parent_code, 'RAW' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'AUX-TAPE-TAPE' AS item_type_code, '胶带' AS item_type_name, 'AUX-TAPE' AS parent_code, 'AUXILIARY' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'AUX-TAPE-DOUBLE' AS item_type_code, '双面胶' AS item_type_name, 'AUX-TAPE' AS parent_code, 'AUXILIARY' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'AUX-TAPE-WRAP' AS item_type_code, '缠绕膜' AS item_type_name, 'AUX-TAPE' AS parent_code, 'AUXILIARY' AS item_or_product, 30 AS order_num
        UNION ALL
        SELECT 'PACK-BAG-OPP' AS item_type_code, 'opp自封袋' AS item_type_name, 'PACK-BAG' AS parent_code, 'PACK' AS item_or_product, 10 AS order_num
        UNION ALL
        SELECT 'PACK-BAG-BOTTOM' AS item_type_code, '箱底袋' AS item_type_name, 'PACK-BAG' AS parent_code, 'PACK' AS item_or_product, 20 AS order_num
        UNION ALL
        SELECT 'PACK-BAG-POF' AS item_type_code, 'POF收缩膜' AS item_type_name, 'PACK-BAG' AS parent_code, 'PACK' AS item_or_product, 30 AS order_num
       ) v
  JOIN qxx_md_item_type p ON p.item_type_code = v.parent_code
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_item_type x WHERE x.factory_id = p.factory_id AND x.item_type_code = v.item_type_code);

-- 3. 新增规格属性字典
INSERT INTO qxx_md_attr_def
    (factory_id, attr_code, attr_name, attr_type, attr_scope, widget_type, attr_unit, options_json, sort_order, enable_flag, remark, create_by, create_time)
SELECT 0, v.attr_code, v.attr_name, 'SELECT', 'PRODUCT', 'SELECT', v.attr_unit, NULL, v.sort_order, '1', v.attr_name, 'flyway', NOW()
  FROM (
        SELECT 'FABRIC_NAME' AS attr_code, '材料名称' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'FABRIC_WEIGHT' AS attr_code, '材料克重' AS attr_name, 'g' AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'FABRIC_THICKNESS' AS attr_code, '材料厚度' AS attr_name, '安' AS attr_unit, 30 AS sort_order
        UNION ALL
        SELECT 'FABRIC_WIDTH' AS attr_code, '门幅' AS attr_name, 'mm' AS attr_unit, 40 AS sort_order
        UNION ALL
        SELECT 'AUX_NONWOVEN_WEIGHT' AS attr_code, '克重g/安' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'AUX_NONWOVEN_WIDTH' AS attr_code, '门幅' AS attr_name, 'mm' AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'HANDLE_MATERIAL' AS attr_code, '材质' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'HANDLE_SHAPE' AS attr_code, '形状规格' AS attr_name, NULL AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'HANDLE_COLOR' AS attr_code, '颜色' AS attr_name, NULL AS attr_unit, 30 AS sort_order
        UNION ALL
        SELECT 'HANDLE_DIAMETER' AS attr_code, '提手直径/宽度' AS attr_name, 'cm' AS attr_unit, 40 AS sort_order
        UNION ALL
        SELECT 'HANDLE_WEIGHT' AS attr_code, '提手克重' AS attr_name, 'g' AS attr_unit, 50 AS sort_order
        UNION ALL
        SELECT 'GRAY_THICKNESS' AS attr_code, '厚度' AS attr_name, 'mm' AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'GLUE_NAME' AS attr_code, '产品名称' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'GLUE_MODEL' AS attr_code, '型号' AS attr_name, NULL AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'GLUE_UNIT' AS attr_code, '规格单位' AS attr_name, NULL AS attr_unit, 30 AS sort_order
        UNION ALL
        SELECT 'GLUE_WEIGHT' AS attr_code, '重量' AS attr_name, 'kg' AS attr_unit, 40 AS sort_order
        UNION ALL
        SELECT 'INK_NAME' AS attr_code, '产品名称' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'INK_UNIT' AS attr_code, '规格单位' AS attr_name, NULL AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'INK_WEIGHT' AS attr_code, '重量' AS attr_name, 'kg' AS attr_unit, 30 AS sort_order
        UNION ALL
        SELECT 'BOX_NAME' AS attr_code, '产品名称' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'BOX_MODEL' AS attr_code, '型号' AS attr_name, NULL AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'BOX_STANDARD' AS attr_code, '标准' AS attr_name, NULL AS attr_unit, 30 AS sort_order
        UNION ALL
        SELECT 'BOX_MARK' AS attr_code, '箱唛' AS attr_name, NULL AS attr_unit, 40 AS sort_order
        UNION ALL
        SELECT 'BOX_SIZE' AS attr_code, '尺寸' AS attr_name, 'mm' AS attr_unit, 50 AS sort_order
        UNION ALL
        SELECT 'TAPE_MODEL' AS attr_code, '产品型号' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'TAPE_UNIT' AS attr_code, '单位' AS attr_name, NULL AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'BAG_MODEL' AS attr_code, '产品型号' AS attr_name, NULL AS attr_unit, 10 AS sort_order
        UNION ALL
        SELECT 'BAG_SIZE' AS attr_code, '尺寸' AS attr_name, 'cm' AS attr_unit, 20 AS sort_order
        UNION ALL
        SELECT 'BAG_REQ' AS attr_code, '产品要求' AS attr_name, NULL AS attr_unit, 30 AS sort_order
       ) v
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_attr_def x WHERE x.attr_code = v.attr_code);

-- 4. 分类-规格绑定（全部参与 SKU 身份）
INSERT INTO qxx_md_item_type_attr
    (factory_id, item_type_id, attr_id, required, sku_dimension, sort_order, enable_flag, create_by, create_time)
SELECT t.factory_id, t.item_type_id, d.attr_id, v.required, '1', v.sort_order, '1', 'flyway', NOW()
  FROM (
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WIDTH' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_NAME' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WEIGHT' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '0' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WIDTH' AS attr_code, '1' AS required, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WEIGHT' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WIDTH' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_SHAPE' AS attr_code, '0' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_COLOR' AS attr_code, '0' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '0' AS required, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_WEIGHT' AS attr_code, '0' AS required, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '1' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_NAME' AS attr_code, '0' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_MODEL' AS attr_code, '0' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_UNIT' AS attr_code, '1' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_WEIGHT' AS attr_code, '0' AS required, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_UNIT' AS attr_code, '0' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_WEIGHT' AS attr_code, '0' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_MODEL' AS attr_code, '0' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_STANDARD' AS attr_code, '0' AS required, 3 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_MARK' AS attr_code, '0' AS required, 4 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '1' AS required, 5 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_MODEL' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_UNIT' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_MODEL' AS attr_code, '0' AS required, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '1' AS required, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_REQ' AS attr_code, '0' AS required, 3 AS sort_order
       ) v
  JOIN qxx_md_item_type t ON t.item_type_code = v.category_code
  JOIN qxx_md_attr_def d ON d.attr_code = v.attr_code
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_item_type_attr x
                    WHERE x.factory_id = t.factory_id AND x.item_type_id = t.item_type_id AND x.attr_id = d.attr_id);

-- 5. 规格选项
INSERT IGNORE INTO qxx_md_item_spec_option
    (factory_id, item_type_id, attr_id, option_value, sort_order, enable_flag, create_by, create_time)
SELECT t.factory_id, t.item_type_id, d.attr_id, v.option_value, v.sort_order, '1', 'flyway', NOW()
  FROM (
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '90' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '97' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '100' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '110' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '115' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '117' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '120' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '125' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '127' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WEIGHT' AS attr_code, '150' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WIDTH' AS attr_code, '45' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WIDTH' AS attr_code, '80' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WIDTH' AS attr_code, '86' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-EDGE' AS category_code, 'PAPER_WIDTH' AS attr_code, '90' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '博汇' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '晨鸣' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '亚浆' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '联盛' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '金田' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '金东丹顶鹤' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '金东长鹤' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '仙鹤' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '云轩' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, 'TC箱板' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '白挂面' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '联盛箱板纸' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '理文箱板纸' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '惠好' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '优质牛卡' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, '精牛' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_SOURCE' AS attr_code, 'GP' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '80' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '100' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '110' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '120' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '130' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '140' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '150' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '160' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '180' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '200' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '210' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '230' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '250' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '300' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '350' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '400' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1150' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-SHEET' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1500' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_NAME' AS attr_code, '无纺布' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_NAME' AS attr_code, '涤棉' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_NAME' AS attr_code, '纯棉' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WEIGHT' AS attr_code, '70' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WEIGHT' AS attr_code, '80' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WEIGHT' AS attr_code, '90' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WEIGHT' AS attr_code, '100' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '8' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '10' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '12' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '14' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_THICKNESS' AS attr_code, '16' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WIDTH' AS attr_code, '150' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-NONWOVEN' AS category_code, 'FABRIC_WIDTH' AS attr_code, '160' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WEIGHT' AS attr_code, '70g' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WEIGHT' AS attr_code, '12安' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WIDTH' AS attr_code, '25' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WIDTH' AS attr_code, '60' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-NONWOVEN' AS category_code, 'AUX_NONWOVEN_WIDTH' AS attr_code, '150' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '纸绳' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '三股绳' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '涤棉绳' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '纯棉绳' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, 'PP绳' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '人字带涤棉绳' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '丝带' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '螺纹带' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '涤棉手提' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_MATERIAL' AS attr_code, '无纺布手提' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_SHAPE' AS attr_code, '圆' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_SHAPE' AS attr_code, '扁' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_COLOR' AS attr_code, '黄色' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_COLOR' AS attr_code, '白色' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_COLOR' AS attr_code, '彩色' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_COLOR' AS attr_code, '黑色' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '0.2' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '0.3' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '0.35' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '0.5' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '1.2' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '1.5' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '2' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '2.5' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_DIAMETER' AS attr_code, '3' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'AUX-HANDLE' AS category_code, 'HANDLE_WEIGHT' AS attr_code, '70' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '600' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '900' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1200' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1500' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WEIGHT' AS attr_code, '1800' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '1' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '1.5' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '2' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '2.5' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'GRAY_THICKNESS' AS attr_code, '3' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '662' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '711' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '752' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '787' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '800' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '860' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '889' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '950' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '1028' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '1092' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'RAW-PAPER-GRAY' AS category_code, 'PAPER_WIDTH' AS attr_code, '1194' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_NAME' AS attr_code, 'VAE' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_NAME' AS attr_code, '扁绳专用热熔胶' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_NAME' AS attr_code, '普通热熔胶' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_MODEL' AS attr_code, '806H（含内衬袋）' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_MODEL' AS attr_code, '725' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_MODEL' AS attr_code, '5129' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_MODEL' AS attr_code, '6115' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_UNIT' AS attr_code, '桶' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_UNIT' AS attr_code, '袋' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_WEIGHT' AS attr_code, '25' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_WEIGHT' AS attr_code, '30' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-GLUE' AS category_code, 'GLUE_WEIGHT' AS attr_code, '50' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '白墨' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '特黑色' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '原红' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '原黄' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '原蓝' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '中红' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '橘黄' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '浅紫' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '深紫' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '玫红' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '浅绿' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '特白' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '普通耐磨光油' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '特高白浆' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '绿浆' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '大红浆' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '金红浆' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '黄浆' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '中红浆' AS option_value, 19 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '洋红浆' AS option_value, 20 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '稳定剂' AS option_value, 21 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '消泡剂' AS option_value, 22 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '冲淡剂' AS option_value, 23 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_NAME' AS attr_code, '流平剂' AS option_value, 24 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_UNIT' AS attr_code, '桶' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'RAW-INK' AS category_code, 'INK_WEIGHT' AS attr_code, '20' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, 'A箱' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, 'B箱' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, 'C箱' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, 'D箱' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '4号打包袋' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '6号打包袋' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '7号打包袋' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '9号打包袋' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '10号打包袋' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '12号打包袋' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '14号打包袋' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '16号打包袋' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '单杯袋-黄牛' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0519箱板纸款' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A1006' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A1019箱板纸款' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0526' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0805' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A1026' AS option_value, 19 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0819箱板纸款' AS option_value, 20 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A1191219箱板纸款' AS option_value, 21 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0796白牛皮款' AS option_value, 22 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0806' AS option_value, 23 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0827' AS option_value, 24 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0813' AS option_value, 25 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_NAME' AS attr_code, '2A0513' AS option_value, 26 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_MODEL' AS attr_code, '五层无钉加强纸箱' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_STANDARD' AS attr_code, '外贸标准' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_MARK' AS attr_code, '印箱唛' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_MARK' AS attr_code, '空白箱' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '330*330*320' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '330*330*360' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '425*320*550' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '435*325*310' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '435*435*535' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '450*390*320' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '450*390*410' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '480*400*350' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '490*400*320' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '500*405*330' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '515*375*320' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '530*460*560' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '540*350*360' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '540*450*260' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '540*450*270' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '550*380*410' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '590*400*300' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '650*320*330' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '660*320*580' AS option_value, 19 AS sort_order
        UNION ALL
        SELECT 'PACK-BOX' AS category_code, 'BOX_SIZE' AS attr_code, '660*375*435' AS option_value, 20 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_MODEL' AS attr_code, '黄色胶带' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_MODEL' AS attr_code, '红色胶带' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_MODEL' AS attr_code, '透明胶带' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_MODEL' AS attr_code, '贴版双面胶' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_UNIT' AS attr_code, '卷' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'AUX-TAPE' AS category_code, 'TAPE_UNIT' AS attr_code, '个' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_MODEL' AS attr_code, '双层5丝' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_MODEL' AS attr_code, '双层8丝' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '21*32+4' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '22.5*42+4' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '28*36+4' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '14*41.5+4' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '29*38+4' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '15*41.5+4' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '19.5*41+4' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '16*41.5+4' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '90*100' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '100*120' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '120*120' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '60*40' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '69*46' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '76*55' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_SIZE' AS attr_code, '29.5*43+4' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_REQ' AS attr_code, '打孔' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PACK-BAG' AS category_code, 'BAG_REQ' AS attr_code, '打2孔' AS option_value, 2 AS sort_order
       ) v
  JOIN qxx_md_item_type t ON t.item_type_code = v.category_code
  JOIN qxx_md_attr_def d ON d.attr_code = v.attr_code;

-- 6. SPU（每个叶子分类一个，不预生成 SKU）
INSERT INTO qxx_md_item
    (factory_id, item_code, item_name, unit_of_measure, unit_name, item_type_id, item_type_code, item_type_name,
     parent_id, enable_flag, batch_flag, create_by, create_time)
SELECT t.factory_id, v.item_code, v.item_name, v.unit_of_measure, v.unit_name, t.item_type_id, t.item_type_code, t.item_type_name,
       0, '1', '1', 'flyway', NOW()
  FROM (
        SELECT 'SPU-EDGE-HNP' AS item_code, '纸边-黄牛皮' AS item_name, 'RAW-PAPER-EDGE-HNP' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-EDGE-BNP' AS item_code, '纸边-白牛皮' AS item_name, 'RAW-PAPER-EDGE-BNP' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-EDGE-XBZ' AS item_code, '纸边-箱板纸' AS item_name, 'RAW-PAPER-EDGE-XBZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-SJZ' AS item_code, '平张原纸-双胶纸' AS item_name, 'RAW-PAPER-SHEET-SJZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-HZB' AS item_code, '平张原纸-灰板纸' AS item_name, 'RAW-PAPER-SHEET-HZB' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-TZZ' AS item_code, '平张原纸-特种纸' AS item_name, 'RAW-PAPER-SHEET-TZZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-BKZ' AS item_code, '平张原纸-白卡纸' AS item_name, 'RAW-PAPER-SHEET-BKZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-TBZ' AS item_code, '平张原纸-铜版纸' AS item_name, 'RAW-PAPER-SHEET-TBZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-BNPZ' AS item_code, '平张原纸-白牛皮纸' AS item_name, 'RAW-PAPER-SHEET-BNPZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-HNPZ' AS item_code, '平张原纸-黄牛皮纸' AS item_name, 'RAW-PAPER-SHEET-HNPZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-HDDBBZ' AS item_code, '平张原纸-灰底白板纸' AS item_name, 'RAW-PAPER-SHEET-HDDBBZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-SHEET-BDBBZ' AS item_code, '平张原纸-白底白板纸' AS item_name, 'RAW-PAPER-SHEET-BDBBZ' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-NW-WFB' AS item_code, '无纺布/帆布-无纺布' AS item_name, 'RAW-NONWOVEN-WFB' AS category_code, 'M' AS unit_of_measure, '米' AS unit_name
        UNION ALL
        SELECT 'SPU-NW-FB' AS item_code, '无纺布/帆布-帆布' AS item_name, 'RAW-NONWOVEN-FB' AS category_code, 'M' AS unit_of_measure, '米' AS unit_name
        UNION ALL
        SELECT 'SPU-NWA-WFB' AS item_code, '无纺布/帆布辅料-无纺布' AS item_name, 'AUX-NONWOVEN-WFB' AS category_code, 'M' AS unit_of_measure, '米' AS unit_name
        UNION ALL
        SELECT 'SPU-NWA-FBD' AS item_code, '无纺布/帆布辅料-帆布袋' AS item_name, 'AUX-NONWOVEN-FBD' AS category_code, 'M' AS unit_of_measure, '米' AS unit_name
        UNION ALL
        SELECT 'SPU-HANDLE' AS item_code, '提手' AS item_name, 'AUX-HANDLE' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-GRAY-SG' AS item_code, '灰板-双灰' AS item_name, 'RAW-PAPER-GRAY-SG' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-GRAY-DB' AS item_code, '灰板-单白' AS item_name, 'RAW-PAPER-GRAY-DB' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-GRAY-DH' AS item_code, '灰板-单黑' AS item_name, 'RAW-PAPER-GRAY-DH' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-GRAY-GG' AS item_code, '灰板-高光双灰' AS item_name, 'RAW-PAPER-GRAY-GG' AS category_code, 'ROLL' AS unit_of_measure, '卷' AS unit_name
        UNION ALL
        SELECT 'SPU-GLUE-EDGE' AS item_code, '胶水-边胶' AS item_name, 'RAW-GLUE-EDGE' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-GLUE-HOT' AS item_code, '胶水-热熔胶' AS item_name, 'RAW-GLUE-HOT' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-GLUE-EMUL' AS item_code, '胶水-机制乳白胶' AS item_name, 'RAW-GLUE-EMUL' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-INK-ADD' AS item_code, '油墨-助剂' AS item_name, 'RAW-INK-ADD' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-INK-PASTE' AS item_code, '油墨-色浆' AS item_name, 'RAW-INK-PASTE' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-INK-WATER' AS item_code, '油墨-常规水墨' AS item_name, 'RAW-INK-WATER' AS category_code, 'KG' AS unit_of_measure, '千克' AS unit_name
        UNION ALL
        SELECT 'SPU-BOX' AS item_code, '纸箱' AS item_name, 'PACK-BOX' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-TAPE-TAPE' AS item_code, '胶带/缠绕膜-胶带' AS item_name, 'AUX-TAPE-TAPE' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-TAPE-DOUBLE' AS item_code, '胶带/缠绕膜-双面胶' AS item_name, 'AUX-TAPE-DOUBLE' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-TAPE-WRAP' AS item_code, '胶带/缠绕膜-缠绕膜' AS item_name, 'AUX-TAPE-WRAP' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-BAG-OPP' AS item_code, 'OPP袋/箱底袋-opp自封袋' AS item_name, 'PACK-BAG-OPP' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-BAG-BOTTOM' AS item_code, 'OPP袋/箱底袋-箱底袋' AS item_name, 'PACK-BAG-BOTTOM' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
        UNION ALL
        SELECT 'SPU-BAG-POF' AS item_code, 'OPP袋/箱底袋-POF收缩膜' AS item_name, 'PACK-BAG-POF' AS category_code, 'PCS' AS unit_of_measure, '个' AS unit_name
       ) v
  JOIN qxx_md_item_type t ON t.item_type_code = v.category_code
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_item x WHERE x.factory_id = t.factory_id AND x.item_code = v.item_code);
