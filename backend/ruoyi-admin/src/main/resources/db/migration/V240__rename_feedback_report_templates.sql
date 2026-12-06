-- ============================================================
-- V240：报工报表模板名称与三张固定报表对齐
-- ============================================================

SET NAMES utf8mb4;

UPDATE qxx_pro_report_template SET template_name = '印刷日报', description = '印刷机台日报：日期/班次/机台/订单/上机/退料/下机/损耗'
WHERE template_id = 900001;

UPDATE qxx_pro_report_template SET template_name = '制袋日报', description = '制袋机台日报：日期/班次/机台/收袋工/订单/上机/下机/超产'
WHERE template_id = 900002;

UPDATE qxx_pro_report_template SET template_name = '总表', description = '订单维度印刷/制袋产量与入库汇总'
WHERE template_id = 900003;
