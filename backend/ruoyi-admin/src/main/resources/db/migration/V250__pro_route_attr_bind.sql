-- ============================================================
-- V250: 工艺路线 - 生产属性绑定
--
-- 背景：生产属性原按产品分类绑定（qxx_md_item_type_attr），
--       但同一产品分类下的产品可能走柔印/胶印等不同工艺路线，
--       两种路线的生产属性表单不同。故生产属性改由工艺路线配置。
--
-- 含：
--   ① 新建 qxx_pro_route_attr（路线 → 生产属性绑定）
--   ② 历史数据回填：分类已绑定的 PRODUCTION 属性复制到该分类产品关联的路线
--   ③ 菜单按钮：生产属性配置权限 mes:pro:proroute:attr（并授予原有路线编辑角色）
--
-- 字符集：utf8mb4
-- 日期：2026-12-12
-- ============================================================

SET NAMES utf8mb4;

-- ① 路线-生产属性绑定表
CREATE TABLE IF NOT EXISTS qxx_pro_route_attr (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    factory_id   BIGINT       NOT NULL                COMMENT '工厂ID',
    route_id     BIGINT       NOT NULL                COMMENT '工艺路线ID(qxx_pro_route.route_id)',
    attr_id      BIGINT       NOT NULL                COMMENT '属性ID(qxx_md_attr_def.attr_id)',
    required     CHAR(1)      DEFAULT '0'             COMMENT '是否必填(1-是,0-否)',
    sort_order   INT          DEFAULT 0               COMMENT '路线内排序',
    enable_flag  CHAR(1)      DEFAULT '1'             COMMENT '是否启用(1-是,0-否)',
    create_by    VARCHAR(64)  DEFAULT ''              COMMENT '创建者',
    create_time  DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by    VARCHAR(64)  DEFAULT ''              COMMENT '更新者',
    update_time  DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_route_attr (factory_id, route_id, attr_id),
    KEY idx_route_id (route_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工艺路线-生产属性绑定';

-- ② 历史数据回填：分类已绑定的生产属性 → 该分类下产品已关联的工艺路线
INSERT INTO qxx_pro_route_attr (factory_id, route_id, attr_id, required, sort_order, enable_flag, create_by, create_time)
SELECT DISTINCT ta.factory_id, rp.route_id, ta.attr_id, ta.required, ta.sort_order, '1', 'migration', NOW()
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id AND d.attr_scope = 'PRODUCTION'
  JOIN qxx_md_item i ON i.item_type_id = ta.item_type_id
  JOIN qxx_pro_route_product rp ON rp.item_id = i.item_id AND rp.factory_id = ta.factory_id
 WHERE ta.enable_flag = '1'
   AND NOT EXISTS (
       SELECT 1 FROM qxx_pro_route_attr ra
        WHERE ra.factory_id = ta.factory_id
          AND ra.route_id = rp.route_id
          AND ra.attr_id = ta.attr_id
   );

-- ③ 菜单按钮权限：生产属性配置（挂在工艺路线菜单下）
INSERT INTO sys_menu (menu_name, parent_id, order_num, menu_type, visible, status, perms, create_by, create_time)
SELECT '生产属性配置', p.menu_id, 20, 'F', '0', '0', 'mes:pro:proroute:attr', 'admin', sysdate()
  FROM (SELECT menu_id FROM sys_menu WHERE perms = 'mes:pro:proroute:query' LIMIT 1) p
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'mes:pro:proroute:attr');

-- 原有「工艺路线编辑」角色同步授予生产属性配置权限（sys_role_menu 含 factory_id，需按工厂复制）
INSERT INTO sys_role_menu (role_id, menu_id, factory_id)
SELECT DISTINCT rm.role_id, m.menu_id, rm.factory_id
  FROM sys_role_menu rm
  JOIN sys_menu m ON m.perms = 'mes:pro:proroute:attr'
 WHERE rm.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'mes:pro:proroute:edit' LIMIT 1)
   AND NOT EXISTS (
       SELECT 1 FROM sys_role_menu x
        WHERE x.role_id = rm.role_id AND x.menu_id = m.menu_id AND x.factory_id = rm.factory_id
   );
