-- ============================================================
-- V231: AI 大模型调用参数补齐（系统管理 → 参数设置可配置）
--   V163 已提供 baseUrl / apiKey / model，这里补齐采样与请求参数，
--   DeepSeekClient 读取不到时回退代码默认值。
-- 全部语句幂等（WHERE NOT EXISTS）。
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-采样温度', 'mes.ai.temperature', '0.3', 'N', 'admin', NOW(), '0~2，越小越稳定；结构化抽取建议 0~0.3'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.temperature');

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-最大输出Token', 'mes.ai.maxTokens', '2048', 'N', 'admin', NOW(), '单次回答最大 token 数'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.maxTokens');

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-请求超时(秒)', 'mes.ai.timeoutSeconds', '90', 'N', 'admin', NOW(), '单次大模型请求超时时间'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.timeoutSeconds');
