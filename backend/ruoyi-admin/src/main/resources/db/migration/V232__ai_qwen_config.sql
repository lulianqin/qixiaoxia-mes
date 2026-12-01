-- ============================================================
-- V232: AI 大模型切换为千问 MaaS（OpenAI 兼容模式）
--   本地与服务器统一使用同一套接入参数。
--   说明：apiKey 为当前千问 MaaS 密钥，后续如需更换请在
--   「系统管理 → 参数设置」修改 mes.ai.apiKey，不要改本文件。
--   先确保配置项存在，再统一 UPDATE（sys_config.config_key 无唯一索引，不能靠 ON DUPLICATE）。
-- ============================================================

SET NAMES utf8mb4;

-- ══════════ 1. 确保配置项存在（幂等） ══════════
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-接口地址', 'mes.ai.baseUrl', 'https://ws-o48ff0iy89dwa119.cn-beijing.maas.aliyuncs.com/compatible-mode/v1', 'N', 'admin', NOW(), 'OpenAI 兼容 /chat/completions 服务地址'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.baseUrl');

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-API密钥', 'mes.ai.apiKey', '', 'N', 'admin', NOW(), '千问 MaaS API Key（为空时 AI 不可用）'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.apiKey');

INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT 'AI助手-模型', 'mes.ai.model', 'qwen3.8-flash', 'N', 'admin', NOW(), '对话模型名'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'mes.ai.model');

-- ══════════ 2. 统一更新为千问配置 ══════════
UPDATE sys_config
SET config_value = 'https://ws-o48ff0iy89dwa119.cn-beijing.maas.aliyuncs.com/compatible-mode/v1',
    update_by = 'admin', update_time = NOW(),
    remark = 'OpenAI 兼容 /chat/completions 服务地址（千问 MaaS）'
WHERE config_key = 'mes.ai.baseUrl';

UPDATE sys_config
SET config_value = 'sk-ws-H.XHLIDMR.I4IE.MEQCIFGGvsV4dyV-CqzkMnBmh3k0_tZOMRu0mwjB78dnNjFHAiAKguLzvi10QdU43aW_P6UpoAAWfdGZYR3SzcpNcO6XqA',
    update_by = 'admin', update_time = NOW(),
    remark = '千问 MaaS API Key（为空时 AI 不可用）'
WHERE config_key = 'mes.ai.apiKey';

UPDATE sys_config
SET config_value = 'qwen3.8-flash',
    update_by = 'admin', update_time = NOW(),
    remark = '对话模型名（千问 MaaS）'
WHERE config_key = 'mes.ai.model';
