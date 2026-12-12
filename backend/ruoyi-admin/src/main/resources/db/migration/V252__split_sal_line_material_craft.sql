-- ============================================================
-- V252: 历史销售订单明细「材质及工艺」精确拆分
--
-- 背景：V248 把旧 ERP 下发的合并值整体回填到 material，印刷/工艺为空。
--       ERP 拼接规则是「材质；印刷；工艺」（空段被过滤），因此：
--         · 恰好 2 个「；」分隔符 → 可 100% 精确还原三段
--         · 1 段/2 段 → 无法判断归属，保持原值不动，由业务人工修正或 ERP 重推
--
-- 规则：仅处理「能确定是三段」且印刷/工艺均为空的历史行；
--       已按新接口拆好的行（printing_mode 或 process_txt 有值）不会被覆盖，可重复执行。
--
-- 字符集：utf8mb4
-- 日期：2026-12-12
-- ============================================================

SET NAMES utf8mb4;

UPDATE qxx_sal_order_line l
  JOIN (
      SELECT line_id,
             TRIM(SUBSTRING_INDEX(material, '；', 1)) AS m,
             TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(material, '；', 2), '；', -1)) AS p,
             TRIM(SUBSTRING_INDEX(material, '；', -1)) AS t
        FROM qxx_sal_order_line
       WHERE material IS NOT NULL
         AND material LIKE '%；%；%'
         AND (char_length(material) - char_length(REPLACE(material, '；', ''))) = 2
         AND (printing_mode IS NULL OR printing_mode = '')
         AND (process_txt IS NULL OR process_txt = '')
  ) x ON x.line_id = l.line_id
   SET l.material = x.m,
       l.printing_mode = x.p,
       l.process_txt = x.t
 WHERE char_length(x.m) <= 200
   AND char_length(x.p) <= 200
   AND char_length(x.t) <= 500;
