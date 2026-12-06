-- ============================================================
-- V238：修正报工报表预置模板绑定的工序
--   V237 按 process_name 取 LIMIT 1，可能命中已删除(del_flag=1)的工序；
--   这里改为匹配未删除且启用的工序，按工厂+工序名称取最小 process_id。
-- 幂等：重复执行结果一致。
-- ============================================================

SET NAMES utf8mb4;

-- 新表建表时未显式指定排序规则，MySQL 8 默认 utf8mb4_0900_ai_ci 会与旧表
-- utf8mb4_unicode_ci 比较时报 Illegal mix of collations，这里统一排序规则。
ALTER TABLE qxx_pro_report_template CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER TABLE qxx_pro_report_template_column CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

UPDATE qxx_pro_report_template t
JOIN (
    SELECT factory_id, process_name, MIN(process_id) AS process_id
    FROM qxx_pro_process
    WHERE del_flag = '0' AND enable_flag = '1'
      AND process_name IN ('印刷', '制袋')
    GROUP BY factory_id, process_name
) p ON p.factory_id = t.factory_id AND p.process_name = t.process_name
SET t.process_id = p.process_id,
    t.process_name = p.process_name
WHERE t.template_id IN (900001, 900002);
