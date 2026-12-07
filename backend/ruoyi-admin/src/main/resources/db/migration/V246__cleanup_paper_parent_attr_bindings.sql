-- =====================================================================
-- V246: 清理纸张父分类的遗留规格绑定
--
-- 背景：
--   PAPER_WIDTH / PAPER_WEIGHT / PAPER_SOURCE 原绑定在“纸张(RAW-PAPER)”上，
--   会继承给纸边、平张、灰板等所有纸张子分类。各子分类现在已按需直接绑定，
--   父级旧绑定会导致无关属性（空选项）出现在子分类表单里。
--
-- 处理：删除 RAW-PAPER 上的这三个遗留绑定；卷筒原纸在 RAW-PAPER-ROLL 上已有直接绑定。
-- =====================================================================

SET NAMES utf8mb4;

DELETE ta
  FROM qxx_md_item_type_attr ta
  JOIN qxx_md_item_type t ON t.item_type_id = ta.item_type_id
  JOIN qxx_md_attr_def d ON d.attr_id = ta.attr_id
 WHERE t.item_type_code = 'RAW-PAPER'
   AND d.attr_code IN ('PAPER_WIDTH', 'PAPER_WEIGHT', 'PAPER_SOURCE');
