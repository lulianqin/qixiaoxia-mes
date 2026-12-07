-- =====================================================================
-- V242: 物料规格身份维度 + 规格选项字典 + 纸张移除“种类”扩展属性
--       库存表补充分切厂/用途（供应商/分切厂/用途只属于库存，不挂物料/SPU）
--
-- 背景：
--   ① 纸张分类现有 门幅/克重/来源品牌/种类 四个扩展属性，其中“种类”
--      本质是物料分类，不应作为扩展属性重复维护。
--   ② 规格组合不预建 SKU，只维护“维度 + 选项”，SKU 按需生成。
--   ③ 供应商、分切厂、用途是库存属性，不进入物料身份指纹。
--
-- 字符集：utf8mb4
-- 日期：2026-12-07
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. 分类属性绑定：增加“是否参与 SKU 身份”标记
-- ---------------------------------------------------------------------
ALTER TABLE qxx_md_item_type_attr
    ADD COLUMN sku_dimension char(1) NOT NULL DEFAULT '0'
        COMMENT '是否参与SKU身份(1-是,0-否)' AFTER required;

-- ---------------------------------------------------------------------
-- 2. 规格选项字典：每个分类的每个身份维度维护自己的选项
--    加一个选项 = 加一行，不生成任何物料
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS qxx_md_item_spec_option (
    option_id     bigint       NOT NULL AUTO_INCREMENT COMMENT '选项ID',
    factory_id    bigint       NOT NULL                COMMENT '工厂ID',
    item_type_id  bigint       NOT NULL                COMMENT '物料分类ID(关联qxx_md_item_type)',
    attr_id       bigint       NOT NULL                COMMENT '属性ID(关联qxx_md_attr_def)',
    option_value  varchar(100) NOT NULL                COMMENT '选项值',
    sort_order    int          NOT NULL DEFAULT 0      COMMENT '排序号',
    enable_flag   char(1)      NOT NULL DEFAULT '1'    COMMENT '是否启用(1-是,0-否)',
    remark        varchar(500) DEFAULT ''              COMMENT '备注',
    create_by     varchar(64)  DEFAULT ''              COMMENT '创建者',
    create_time   datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by     varchar(64)  DEFAULT ''              COMMENT '更新者',
    update_time   datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (option_id),
    UNIQUE KEY uk_type_attr_value (factory_id, item_type_id, attr_id, option_value),
    KEY idx_type_attr (factory_id, item_type_id, attr_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物料规格选项字典';

-- ---------------------------------------------------------------------
-- 3. 纸张：“种类”由物料分类承载，解除所有 PAPER_TYPE 绑定并停用属性
--    历史 ext_attrs 中的 PAPER_TYPE 值保留，ExtAttrForm 会按游离值只读展示
-- ---------------------------------------------------------------------
DELETE ta
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
 WHERE d.attr_code = 'PAPER_TYPE';

UPDATE qxx_md_attr_def
   SET enable_flag = '0', update_time = NOW()
 WHERE attr_code = 'PAPER_TYPE';

-- ---------------------------------------------------------------------
-- 4. 纸张现有三个规格属性标记为 SKU 身份维度，并改为下拉选择
-- ---------------------------------------------------------------------
UPDATE qxx_md_item_type_attr ta
  JOIN qxx_md_item_type t ON t.item_type_id = ta.item_type_id
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
   SET ta.sku_dimension = '1'
 WHERE t.item_type_code = 'RAW-PAPER'
   AND d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');

UPDATE qxx_md_attr_def
   SET widget_type = 'SELECT', update_time = NOW()
 WHERE attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');

-- 历史 ext_attrs 中门幅/克重可能是 JSON 数字，统一转成字符串以适配 SELECT 选项
UPDATE qxx_md_item
   SET ext_attrs = JSON_SET(
       ext_attrs,
       '$.PAPER_WIDTH',  CAST(JSON_UNQUOTE(JSON_EXTRACT(ext_attrs, '$.PAPER_WIDTH'))  AS CHAR),
       '$.PAPER_WEIGHT', CAST(JSON_UNQUOTE(JSON_EXTRACT(ext_attrs, '$.PAPER_WEIGHT')) AS CHAR)
   )
 WHERE ext_attrs IS NOT NULL
   AND (JSON_EXTRACT(ext_attrs, '$.PAPER_WIDTH') IS NOT NULL
     OR JSON_EXTRACT(ext_attrs, '$.PAPER_WEIGHT') IS NOT NULL);

-- ---------------------------------------------------------------------
-- 5. 库存表：用途（分切厂就是供应商，统一用现有 vendor_id + 供应商分类，不再单独建字段）
--    用途作为库存属性展示/筛选，不进入 uk_stock，避免影响既有领料/出库匹配链路
-- ---------------------------------------------------------------------
ALTER TABLE qxx_wm_material_stock
    ADD COLUMN usage_desc varchar(200) NOT NULL DEFAULT '' COMMENT '用途(订单/备货等)' AFTER vendor_name;

-- ---------------------------------------------------------------------
-- 6. 库存实物实例：同步保存用途，便于逐卷追溯
-- ---------------------------------------------------------------------
ALTER TABLE qxx_wm_stock_instance
    ADD COLUMN usage_desc varchar(200) DEFAULT '' COMMENT '用途' AFTER vendor_name;

-- ---------------------------------------------------------------------
-- 7. 供应商分类补充“分切厂”：分切厂就是供应商，不再单独建库存字段
-- ---------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '分切厂', 'SLITTING', 'mes_vendor_type', '', 'info', 'N', '0', 'admin', NOW(), '供应商类型-分切厂'
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'mes_vendor_type' AND dict_value = 'SLITTING');
