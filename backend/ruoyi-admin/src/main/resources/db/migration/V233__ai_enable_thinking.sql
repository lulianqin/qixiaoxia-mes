-- ============================================================
-- V233: AI 快速模式开关（千问关闭深度思考）
--   mes.ai.enableThinking = false 时请求体带 enable_thinking=false，
--   qwen3.8-flash 抽取耗时可由约 10s 降到约 2s。
--   留空则不传该参数，兼容 DeepSeek 等不支持该字段的厂商。
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-深度思考', 'mes.ai.enableThinking', 'false', 'N', 'admin', NOW(), 'true开启/false关闭/留空不传；千问关闭后响应更快'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.enableThinking');

UPDATE sys_config
SET config_value = 'false',
    update_by = 'admin', update_time = NOW(),
    remark = 'true开启/false关闭/留空不传；千问关闭后响应更快'
WHERE config_key = 'mes.ai.enableThinking';
