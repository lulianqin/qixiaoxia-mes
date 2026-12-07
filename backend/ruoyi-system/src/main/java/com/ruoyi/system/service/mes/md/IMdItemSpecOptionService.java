package com.ruoyi.system.service.mes.md;

import java.util.List;
import com.ruoyi.system.domain.mes.md.MdItemSpecOption;
import com.ruoyi.system.domain.mes.md.SpecOptionBatchParam;

/**
 * 物料规格选项字典 Service。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
public interface IMdItemSpecOptionService
{
    /** 按分类+属性查询选项 */
    List<MdItemSpecOption> selectByTypeAndAttr(Long itemTypeId, Long attrId, String enableFlag);

    /** 批量保存（先删后插，自动去重/去空） */
    int saveBatch(SpecOptionBatchParam param);

    /** 新增单个选项 */
    int insertMdItemSpecOption(MdItemSpecOption option);

    /** 修改选项 */
    int updateMdItemSpecOption(MdItemSpecOption option);

    /** 按ID删除 */
    int deleteByIds(Long[] optionIds);
}
