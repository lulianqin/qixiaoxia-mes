-- ============================================================
-- V237：报工报表模板 + 印刷/制袋查询
--
-- 1. 新增报工报表模板表、模板列配置表（可配置列 + 扩展属性列）
-- 2. 菜单：生产管理 → 报工报表 / 报表模板
-- 3. 预置印刷、制袋两套模板（按工序名称匹配，找不到则不插入）
--
-- 幂等：CREATE TABLE IF NOT EXISTS；INSERT 用 NOT EXISTS 防重复。
-- 说明：Flyway 裸 JDBC 不走 FactoryIdInterceptor，业务表 INSERT 显式写 factory_id。
-- ============================================================

SET NAMES utf8mb4;

-- ── 1. 报工报表模板 ──
CREATE TABLE IF NOT EXISTS qxx_pro_report_template (
  template_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '模板ID',
  factory_id      BIGINT       NOT NULL COMMENT '工厂ID',
  template_code   VARCHAR(64)  NOT NULL COMMENT '模板编码',
  template_name   VARCHAR(128) NOT NULL COMMENT '模板名称',
  process_id      BIGINT       NULL COMMENT '绑定工序ID(空=全部工序)',
  process_name    VARCHAR(128) NULL COMMENT '工序名称(冗余展示)',
  description     VARCHAR(500) NULL COMMENT '说明',
  enable_flag     CHAR(1)      NOT NULL DEFAULT '1' COMMENT '是否启用(1-是,0-否)',
  create_by       VARCHAR(64)  NULL DEFAULT '',
  create_time     DATETIME     NULL,
  update_by       VARCHAR(64)  NULL DEFAULT '',
  update_time     DATETIME     NULL,
  PRIMARY KEY (template_id),
  UNIQUE KEY uk_report_template_code (factory_id, template_code),
  KEY idx_report_template_process (factory_id, process_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报工报表模板';

-- ── 2. 报工报表模板列 ──
CREATE TABLE IF NOT EXISTS qxx_pro_report_template_column (
  column_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '列ID',
  factory_id      BIGINT       NOT NULL COMMENT '工厂ID',
  template_id     BIGINT       NOT NULL COMMENT '模板ID',
  column_key      VARCHAR(64)  NOT NULL COMMENT '列字段KEY(内置字段或ext:参数名)',
  column_label    VARCHAR(128) NOT NULL COMMENT '列标题',
  column_type     VARCHAR(16)  NOT NULL DEFAULT 'FIELD' COMMENT '列类型(FIELD-内置,EXT-扩展属性)',
  ext_param_name  VARCHAR(128) NULL COMMENT '扩展属性参数名(column_type=EXT)',
  summary_type    VARCHAR(16)  NOT NULL DEFAULT 'NONE' COMMENT '汇总方式(SUM-求和,NONE-不汇总)',
  align           VARCHAR(16)  NOT NULL DEFAULT 'center' COMMENT '对齐方式',
  width           INT          NULL COMMENT '列宽(px)',
  sort_order      INT          NOT NULL DEFAULT 1 COMMENT '排序号',
  visible_flag    CHAR(1)      NOT NULL DEFAULT 'Y' COMMENT '是否显示(Y/N)',
  create_by       VARCHAR(64)  NULL DEFAULT '',
  create_time     DATETIME     NULL,
  update_by       VARCHAR(64)  NULL DEFAULT '',
  update_time     DATETIME     NULL,
  PRIMARY KEY (column_id),
  KEY idx_report_column_template (factory_id, template_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报工报表模板列';

-- ── 3. 菜单 ──
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 24011, '报工报表', 2003, 14, 'feedback-report', 'mes/pro/feedbackReport/index', 1, 0, 'C', '0', '0', 'mes:pro:feedbackReport:list', 'chart', 'admin', NOW(), '按模板查询报工明细/汇总'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24011);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 24012, '报表模板', 2003, 15, 'report-template', 'mes/pro/reportTemplate/index', 1, 0, 'C', '0', '0', 'mes:pro:reportTemplate:list', 'form', 'admin', NOW(), '报工报表模板配置'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24012);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24013, '模板新增', 24012, 1, 'F', '0', '0', 'mes:pro:reportTemplate:add', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24013);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24014, '模板修改', 24012, 2, 'F', '0', '0', 'mes:pro:reportTemplate:edit', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24014);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24015, '模板删除', 24012, 3, 'F', '0', '0', 'mes:pro:reportTemplate:remove', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24015);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24016, '报工报表导出', 24011, 1, 'F', '0', '0', 'mes:pro:feedbackReport:export', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24016);

-- 授权：admin + 已拥有「生产报工(2303)」的角色
INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT 1, m.menu_id, 0 FROM sys_menu m
WHERE m.menu_id IN (24011, 24012, 24013, 24014, 24015, 24016)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id AND rm.factory_id = 0);

INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT rm.role_id, m.menu_id, rm.factory_id
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id IN (24011, 24012, 24013, 24014, 24015, 24016)
WHERE rm.menu_id = 2303
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = m.menu_id AND x.factory_id = rm.factory_id);

-- ── 4. 预置印刷/制袋模板（按工序名称匹配，找到才插入）──
INSERT INTO qxx_pro_report_template (template_id, factory_id, template_code, template_name, process_id, process_name, description, enable_flag, create_by, create_time)
SELECT 900001, 1, 'PRINT_FEEDBACK', '印刷报工报表', p.process_id, p.process_name, '印刷工序报工明细/汇总', '1', 'admin', NOW()
FROM qxx_pro_process p
WHERE p.factory_id = 1 AND p.process_name = '印刷'
  AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001)
LIMIT 1;

INSERT INTO qxx_pro_report_template (template_id, factory_id, template_code, template_name, process_id, process_name, description, enable_flag, create_by, create_time)
SELECT 900002, 1, 'BAG_FEEDBACK', '制袋报工报表', p.process_id, p.process_name, '制袋工序报工明细/汇总', '1', 'admin', NOW()
FROM qxx_pro_process p
WHERE p.factory_id = 1 AND p.process_name = '制袋'
  AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002)
LIMIT 1;

-- 模板列：印刷
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900101, 1, 900001, 'workorderCode', '工单号', 'FIELD', 'NONE', 'center', 150, 1, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900101);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900102, 1, 900001, 'itemName', '产品', 'FIELD', 'NONE', 'center', 140, 2, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900102);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900103, 1, 900001, 'userName', '报工人', 'FIELD', 'NONE', 'center', 100, 3, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900103);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900104, 1, 900001, 'feedbackTime', '报工时间', 'FIELD', 'NONE', 'center', 160, 4, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900104);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900105, 1, 900001, 'quantityInput', '上机数量', 'FIELD', 'SUM', 'center', 110, 5, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900105);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900106, 1, 900001, 'inputUnitName', '投入单位', 'FIELD', 'NONE', 'center', 90, 6, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900106);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900107, 1, 900001, 'quantityQualified', '合格数', 'FIELD', 'SUM', 'center', 100, 7, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900107);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900108, 1, 900001, 'quantityUnqualified', '不合格数', 'FIELD', 'SUM', 'center', 100, 8, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900108);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900109, 1, 900001, 'quantityLaborScrap', '工废', 'FIELD', 'SUM', 'center', 90, 9, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900109);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900110, 1, 900001, 'quantityMaterialScrap', '料废', 'FIELD', 'SUM', 'center', 90, 10, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900110);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900111, 1, 900001, 'outputUnitName', '产出单位', 'FIELD', 'NONE', 'center', 90, 11, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900111);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900112, 1, 900001, 'lotNumber', '生产批号', 'FIELD', 'NONE', 'center', 140, 12, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900112);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900113, 1, 900001, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 13, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900001) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900113);

-- 模板列：制袋
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900201, 1, 900002, 'workorderCode', '工单号', 'FIELD', 'NONE', 'center', 150, 1, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900201);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900202, 1, 900002, 'itemName', '产品', 'FIELD', 'NONE', 'center', 140, 2, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900202);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900203, 1, 900002, 'userName', '报工人', 'FIELD', 'NONE', 'center', 100, 3, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900203);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900204, 1, 900002, 'feedbackTime', '报工时间', 'FIELD', 'NONE', 'center', 160, 4, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900204);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900205, 1, 900002, 'quantityQualified', '合格数', 'FIELD', 'SUM', 'center', 100, 5, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900205);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900206, 1, 900002, 'quantityUnqualified', '不合格数', 'FIELD', 'SUM', 'center', 100, 6, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900206);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900207, 1, 900002, 'quantityLaborScrap', '工废', 'FIELD', 'SUM', 'center', 90, 7, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900207);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900208, 1, 900002, 'quantityMaterialScrap', '料废', 'FIELD', 'SUM', 'center', 90, 8, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900208);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900209, 1, 900002, 'outputUnitName', '产出单位', 'FIELD', 'NONE', 'center', 90, 9, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900209);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900210, 1, 900002, 'lotNumber', '生产批号', 'FIELD', 'NONE', 'center', 140, 10, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900210);
INSERT INTO qxx_pro_report_template_column (column_id, factory_id, template_id, column_key, column_label, column_type, summary_type, align, width, sort_order, visible_flag, create_by, create_time)
SELECT 900211, 1, 900002, 'remark', '备注', 'FIELD', 'NONE', 'left', 160, 11, 'Y', 'admin', NOW() FROM DUAL
WHERE EXISTS (SELECT 1 FROM qxx_pro_report_template WHERE template_id = 900002) AND NOT EXISTS (SELECT 1 FROM qxx_pro_report_template_column WHERE column_id = 900211);
