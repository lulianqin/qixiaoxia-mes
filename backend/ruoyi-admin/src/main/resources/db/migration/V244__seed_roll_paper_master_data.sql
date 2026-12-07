-- =====================================================================
-- V244: 卷筒原料真实主数据种子（供应商/分类/规格选项/SPU）
--
-- 说明：
--   1) 卷筒原料 sheet 是“各维度选项清单”，不是 SKU 组合；
--      本迁移只导入供应商、分类、规格选项和 3 个 SPU，不预生成 SKU。
--   2) 供应商/分切厂统一进供应商表；分切厂用 vendor_type=SLITTING。
--   3) 原纸类别=物料分类：纸张 → 卷筒原纸 → 黄牛皮/白牛皮/箱板纸。
--   4) 规格维度：来源/品牌、纸张等级、克重、门幅；选项全部落 qxx_md_item_spec_option。
--   5) Flyway 裸 JDBC，所有 INSERT 显式写 factory_id。
-- =====================================================================

SET NAMES utf8mb4;

-- 1. 供应商（原材料）
INSERT IGNORE INTO qxx_md_vendor
    (factory_id, vendor_code, vendor_name, vendor_type, coop_status, enable_flag, create_by, create_time)
SELECT 1, v.vendor_code, v.vendor_name, 'MATERIAL', 'ACTIVE', '1', 'flyway', NOW()
  FROM (
        SELECT 'VEN-ROLL-001' AS vendor_code, '温州华百年纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-002' AS vendor_code, '浙江德欣纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-003' AS vendor_code, '上海井卿纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-004' AS vendor_code, '利通行（上海）纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-005' AS vendor_code, '杭州永宏纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-006' AS vendor_code, '江苏理文造纸有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-007' AS vendor_code, '无锡市君茹贸易有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-008' AS vendor_code, '金华市腾峰纸业有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-009' AS vendor_code, '浙江赐方纸业有限公司（原以勒纸业）' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-010' AS vendor_code, '巨圆纸业（上海）有限公司' AS vendor_name
        UNION ALL
        SELECT 'VEN-ROLL-011' AS vendor_code, '温州市合和纸业有限公司' AS vendor_name
       ) v
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_vendor x WHERE x.factory_id = 1 AND x.vendor_name = v.vendor_name);

-- 2. 分切厂（供应商分类 SLITTING）
INSERT IGNORE INTO qxx_md_vendor
    (factory_id, vendor_code, vendor_name, vendor_type, coop_status, enable_flag, create_by, create_time)
SELECT 1, v.vendor_code, v.vendor_name, 'SLITTING', 'ACTIVE', '1', 'flyway', NOW()
  FROM (
        SELECT 'SLT-ROLL-001' AS vendor_code, '宣春华' AS vendor_name
        UNION ALL
        SELECT 'SLT-ROLL-002' AS vendor_code, '龙美' AS vendor_name
       ) v
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_vendor x WHERE x.factory_id = 1 AND x.vendor_name = v.vendor_name);

-- 已存在的宣春华按分切厂归类
UPDATE qxx_md_vendor SET vendor_type = 'SLITTING' WHERE factory_id = 1 AND vendor_name = '宣春华' AND vendor_type = 'MATERIAL';

-- 3. 物料分类：纸张 → 卷筒原纸 → 黄牛皮/白牛皮/箱板纸
INSERT INTO qxx_md_item_type
    (factory_id, item_type_code, item_type_name, parent_type_id, item_or_product, order_num, enable_flag, create_by, create_time)
SELECT t.factory_id, 'RAW-PAPER-ROLL', '卷筒原纸', t.item_type_id, 'RAW', 1, '1', 'flyway', NOW()
  FROM qxx_md_item_type t
 WHERE t.item_type_code = 'RAW-PAPER'
   AND NOT EXISTS (SELECT 1 FROM qxx_md_item_type x WHERE x.factory_id = t.factory_id AND x.item_type_code = 'RAW-PAPER-ROLL');

INSERT INTO qxx_md_item_type
    (factory_id, item_type_code, item_type_name, parent_type_id, item_or_product, order_num, enable_flag, create_by, create_time)
SELECT p.factory_id, v.item_type_code, v.item_type_name, p.item_type_id, 'RAW', v.order_num, '1', 'flyway', NOW()
  FROM qxx_md_item_type p
  JOIN (
        SELECT 'RAW-PAPER-ROLL-HNP' AS item_type_code, '黄牛皮' AS item_type_name, 1 AS order_num
        UNION ALL SELECT 'RAW-PAPER-ROLL-BNP', '白牛皮', 2
        UNION ALL SELECT 'RAW-PAPER-ROLL-XBZ', '箱板纸', 3
       ) v
 WHERE p.item_type_code = 'RAW-PAPER-ROLL'
   AND NOT EXISTS (SELECT 1 FROM qxx_md_item_type x WHERE x.factory_id = p.factory_id AND x.item_type_code = v.item_type_code);

-- 4. 纸张等级属性（原有门幅/克重/来源品牌已存在）
INSERT INTO qxx_md_attr_def
    (factory_id, attr_code, attr_name, attr_type, attr_scope, widget_type, attr_unit, options_json, sort_order, enable_flag, remark, create_by, create_time)
SELECT 0, 'PAPER_GRADE', '纸张等级', 'SELECT', 'PRODUCT', 'SELECT', NULL, NULL, 25, '1', '纸张等级', 'flyway', NOW()
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_attr_def WHERE attr_code = 'PAPER_GRADE');

-- 5. 卷筒原纸绑定：门幅/克重/来源品牌必填，纸张等级可选，均参与 SKU 身份
INSERT INTO qxx_md_item_type_attr
    (factory_id, item_type_id, attr_id, required, sku_dimension, sort_order, enable_flag, create_by, create_time)
SELECT t.factory_id, t.item_type_id, d.attr_id, v.required, '1', v.sort_order, '1', 'flyway', NOW()
  FROM qxx_md_item_type t
  JOIN (
        SELECT 'PAPER_WIDTH' AS attr_code, '1' AS required, 1 AS sort_order
        UNION ALL SELECT 'PAPER_WEIGHT', '1', 2
        UNION ALL SELECT 'PAPER_SOURCE', '1', 3
        UNION ALL SELECT 'PAPER_GRADE', '0', 4
       ) v
  JOIN qxx_md_attr_def d ON d.attr_code = v.attr_code
 WHERE t.item_type_code = 'RAW-PAPER-ROLL'
   AND NOT EXISTS (SELECT 1 FROM qxx_md_item_type_attr x
                    WHERE x.factory_id = t.factory_id AND x.item_type_id = t.item_type_id AND x.attr_id = d.attr_id);

-- 6. 规格选项（来源品牌/等级/克重/门幅）
INSERT IGNORE INTO qxx_md_item_spec_option
    (factory_id, item_type_id, attr_id, option_value, sort_order, enable_flag, create_by, create_time)
SELECT t.factory_id, t.item_type_id, d.attr_id, v.option_value, v.sort_order, '1', 'flyway', NOW()
  FROM qxx_md_item_type t
  JOIN (
        SELECT 'PAPER_SOURCE' AS attr_code, '乌卡' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '俄卡' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '瑞典赤牛' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '梦迪' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '金东丹顶鹤' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '金东长鹤' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '仙鹤' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '云轩' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '晨鸣' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, 'TC箱板' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '白挂面' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '联盛箱板纸' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '理文箱板纸' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '惠好' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '优质牛卡' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, '精牛' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'PAPER_SOURCE' AS attr_code, 'GP' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'PAPER_GRADE' AS attr_code, 'A' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PAPER_GRADE' AS attr_code, 'A2' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PAPER_GRADE' AS attr_code, 'A3' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PAPER_GRADE' AS attr_code, 'B' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PAPER_GRADE' AS attr_code, 'Q' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '50' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '55' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '60' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '70' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '80' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '90' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '95' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '97' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '100' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '110' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '115' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '117' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '120' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '125' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '127' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '130' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '140' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '147' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'PAPER_WEIGHT' AS attr_code, '150' AS option_value, 19 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '50' AS option_value, 1 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '465' AS option_value, 2 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '480' AS option_value, 3 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '485' AS option_value, 4 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '490' AS option_value, 5 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '500' AS option_value, 6 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '510' AS option_value, 7 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '525' AS option_value, 8 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '530' AS option_value, 9 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '540' AS option_value, 10 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '550' AS option_value, 11 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '560' AS option_value, 12 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '570' AS option_value, 13 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '580' AS option_value, 14 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '595' AS option_value, 15 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '597' AS option_value, 16 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '630' AS option_value, 17 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '667' AS option_value, 18 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '670' AS option_value, 19 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '675' AS option_value, 20 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '680' AS option_value, 21 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '685' AS option_value, 22 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '720' AS option_value, 23 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '725' AS option_value, 24 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '730' AS option_value, 25 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '745' AS option_value, 26 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '755' AS option_value, 27 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '775' AS option_value, 28 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '780' AS option_value, 29 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '785' AS option_value, 30 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '787' AS option_value, 31 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '790' AS option_value, 32 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '800' AS option_value, 33 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '810' AS option_value, 34 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '820' AS option_value, 35 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '830' AS option_value, 36 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '850' AS option_value, 37 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '860' AS option_value, 38 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '865' AS option_value, 39 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '870' AS option_value, 40 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '877' AS option_value, 41 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '885' AS option_value, 42 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '889' AS option_value, 43 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '900' AS option_value, 44 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '905' AS option_value, 45 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '910' AS option_value, 46 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '915' AS option_value, 47 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '925' AS option_value, 48 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '935' AS option_value, 49 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '950' AS option_value, 50 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '960' AS option_value, 51 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '980' AS option_value, 52 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '995' AS option_value, 53 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1000' AS option_value, 54 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1002' AS option_value, 55 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1005' AS option_value, 56 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1013' AS option_value, 57 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1020' AS option_value, 58 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1025' AS option_value, 59 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1027' AS option_value, 60 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1030' AS option_value, 61 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1032' AS option_value, 62 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1040' AS option_value, 63 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1042' AS option_value, 64 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1045' AS option_value, 65 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1047' AS option_value, 66 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1050' AS option_value, 67 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1070' AS option_value, 68 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1092' AS option_value, 69 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1100' AS option_value, 70 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1105' AS option_value, 71 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1110' AS option_value, 72 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1150' AS option_value, 73 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1160' AS option_value, 74 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1165' AS option_value, 75 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1175' AS option_value, 76 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1185' AS option_value, 77 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1190' AS option_value, 78 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1194' AS option_value, 79 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1195' AS option_value, 80 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1200' AS option_value, 81 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1210' AS option_value, 82 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1225' AS option_value, 83 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1235' AS option_value, 84 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1240' AS option_value, 85 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1250' AS option_value, 86 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1255' AS option_value, 87 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1294' AS option_value, 88 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1300' AS option_value, 89 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1345' AS option_value, 90 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1350' AS option_value, 91 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1450' AS option_value, 92 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1500' AS option_value, 93 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1600' AS option_value, 94 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1720' AS option_value, 95 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1800' AS option_value, 96 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '1850' AS option_value, 97 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '2000' AS option_value, 98 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '2100' AS option_value, 99 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '2200' AS option_value, 100 AS sort_order
        UNION ALL
        SELECT 'PAPER_WIDTH' AS attr_code, '2350' AS option_value, 101 AS sort_order
       ) v
  JOIN qxx_md_attr_def d ON d.attr_code = v.attr_code
 WHERE t.item_type_code = 'RAW-PAPER-ROLL';

-- 7. 3 个 SPU（每个原纸类别一个，不预生成 SKU）
INSERT INTO qxx_md_item
    (factory_id, item_code, item_name, unit_of_measure, unit_name, item_type_id, item_type_code, item_type_name,
     parent_id, enable_flag, batch_flag, create_by, create_time)
SELECT t.factory_id, v.item_code, v.item_name, 'ROLL', '卷', t.item_type_id, t.item_type_code, t.item_type_name,
       0, '1', '1', 'flyway', NOW()
  FROM qxx_md_item_type t
  JOIN (
        SELECT 'RAW-PAPER-ROLL-HNP' AS item_type_code, 'ROLL-HNP-SPU' AS item_code, '卷筒原纸-黄牛皮' AS item_name
        UNION ALL SELECT 'RAW-PAPER-ROLL-BNP', 'ROLL-BNP-SPU', '卷筒原纸-白牛皮'
        UNION ALL SELECT 'RAW-PAPER-ROLL-XBZ', 'ROLL-XBZ-SPU', '卷筒原纸-箱板纸'
       ) v ON v.item_type_code = t.item_type_code
 WHERE NOT EXISTS (SELECT 1 FROM qxx_md_item x WHERE x.factory_id = t.factory_id AND x.item_code = v.item_code);
