-- ============================================================
-- 物料分类「默认主单位/辅助单位/换算率」
--   与扩展属性同思路：沿 parent_type_id 递归向上，每个字段取最近的非空祖先值。
--   NULL / 空串 = 本类未设置（继续向上继承）。
--   只作为「新建物料」时的建档默认值，改分类不影响已有物料；
--   物料上已显式填写的值优先，运行时下游一律读 qxx_md_item 的单位快照。
-- ============================================================

ALTER TABLE qxx_md_item_type
  ADD COLUMN default_unit_of_measure varchar(64) DEFAULT NULL COMMENT '默认主单位编码(留空则继承上级分类)',
  ADD COLUMN default_unit_name       varchar(64) DEFAULT NULL COMMENT '默认主单位名称',
  ADD COLUMN default_unit2           varchar(64) DEFAULT NULL COMMENT '默认辅助单位编码(留空则继承上级分类)',
  ADD COLUMN default_unit2_name      varchar(64) DEFAULT NULL COMMENT '默认辅助单位名称',
  ADD COLUMN default_conversion_rate decimal(10,4) DEFAULT NULL COMMENT '默认主单位到辅助单位换算率(留空则继承上级分类)';
