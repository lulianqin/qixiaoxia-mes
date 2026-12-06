-- ============================================================
-- V234: 工序跟单 + 检验前移配套
--   1. 跟单规则/任务/记录三表
--   2. 跟单编码规则 PRO_FOLLOW_CODE（FL+yyyyMMdd+4位日流水）
--   3. 跟单字典 + 来料异常字典
--   4. 菜单：生产跟单（2003 下）+ F 权限 + 角色授权
--   5. QC：模板物料增加全检/抽检方式；IQC 增加检验方式快照
--   6. 生产异常单扩展来料异常字段（供应商/批次）
-- 全部语句幂等，Flyway 裸 JDBC 的 INSERT 显式写 factory_id。
-- ============================================================

SET NAMES utf8mb4;

-- ══════════ 1. 跟单规则 ══════════
CREATE TABLE IF NOT EXISTS qxx_pro_follow_rule (
    rule_id          bigint       NOT NULL AUTO_INCREMENT COMMENT '规则ID',
    factory_id       bigint       NOT NULL COMMENT '工厂ID',
    rule_code        varchar(64)  NOT NULL COMMENT '规则编码',
    rule_name        varchar(128) NOT NULL COMMENT '规则名称',
    scope_type       varchar(16)  NOT NULL DEFAULT 'GLOBAL' COMMENT '适用范围 GLOBAL全局/PROCESS指定工序',
    process_id       bigint       DEFAULT NULL COMMENT '工序ID(scope_type=PROCESS)',
    process_code     varchar(64)  DEFAULT NULL COMMENT '工序编码快照',
    process_name     varchar(128) DEFAULT NULL COMMENT '工序名称快照',
    task_type        varchar(32)  NOT NULL COMMENT '任务类型 FIRST_PHOTO首件拍照/PATROL周期巡检/FINISH_CONFIRM完工确认/RECPT_CONFIRM入库确认/SALES_CONFIRM出库销售跟进',
    trigger_type     varchar(16)  NOT NULL DEFAULT 'ON_START' COMMENT '触发方式 ON_START开工触发/INTERVAL周期触发/ON_EVENT事件触发',
    interval_minutes int          DEFAULT NULL COMMENT '周期间隔(分钟,trigger_type=INTERVAL)',
    need_photo       char(1)      NOT NULL DEFAULT 'N' COMMENT '是否必填照片 Y/N',
    need_qty         char(1)      NOT NULL DEFAULT 'N' COMMENT '是否必填进度数量 Y/N',
    due_minutes      int          NOT NULL DEFAULT 60 COMMENT '任务时限(分钟,从触发时刻起算)',
    assignee_type    varchar(16)  NOT NULL DEFAULT 'PROCESS_OWNER' COMMENT '执行人 PROCESS_OWNER工序负责人/WORKORDER_OWNER工单负责人/CREATOR创建人',
    enable_flag      char(1)      NOT NULL DEFAULT '1' COMMENT '是否启用 1启用/0停用',
    remark           varchar(500) DEFAULT '' COMMENT '备注',
    create_by        varchar(64)  DEFAULT '' COMMENT '创建者',
    create_time      datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by        varchar(64)  DEFAULT '' COMMENT '更新者',
    update_time      datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (rule_id),
    UNIQUE KEY uk_factory_rule_code (factory_id, rule_code),
    KEY idx_factory_scope (factory_id, scope_type, process_id),
    KEY idx_enable (factory_id, enable_flag)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产跟单规则';

-- ══════════ 2. 跟单任务 ══════════
CREATE TABLE IF NOT EXISTS qxx_pro_follow_task (
    follow_id        bigint       NOT NULL AUTO_INCREMENT COMMENT '跟单任务ID',
    factory_id       bigint       NOT NULL COMMENT '工厂ID',
    follow_code      varchar(64)  NOT NULL COMMENT '跟单任务编号',
    workorder_id     bigint       DEFAULT NULL COMMENT '工单ID',
    workorder_code   varchar(64)  DEFAULT NULL COMMENT '工单编码快照',
    workorder_name   varchar(255) DEFAULT NULL COMMENT '工单名称快照',
    task_id          bigint       DEFAULT NULL COMMENT '工序任务ID',
    task_code        varchar(64)  DEFAULT NULL COMMENT '任务编号快照',
    process_id       bigint       DEFAULT NULL COMMENT '工序ID',
    process_code     varchar(64)  DEFAULT NULL COMMENT '工序编码快照',
    process_name     varchar(128) DEFAULT NULL COMMENT '工序名称快照',
    target_type      varchar(32)  NOT NULL DEFAULT 'TASK' COMMENT '跟进对象 TASK工序任务/PRODUCT_RECPT产品入库/SALES_SHIPMENT销售出库/SALES_ORDER销售订单',
    target_id        bigint       DEFAULT NULL COMMENT '跟进对象ID',
    target_code      varchar(64)  DEFAULT NULL COMMENT '跟进对象编号',
    target_name      varchar(255) DEFAULT NULL COMMENT '跟进对象名称',
    rule_id          bigint       DEFAULT NULL COMMENT '规则ID',
    task_type        varchar(32)  NOT NULL COMMENT '任务类型',
    trigger_type     varchar(16)  DEFAULT NULL COMMENT '触发方式快照',
    period_no        int          NOT NULL DEFAULT 0 COMMENT '周期序号(0一次性)',
    assignee_user_id bigint       DEFAULT NULL COMMENT '执行人用户ID',
    assignee_name    varchar(64)  DEFAULT NULL COMMENT '执行人姓名快照',
    title            varchar(255) NOT NULL COMMENT '任务标题',
    requirement      varchar(500) DEFAULT NULL COMMENT '执行要求',
    need_photo       char(1)      NOT NULL DEFAULT 'N' COMMENT '是否必填照片 Y/N',
    need_qty         char(1)      NOT NULL DEFAULT 'N' COMMENT '是否必填进度数量 Y/N',
    due_time         datetime     DEFAULT NULL COMMENT '截止时间',
    status           varchar(16)  NOT NULL DEFAULT 'PENDING' COMMENT '状态 PENDING待执行/DOING执行中/DONE已完成/OVERDUE已逾期/SKIPPED已跳过/CANCELED已取消',
    on_time_flag     char(1)      DEFAULT NULL COMMENT '是否按时完成 Y/N',
    done_time        datetime     DEFAULT NULL COMMENT '完成时间',
    done_by          varchar(64)  DEFAULT NULL COMMENT '完成人',
    record_id        bigint       DEFAULT NULL COMMENT '最近一次跟进记录ID',
    remark           varchar(500) DEFAULT '' COMMENT '备注',
    create_by        varchar(64)  DEFAULT '' COMMENT '创建者',
    create_time      datetime     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by        varchar(64)  DEFAULT '' COMMENT '更新者',
    update_time      datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (follow_id),
    UNIQUE KEY uk_factory_follow_code (factory_id, follow_code),
    KEY idx_workorder (factory_id, workorder_id),
    KEY idx_task (factory_id, task_id),
    KEY idx_assignee_status (factory_id, assignee_user_id, status),
    KEY idx_due_status (factory_id, due_time, status),
    KEY idx_target (factory_id, target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产跟单任务';

-- ══════════ 3. 跟单记录 ══════════
CREATE TABLE IF NOT EXISTS qxx_pro_follow_record (
    record_id        bigint        NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    factory_id       bigint        NOT NULL COMMENT '工厂ID',
    follow_id        bigint        NOT NULL COMMENT '跟单任务ID',
    follow_code      varchar(64)   DEFAULT NULL COMMENT '跟单任务编号快照',
    workorder_id     bigint        DEFAULT NULL COMMENT '工单ID',
    workorder_code   varchar(64)   DEFAULT NULL COMMENT '工单编码快照',
    workorder_name   varchar(255)  DEFAULT NULL COMMENT '工单名称快照',
    task_id          bigint        DEFAULT NULL COMMENT '工序任务ID',
    task_code        varchar(64)   DEFAULT NULL COMMENT '任务编号快照',
    process_id       bigint        DEFAULT NULL COMMENT '工序ID',
    process_name     varchar(128)  DEFAULT NULL COMMENT '工序名称快照',
    target_type      varchar(32)   DEFAULT NULL COMMENT '跟进对象类型快照',
    target_id        bigint        DEFAULT NULL COMMENT '跟进对象ID快照',
    target_code      varchar(64)   DEFAULT NULL COMMENT '跟进对象编号快照',
    progress_qty     decimal(14,2) DEFAULT NULL COMMENT '进度数量',
    description      varchar(500)  DEFAULT NULL COMMENT '跟进说明',
    images           varchar(2000) DEFAULT NULL COMMENT '现场照片(MinIO URL逗号串)',
    exception_id     bigint        DEFAULT NULL COMMENT '关联异常单ID',
    exception_code   varchar(64)   DEFAULT NULL COMMENT '关联异常单号',
    reporter_id      bigint        DEFAULT NULL COMMENT '提交人用户ID',
    reporter_name    varchar(64)   DEFAULT NULL COMMENT '提交人姓名快照',
    report_time      datetime      DEFAULT NULL COMMENT '提交时间',
    create_by        varchar(64)   DEFAULT '' COMMENT '创建者',
    create_time      datetime      DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by        varchar(64)   DEFAULT '' COMMENT '更新者',
    update_time      datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (record_id),
    KEY idx_follow (factory_id, follow_id),
    KEY idx_workorder (factory_id, workorder_id),
    KEY idx_report_time (factory_id, report_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产跟单记录';

-- ══════════ 4. 自动编码规则 PRO_FOLLOW_CODE ══════════
INSERT INTO sys_auto_code_rule (factory_id, rule_code, rule_name, rule_desc, max_length, is_padded, padded_char, padded_method, enable_flag, create_by, create_time)
SELECT 1, 'PRO_FOLLOW_CODE', '生产跟单任务编码', '格式:FL20260902-0001', 20, 'N', '0', 'L', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_auto_code_rule WHERE rule_code='PRO_FOLLOW_CODE' AND factory_id=1);
SET @rid_fl = (SELECT rule_id FROM sys_auto_code_rule WHERE rule_code='PRO_FOLLOW_CODE' AND factory_id=1 LIMIT 1);
INSERT INTO sys_auto_code_part (factory_id, rule_id, part_index, part_type, part_code, part_name, part_length, fix_character)
SELECT 1, @rid_fl, 1, 'FIXCHAR', 'PREFIX_FL', '固定前缀FL', 2, 'FL'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_auto_code_part WHERE rule_id=@rid_fl AND part_index=1);
INSERT INTO sys_auto_code_part (factory_id, rule_id, part_index, part_type, part_code, part_name, part_length, date_format)
SELECT 1, @rid_fl, 2, 'NOWDATE', 'DATE_PART', '日期(yyyyMMdd)', 8, 'yyyyMMdd'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_auto_code_part WHERE rule_id=@rid_fl AND part_index=2);
INSERT INTO sys_auto_code_part (factory_id, rule_id, part_index, part_type, part_code, part_name, part_length, fix_character)
SELECT 1, @rid_fl, 3, 'FIXCHAR', 'SEP_PART', '分隔符-', 1, '-'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_auto_code_part WHERE rule_id=@rid_fl AND part_index=3);
INSERT INTO sys_auto_code_part (factory_id, rule_id, part_index, part_type, part_code, part_name, part_length, seria_start_no, seria_step, cycle_flag, cycle_method)
SELECT 1, @rid_fl, 4, 'SERIALNO', 'SERIAL_PART', '流水号(4位按日)', 4, 1, 1, '1', 'DAY'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_auto_code_part WHERE rule_id=@rid_fl AND part_index=4);

-- ══════════ 5. 字典（系统表无 factory_id） ══════════
-- 5.1 跟单任务类型
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '生产跟单任务类型', 'mes_pro_follow_task_type', '0', 'admin', NOW(), '首件拍照/周期巡检/完工确认/入库确认/出库销售跟进'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type='mes_pro_follow_task_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '首件拍照', 'FIRST_PHOTO', 'mes_pro_follow_task_type', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_task_type' AND dict_value='FIRST_PHOTO');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '周期巡检', 'PATROL', 'mes_pro_follow_task_type', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_task_type' AND dict_value='PATROL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '完工确认', 'FINISH_CONFIRM', 'mes_pro_follow_task_type', '', 'primary', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_task_type' AND dict_value='FINISH_CONFIRM');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '入库确认', 'RECPT_CONFIRM', 'mes_pro_follow_task_type', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_task_type' AND dict_value='RECPT_CONFIRM');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '出库/销售跟进', 'SALES_CONFIRM', 'mes_pro_follow_task_type', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_task_type' AND dict_value='SALES_CONFIRM');

-- 5.2 跟单任务状态
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '生产跟单任务状态', 'mes_pro_follow_status', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type='mes_pro_follow_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '待执行', 'PENDING', 'mes_pro_follow_status', '', 'warning', 'Y', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='PENDING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '执行中', 'DOING', 'mes_pro_follow_status', '', 'primary', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='DOING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '已完成', 'DONE', 'mes_pro_follow_status', '', 'success', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='DONE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '已逾期', 'OVERDUE', 'mes_pro_follow_status', '', 'danger', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='OVERDUE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已跳过', 'SKIPPED', 'mes_pro_follow_status', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='SKIPPED');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '已取消', 'CANCELED', 'mes_pro_follow_status', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_status' AND dict_value='CANCELED');

-- 5.3 触发方式
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '生产跟单触发方式', 'mes_pro_follow_trigger', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type='mes_pro_follow_trigger');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '开工触发', 'ON_START', 'mes_pro_follow_trigger', '', 'primary', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_trigger' AND dict_value='ON_START');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '周期触发', 'INTERVAL', 'mes_pro_follow_trigger', '', 'warning', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_trigger' AND dict_value='INTERVAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '事件触发', 'ON_EVENT', 'mes_pro_follow_trigger', '', 'info', 'N', '0', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_follow_trigger' AND dict_value='ON_EVENT');

-- 5.4 来料异常类型补充
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '来料异常', 'INCOMING', 'mes_pro_exception_type', '', 'danger', 'N', '0', 'admin', NOW(), 'IQC 不合格上报'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='mes_pro_exception_type' AND dict_value='INCOMING');

-- ══════════ 6. 默认跟单规则（factory_id=1，其他工厂走服务内置默认） ══════════
INSERT INTO qxx_pro_follow_rule (factory_id, rule_code, rule_name, scope_type, task_type, trigger_type, interval_minutes, need_photo, need_qty, due_minutes, assignee_type, enable_flag, create_by, create_time)
SELECT 1, 'FL_FIRST_PHOTO', '首件拍照登记', 'GLOBAL', 'FIRST_PHOTO', 'ON_START', NULL, 'Y', 'N', 60, 'PROCESS_OWNER', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_follow_rule WHERE factory_id=1 AND rule_code='FL_FIRST_PHOTO');
INSERT INTO qxx_pro_follow_rule (factory_id, rule_code, rule_name, scope_type, task_type, trigger_type, interval_minutes, need_photo, need_qty, due_minutes, assignee_type, enable_flag, create_by, create_time)
SELECT 1, 'FL_PATROL_2H', '周期巡检(每2小时)', 'GLOBAL', 'PATROL', 'INTERVAL', 120, 'Y', 'Y', 60, 'PROCESS_OWNER', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_follow_rule WHERE factory_id=1 AND rule_code='FL_PATROL_2H');
INSERT INTO qxx_pro_follow_rule (factory_id, rule_code, rule_name, scope_type, task_type, trigger_type, interval_minutes, need_photo, need_qty, due_minutes, assignee_type, enable_flag, create_by, create_time)
SELECT 1, 'FL_FINISH_CONFIRM', '完工确认', 'GLOBAL', 'FINISH_CONFIRM', 'ON_EVENT', NULL, 'N', 'Y', 30, 'PROCESS_OWNER', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_follow_rule WHERE factory_id=1 AND rule_code='FL_FINISH_CONFIRM');
INSERT INTO qxx_pro_follow_rule (factory_id, rule_code, rule_name, scope_type, task_type, trigger_type, interval_minutes, need_photo, need_qty, due_minutes, assignee_type, enable_flag, create_by, create_time)
SELECT 1, 'FL_RECPT_CONFIRM', '产品入库确认', 'GLOBAL', 'RECPT_CONFIRM', 'ON_EVENT', NULL, 'N', 'Y', 120, 'WORKORDER_OWNER', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_follow_rule WHERE factory_id=1 AND rule_code='FL_RECPT_CONFIRM');
INSERT INTO qxx_pro_follow_rule (factory_id, rule_code, rule_name, scope_type, task_type, trigger_type, interval_minutes, need_photo, need_qty, due_minutes, assignee_type, enable_flag, create_by, create_time)
SELECT 1, 'FL_SALES_CONFIRM', '出库/销售跟进', 'GLOBAL', 'SALES_CONFIRM', 'ON_EVENT', NULL, 'N', 'N', 120, 'WORKORDER_OWNER', '1', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM qxx_pro_follow_rule WHERE factory_id=1 AND rule_code='FL_SALES_CONFIRM');

-- ══════════ 7. 菜单与权限（生产管理 2003 下） ══════════
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 24001, '生产跟单', 2003, 12, 'follow', 'mes/pro/follow/index', 1, 0, 'C', '0', '0', 'mes:pro:follow:list', 'list', 'admin', NOW(), '工序跟单任务台账'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24001);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24002, '跟单查询', 24001, 1, 'F', '0', '0', 'mes:pro:follow:query', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24002);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24003, '跟单新增', 24001, 2, 'F', '0', '0', 'mes:pro:follow:add', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24003);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24004, '跟单执行', 24001, 3, 'F', '0', '0', 'mes:pro:follow:edit', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24004);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24005, '跟单删除', 24001, 4, 'F', '0', '0', 'mes:pro:follow:remove', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24005);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24006, '跟单导出', 24001, 5, 'F', '0', '0', 'mes:pro:follow:export', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24006);

-- 7.1 admin 授权（sys_role_menu 主键含 factory_id，Flyway 必须显式写）
INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT 1, m.menu_id, 0 FROM sys_menu m
WHERE m.menu_id IN (24001, 24002, 24003, 24004, 24005, 24006)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id AND rm.factory_id = 0);

-- 7.2 已拥有排产任务(2302)的角色同步授权
INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT rm.role_id, m.menu_id, rm.factory_id
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id IN (24001, 24002, 24003, 24004, 24005, 24006)
WHERE rm.menu_id = 2302
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = m.menu_id AND x.factory_id = rm.factory_id);

-- ══════════ 8. QC：全检/抽检配置与 IQC 快照 ══════════
DROP PROCEDURE IF EXISTS add_col_if_missing_v234;
CREATE PROCEDURE add_col_if_missing_v234(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=col) THEN
        SET @s = ddl; PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END;

CALL add_col_if_missing_v234('qxx_qc_template_product', 'check_mode',
    'ALTER TABLE qxx_qc_template_product ADD COLUMN check_mode VARCHAR(16) DEFAULT ''SAMPLE'' COMMENT ''检验方式 FULL全检/SAMPLE抽检''');
CALL add_col_if_missing_v234('qxx_qc_template_product', 'sampling_rule',
    'ALTER TABLE qxx_qc_template_product ADD COLUMN sampling_rule VARCHAR(16) DEFAULT NULL COMMENT ''抽样规则 RATIO比例/FIXED固定数/GB2828''');
CALL add_col_if_missing_v234('qxx_qc_template_product', 'sampling_value',
    'ALTER TABLE qxx_qc_template_product ADD COLUMN sampling_value DECIMAL(12,2) DEFAULT NULL COMMENT ''抽样值(比例%或固定数)''');
CALL add_col_if_missing_v234('qxx_qc_iqc', 'check_mode',
    'ALTER TABLE qxx_qc_iqc ADD COLUMN check_mode VARCHAR(16) DEFAULT ''SAMPLE'' COMMENT ''检验方式快照 FULL/SAMPLE''');

DROP PROCEDURE IF EXISTS add_col_if_missing_v234;

-- ══════════ 9. 生产异常单扩展来料异常字段 ══════════
DROP PROCEDURE IF EXISTS add_col_if_missing_v234b;
CREATE PROCEDURE add_col_if_missing_v234b(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=col) THEN
        SET @s = ddl; PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END;

CALL add_col_if_missing_v234b('qxx_pro_exception', 'vendor_id',
    'ALTER TABLE qxx_pro_exception ADD COLUMN vendor_id BIGINT NULL COMMENT ''供应商ID(来料异常)''');
CALL add_col_if_missing_v234b('qxx_pro_exception', 'vendor_name',
    'ALTER TABLE qxx_pro_exception ADD COLUMN vendor_name VARCHAR(255) NULL COMMENT ''供应商名称(来料异常)''');
CALL add_col_if_missing_v234b('qxx_pro_exception', 'batch_code',
    'ALTER TABLE qxx_pro_exception ADD COLUMN batch_code VARCHAR(64) NULL COMMENT ''批次号(来料异常)''');

DROP PROCEDURE IF EXISTS add_col_if_missing_v234b;
