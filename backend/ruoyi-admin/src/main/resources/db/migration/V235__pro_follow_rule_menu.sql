-- ============================================================
-- V235: 生产跟单规则 PC 配置页菜单
--   1. 菜单：生产管理 → 跟单规则（24007）
--   2. F 权限：新增/修改/删除（24008-24010）
--   3. 角色授权：admin + 已拥有生产跟单(24001)的角色
-- 全部语句幂等。
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 24007, '跟单规则', 2003, 13, 'follow-rule', 'mes/pro/follow/rule', 1, 0, 'C', '0', '0', 'mes:pro:follow:rule:list', 'setting', 'admin', NOW(), '生产跟单规则配置'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24007);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24008, '规则新增', 24007, 1, 'F', '0', '0', 'mes:pro:follow:rule:add', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24008);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24009, '规则修改', 24007, 2, 'F', '0', '0', 'mes:pro:follow:rule:edit', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24009);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT 24010, '规则删除', 24007, 3, 'F', '0', '0', 'mes:pro:follow:rule:remove', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 24010);

INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT 1, m.menu_id, 0 FROM sys_menu m
WHERE m.menu_id IN (24007, 24008, 24009, 24010)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id AND rm.factory_id = 0);

INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT rm.role_id, m.menu_id, rm.factory_id
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id IN (24007, 24008, 24009, 24010)
WHERE rm.menu_id = 24001
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = m.menu_id AND x.factory_id = rm.factory_id);
