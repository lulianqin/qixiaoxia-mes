package com.ruoyi.system.service.mes.md.impl;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;
import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.mapper.mes.md.MdItemTypeMapper;
import com.ruoyi.system.service.mes.md.IMdItemBatchConfigService;
import com.ruoyi.system.service.mes.md.IMdItemService;
import com.ruoyi.system.service.mes.md.IMdItemTypeAttrService;
import com.ruoyi.system.service.mes.md.IMdItemTypeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 物料产品Service业务层处理（factory_id 由 FactoryIdInterceptor 自动注入）
 *
 * <p>扩展属性（纸张/纸袋/礼品盒等）已从原三张行业子表迁移为分类驱动的动态属性，
 * 存于 {@code qxx_md_item.ext_attrs}（JSON 扁平 {attrCode:value}），随主表 insert/update 一并持久化，
 * 不再需要子表联动的增删改。SPU 变体继承父物料的 ext_attrs。
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
@Service
public class MdItemServiceImpl implements IMdItemService
{
    private static final Logger log = LoggerFactory.getLogger(MdItemServiceImpl.class);

    @Autowired
    private MdItemMapper mdItemMapper;
    @Autowired
    private MdItemTypeMapper itemTypeMapper;
    @Autowired
    private IMdItemTypeService mdItemTypeService;
    @Autowired
    private IMdItemTypeAttrService mdItemTypeAttrService;
    @Autowired
    private IMdItemBatchConfigService mdItemBatchConfigService;

    @Override
    public List<MdItem> selectMdItemAllEnabled()
    {
        MdItem cond = new MdItem();
        cond.setEnableFlag("1");
        return mdItemMapper.selectMdItemList(cond);
    }

    @Override
    public List<MdItem> selectMdItemList(MdItem mdItem)
    {
        expandItemTypeFilter(mdItem);
        return mdItemMapper.selectMdItemList(mdItem);
    }

    /**
     * 将 itemTypeId 展开为「自身+所有子分类」的 itemTypeIds。
     * <p>该方法内部会查询一次数据库，**必须在 Controller 的 startPage() 之前调用**，
     * 否则 PageHelper 的分页参数会被这次查询消费掉，导致随后的列表查询不分页。
     * <p>幂等：展开后 itemTypeId 被置空，重复调用不会再次查库。
     */
    @Override
    public void expandItemTypeFilter(MdItem mdItem)
    {
        if (mdItem == null || Boolean.TRUE.equals(mdItem.getUncategorized())
                || mdItem.getItemTypeId() == null || mdItem.getItemTypeId() == 0)
        {
            return;
        }
        // 点击父分类时，展开为「自身+所有子分类」ID 列表，使子分类下的物料也能被查出
        List<Long> descendantIds = itemTypeMapper.selectDescendantIds(mdItem.getItemTypeId());
        // CTE 返回空说明该分类ID不存在，塞入-1使 IN(-1) 不命中任何记录（主键永不为负）
        mdItem.setItemTypeIds(descendantIds.isEmpty()
            ? Collections.singletonList(-1L) : descendantIds);
        mdItem.setItemTypeId(null);
    }

    @Override
    public MdItem selectMdItemById(Long itemId)
    {
        // ext_attrs 作为主表 JSON 列，由 MdItemMapper 的 resultMap + JsonMapTypeHandler 自动带出，无需手动 JOIN
        return mdItemMapper.selectMdItemById(itemId);
    }

    @Override
    public boolean checkItemCodeUnique(MdItem mdItem)
    {
        MdItem item = mdItemMapper.checkItemCodeUnique(mdItem);
        Long itemId = mdItem.getItemId() == null ? -1L : mdItem.getItemId();
        if (StringUtils.isNotNull(item) && item.getItemId().longValue() != itemId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    @Override
    @Transactional
    public int insertMdItem(MdItem mdItem)
    {
        mdItem.setCreateTime(DateUtils.getNowDate());

        // 兜底：根据 itemTypeCode 查询 itemTypeId（前端可能只传了 code，没传 id）
        resolveItemTypeId(mdItem);

        // SPU/变体继承逻辑：如果是变体（parentId>0），从父产品继承 itemType 信息 + 扩展属性
        // 注意：SPU 自身（parentId=0）即标准，不在此自动创建冗余"标准变体"
        if (mdItem.getParentId() != null && mdItem.getParentId() > 0)
        {
            MdItem parent = mdItemMapper.selectMdItemById(mdItem.getParentId());
            if (parent != null)
            {
                // 继承父产品的类型信息
                if (StringUtils.isEmpty(mdItem.getItemTypeCode()))
                    mdItem.setItemTypeCode(parent.getItemTypeCode());
                if (mdItem.getItemTypeId() == null || mdItem.getItemTypeId() == 0)
                    mdItem.setItemTypeId(parent.getItemTypeId());
                if (StringUtils.isEmpty(mdItem.getItemTypeName()))
                    mdItem.setItemTypeName(parent.getItemTypeName());
                // 继承单位
                if (StringUtils.isEmpty(mdItem.getUnitOfMeasure()))
                    mdItem.setUnitOfMeasure(parent.getUnitOfMeasure());
                if (StringUtils.isEmpty(mdItem.getUnitName()))
                    mdItem.setUnitName(parent.getUnitName());
                // 继承扩展属性（ext_attrs 已随 selectMdItemById 自动带出）
                if (mdItem.getExtAttrs() == null)
                    mdItem.setExtAttrs(parent.getExtAttrs());
            }
        }

        // 只有变体或身份维度已填满的独立物料才生成指纹；SPU（空规格模板）不生成，
        // 否则同分类多个 SPU 会因子集为空而撞唯一索引
        if (StringUtils.isEmpty(mdItem.getSpecFingerprint()) && shouldFingerprint(mdItem))
        {
            mdItem.setSpecFingerprint(buildSpecFingerprint(mdItem));
        }

        // 分类默认单位兜底：变体优先继承父物料，仍为空的字段才按分类（含父链继承）补默认值
        applyTypeUnitDefaults(mdItem);

        int rows = mdItemMapper.insertMdItem(mdItem);
        inheritInstanceMode(mdItem);
        return rows;
    }

    /**
     * 把分类有效默认单位（含父链继承）回填到新建物料；物料上显式填写的值优先。
     * 只影响新建，改分类默认值不会回写已有物料（与实例模式默认值口径一致）。
     */
    private void applyTypeUnitDefaults(MdItem mdItem)
    {
        if (mdItemTypeService == null || mdItem.getItemTypeId() == null
            || mdItem.getItemTypeId() <= 0)
        {
            return;
        }
        MdItemType defaults = mdItemTypeService.selectEffUnitDefaults(mdItem.getItemTypeId());
        fillUnitDefaults(mdItem, defaults);
    }

    /** 用分类默认值补齐物料上仍为空的单位字段，名称缺失时用编码兜底（unit_name 非空约束） */
    private void fillUnitDefaults(MdItem mdItem, MdItemType defaults)
    {
        if (defaults == null)
        {
            return;
        }
        if (StringUtils.isEmpty(mdItem.getUnitOfMeasure())
            && StringUtils.isNotEmpty(defaults.getDefaultUnitOfMeasure()))
        {
            mdItem.setUnitOfMeasure(defaults.getDefaultUnitOfMeasure());
            mdItem.setUnitName(StringUtils.isNotEmpty(defaults.getDefaultUnitName())
                ? defaults.getDefaultUnitName() : defaults.getDefaultUnitOfMeasure());
        }
        if (StringUtils.isEmpty(mdItem.getUnit2())
            && StringUtils.isNotEmpty(defaults.getDefaultUnit2()))
        {
            mdItem.setUnit2(defaults.getDefaultUnit2());
            mdItem.setUnit2Name(StringUtils.isNotEmpty(defaults.getDefaultUnit2Name())
                ? defaults.getDefaultUnit2Name() : defaults.getDefaultUnit2());
        }
        if (mdItem.getConversionRate() == null && defaults.getDefaultConversionRate() != null)
        {
            mdItem.setConversionRate(defaults.getDefaultConversionRate());
        }
    }

    /**
     * 按分类「默认实例模式」初始化物料级批次配置（仅新建时）。
     * 分类默认为 0 时不落配置行，保持「无配置 = 不建实例」的既有语义；
     * 之后运行时只认物料级 instance_flag，改分类不影响已有物料的库存语义。
     * <p>物料表单/库存新增页显式选择的模式优先于分类默认（含显式 0 覆盖分类的 1/2）。
     */
    private void inheritInstanceMode(MdItem mdItem)
    {
        if (mdItem.getItemId() == null || mdItem.getItemTypeId() == null
            || mdItem.getItemTypeId() <= 0)
        {
            return;
        }
        MdItemType type = itemTypeMapper.selectMdItemTypeById(mdItem.getItemTypeId());
        String flag = StringUtils.isNotEmpty(mdItem.getInstanceFlag())
            ? mdItem.getInstanceFlag() : (type == null ? null : type.getInstanceFlag());
        if (StringUtils.isEmpty(flag) || "0".equals(flag))
        {
            return;
        }
        if (mdItemBatchConfigService.selectMdItemBatchConfigByItemId(mdItem.getItemId()) != null)
        {
            return;
        }
        mdItemBatchConfigService.insertMdItemBatchConfig(newBatchConfig(mdItem.getItemId(), flag));
    }

    /** 新建物料级批次配置行：批次属性开关全关，只落实例模式 */
    private MdItemBatchConfig newBatchConfig(Long itemId, String instanceFlag)
    {
        MdItemBatchConfig config = new MdItemBatchConfig();
        config.setItemId(itemId);
        config.setProduceDateFlag("0");
        config.setExpireDateFlag("0");
        config.setRecptDateFlag("0");
        config.setVendorFlag("0");
        config.setWorkorderFlag("0");
        config.setLotNumberFlag("0");
        config.setQualityStatusFlag("0");
        config.setInstanceFlag(instanceFlag);
        config.setEnableFlag("1");
        return config;
    }

    /**
     * 库存新增页选择「实物件管理方式」后，把选择同步到物料的批次配置。
     * <p>由实例口径退回总量口径会让存量实物件与库存账脱钩，只允许在物料档案里改。
     */
    private void applyInstanceMode(Long itemId, String instanceFlag)
    {
        if (itemId == null || itemId <= 0 || StringUtils.isEmpty(instanceFlag))
        {
            return;
        }
        if (!"0".equals(instanceFlag) && !"1".equals(instanceFlag) && !"2".equals(instanceFlag))
        {
            return;
        }
        MdItemBatchConfig config = mdItemBatchConfigService.selectMdItemBatchConfigByItemId(itemId);
        String current = config == null || StringUtils.isEmpty(config.getInstanceFlag())
            ? "0" : config.getInstanceFlag();
        if (instanceFlag.equals(current))
        {
            return;
        }
        if ("0".equals(instanceFlag))
        {
            throw new ServiceException("该物料已开启实物件管理，如需改为按总量入库，请到「物料档案 - 基本信息 - 实物件管理」调整");
        }
        if (config == null)
        {
            mdItemBatchConfigService.insertMdItemBatchConfig(newBatchConfig(itemId, instanceFlag));
            return;
        }
        MdItemBatchConfig patch = new MdItemBatchConfig();
        patch.setConfigId(config.getConfigId());
        patch.setInstanceFlag(instanceFlag);
        mdItemBatchConfigService.updateMdItemBatchConfig(patch);
    }

    @Override
    @Transactional
    public MdItem findOrCreateSpecVariant(MdItem spec)
    {
        if (spec == null || spec.getParentId() == null || spec.getParentId() <= 0)
            throw new ServiceException("请选择产品大类(SPU)");
        MdItem parent = mdItemMapper.selectMdItemById(spec.getParentId());
        if (parent == null) throw new ServiceException("产品大类不存在");
        // 变体的分类固定继承父 SPU；身份维度按父分类的 sku_dimension 配置取
        spec.setItemTypeId(parent.getItemTypeId());
        spec.setItemTypeCode(parent.getItemTypeCode());
        spec.setItemTypeName(parent.getItemTypeName());
        validateIdentityAttrs(spec);
        fillVariantDefaults(spec, parent);
        String fingerprint = buildSpecFingerprint(spec);

        // 先按规格指纹精确命中（唯一索引，O(1)）
        MdItem fpQuery = new MdItem();
        fpQuery.setSpecFingerprint(fingerprint);
        MdItem hit = mdItemMapper.selectBySpecFingerprint(fpQuery);
        if (hit != null && isSameItem(hit, spec, true)) return hit;

        // 再按父 SPU 兜底匹配历史无指纹的兄弟变体
        boolean identityBased = !identityAttrs(parent.getItemTypeId()).isEmpty();
        MdItem query = new MdItem();
        query.setParentId(spec.getParentId());
        for (MdItem candidate : mdItemMapper.selectMdItemList(query))
        {
            if (isSameItem(candidate, spec, true)
                && (identityBased
                    || (normalize(candidate.getProductSize()).equals(normalize(spec.getProductSize()))
                        && valuesCompatible(candidate.getPrintingReq(), spec.getPrintingReq())
                        && valuesCompatible(candidate.getPackageSpec(), spec.getPackageSpec()))))
            {
                return candidate;
            }
        }
        spec.setSpecFingerprint(fingerprint);
        insertMdItem(spec);
        return spec;
    }

    @Override
    @Transactional
    public MdItem findOrCreateForStock(MdItem spec)
    {
        if (spec == null || StringUtils.isEmpty(spec.getItemName()))
            throw new ServiceException("物料名称不能为空");
        if (spec.getItemTypeId() == null || spec.getItemTypeId() <= 0)
            throw new ServiceException("请选择物料分类");
        MdItemType type = itemTypeMapper.selectMdItemTypeById(spec.getItemTypeId());
        if (type == null) throw new ServiceException("物料分类不存在");

        spec.setItemName(spec.getItemName().trim());
        spec.setItemTypeCode(type.getItemTypeCode());
        spec.setItemTypeName(type.getItemTypeName());
        validateIdentityAttrs(spec);

        // 手工新增：扩展属性严格比对（属性值或属性项变化即视为新物料）
        MdItem existed = matchItem(spec, true);
        if (existed != null)
        {
            // 命中已有物料：只回写「不参与唯一性判断」的字段（单位/换算率/装箱规格），
            // 唯一性字段（名称/分类/规格型号/产品尺寸/扩展属性）已参与匹配，命中即一致
            syncStockItemFields(existed, spec);
            // 仍按用户在本页选择的实物件管理方式同步批次配置
            applyInstanceMode(existed.getItemId(), spec.getInstanceFlag());
            return existed;
        }

        // 分类默认单位优先（含父链继承），整棵分类链都没配时才退回 PCS/个
        if (StringUtils.isEmpty(spec.getUnitOfMeasure()) && mdItemTypeService != null)
        {
            fillUnitDefaults(spec, mdItemTypeService.selectEffUnitDefaults(type.getItemTypeId()));
        }
        if (StringUtils.isEmpty(spec.getUnitOfMeasure())) spec.setUnitOfMeasure("PCS");
        if (StringUtils.isEmpty(spec.getUnitName())) spec.setUnitName("个");
        spec.setItemCode(generateStockItemCode(type));
        spec.setEnableFlag("1");
        spec.setCreateBy(SecurityUtils.getUsername());
        spec.setRemark("库存新增自动建档");
        insertMdItem(spec);
        // insertMdItem 已按分类默认值落配置，这里按本页选择覆盖（分类默认 0 且选了 0 时不动作）
        applyInstanceMode(spec.getItemId(), spec.getInstanceFlag());
        return spec;
    }

    /**
     * 库存新增命中已有物料时，把本页填写/修改的「非唯一性字段」回写到物料档案：
     * 主单位、辅助单位、换算率、装箱规格。
     * <p>只回写非空值，避免用户没填就把档案里的值清掉；
     * 名称/分类/规格型号/产品尺寸/扩展属性属于唯一性判据，变了就匹配不上、走新建，原物料不动。
     */
    private void syncStockItemFields(MdItem existed, MdItem spec)
    {
        MdItem patch = new MdItem();
        patch.setItemId(existed.getItemId());
        boolean dirty = false;

        if (StringUtils.isNotEmpty(spec.getUnitOfMeasure())
            && !spec.getUnitOfMeasure().equals(existed.getUnitOfMeasure()))
        {
            patch.setUnitOfMeasure(spec.getUnitOfMeasure());
            dirty = true;
        }
        if (StringUtils.isNotEmpty(spec.getUnitName()) && !spec.getUnitName().equals(existed.getUnitName()))
        {
            patch.setUnitName(spec.getUnitName());
            dirty = true;
        }
        if (StringUtils.isNotEmpty(spec.getUnit2()) && !spec.getUnit2().equals(existed.getUnit2()))
        {
            patch.setUnit2(spec.getUnit2());
            patch.setUnit2Name(spec.getUnit2Name());
            dirty = true;
        }
        else if (StringUtils.isNotEmpty(spec.getUnit2Name())
            && !spec.getUnit2Name().equals(existed.getUnit2Name()))
        {
            patch.setUnit2Name(spec.getUnit2Name());
            dirty = true;
        }
        if (spec.getConversionRate() != null && (existed.getConversionRate() == null
            || spec.getConversionRate().compareTo(existed.getConversionRate()) != 0))
        {
            patch.setConversionRate(spec.getConversionRate());
            dirty = true;
        }
        if (StringUtils.isNotEmpty(spec.getPackageSpec())
            && !normalize(spec.getPackageSpec()).equals(normalize(existed.getPackageSpec())))
        {
            patch.setPackageSpec(spec.getPackageSpec());
            dirty = true;
        }
        if (!dirty) return;

        patch.setUpdateBy(SecurityUtils.getUsername());
        patch.setUpdateTime(DateUtils.getNowDate());
        mdItemMapper.updateMdItem(patch);
        // 返回值要带最新值：调用方会用它落库存记录的物料快照字段
        if (patch.getUnitOfMeasure() != null) existed.setUnitOfMeasure(patch.getUnitOfMeasure());
        if (patch.getUnitName() != null) existed.setUnitName(patch.getUnitName());
        if (patch.getUnit2() != null) existed.setUnit2(patch.getUnit2());
        if (patch.getUnit2Name() != null) existed.setUnit2Name(patch.getUnit2Name());
        if (patch.getConversionRate() != null) existed.setConversionRate(patch.getConversionRate());
        if (patch.getPackageSpec() != null) existed.setPackageSpec(patch.getPackageSpec());
    }

    @Override
    public boolean isSameItem(MdItem a, MdItem b) { return isSameItem(a, b, false); }
    @Override
    public boolean isSameItem(MdItem a, MdItem b, boolean strictAttrs)
    {
        if (a == null || b == null) return false;
        if (a.getItemId() != null && a.getItemId().equals(b.getItemId())) return true;
        // 分类/父产品：双方都有值时才要求一致，避免外部单据没带分类导致匹配失败
        if (hasType(a) && hasType(b) && !a.getItemTypeId().equals(b.getItemTypeId())) return false;
        if (hasParent(a) && hasParent(b) && !a.getParentId().equals(b.getParentId())) return false;

        // 分类配置了身份维度（sku_dimension=1）时，只用身份维度判定是否同一 SKU。
        // 规格型号/名称/供应商/分切厂/用途等非身份信息不参与，避免同规格裂成多个物料。
        List<MdItemTypeAttr> identity = identityAttrs(a);
        if (identity.isEmpty()) identity = identityAttrs(b);
        if (!identity.isEmpty())
        {
            for (MdItemTypeAttr attr : identity)
            {
                String va = attrText(a.getExtAttrs(), attr.getAttrCode());
                String vb = attrText(b.getExtAttrs(), attr.getAttrCode());
                if (strictAttrs ? !va.equals(vb) : (!va.isEmpty() && !vb.isEmpty() && !va.equals(vb)))
                {
                    return false;
                }
            }
            return true;
        }

        // 未配置身份维度：沿用旧口径（名称/规格型号/产品尺寸 + 全部扩展属性）
        if (StringUtils.isNotEmpty(a.getItemName()) && StringUtils.isNotEmpty(b.getItemName())
            && !normalize(a.getItemName()).equals(normalize(b.getItemName()))) return false;
        if (!normalize(a.getSpecification()).equals(normalize(b.getSpecification()))) return false;
        if (!normalize(a.getProductSize()).equals(normalize(b.getProductSize()))) return false;
        return strictAttrs
            ? attrsKey(a.getExtAttrs()).equals(attrsKey(b.getExtAttrs()))
            : attrsCompatible(a.getExtAttrs(), b.getExtAttrs());
    }

    @Override
    public MdItem matchItem(MdItem spec) { return matchItem(spec, false); }

    @Override
    public MdItem matchItem(MdItem spec, boolean strictAttrs)
    {
        if (spec == null) return null;
        // 1. 编码精确匹配
        String code = StringUtils.isNotEmpty(spec.getItemCode()) ? spec.getItemCode().trim() : null;
        if (code != null)
        {
            MdItem codeQuery = new MdItem();
            codeQuery.setItemCode(code);
            for (MdItem candidate : mdItemMapper.selectMdItemList(codeQuery))
            {
                if (code.equals(candidate.getItemCode())) return candidate;
            }
        }
        // 2. 配置身份维度时，优先用规格指纹精确命中；再按分类兜底匹配历史无指纹物料
        List<MdItemTypeAttr> identity = identityAttrs(spec.getItemTypeId());
        MdItem query = new MdItem();
        if (!identity.isEmpty())
        {
            if (shouldFingerprint(spec))
            {
                MdItem fpQuery = new MdItem();
                fpQuery.setSpecFingerprint(buildSpecFingerprint(spec));
                MdItem hit = mdItemMapper.selectBySpecFingerprint(fpQuery);
                if (hit != null && isSameItem(hit, spec, strictAttrs)) return hit;
            }
            query.setItemTypeId(spec.getItemTypeId());
        }
        else if (StringUtils.isNotEmpty(spec.getItemName()))
        {
            query.setItemName(spec.getItemName().trim());
        }
        else if (StringUtils.isNotEmpty(spec.getSpecification()))
        {
            query.setSpecification(spec.getSpecification().trim());
        }
        else
        {
            return null;
        }
        for (MdItem candidate : mdItemMapper.selectMdItemList(query))
        {
            if (isSameItem(candidate, spec, strictAttrs)) return candidate;
        }
        return null;
    }

    /** 文本规范化：去空白、全角转半角、小写、数字间的 x/× 统一为 * */
    private String normalize(String value)
    {
        if (value == null) return "";
        String text = Normalizer.normalize(value.trim(), Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT)
            .replaceAll("(?<=\\d)\\s*[x×✕✖]\\s*(?=\\d)", "*");
        return text.replaceAll("\\s+", "");
    }

    private boolean hasType(MdItem item) { return item.getItemTypeId() != null && item.getItemTypeId() > 0; }

    private boolean hasParent(MdItem item) { return item.getParentId() != null && item.getParentId() > 0; }

    /** 扩展属性兼容：只比较双方都有的 key，值不同则不匹配，缺一方不视为冲突 */
    private boolean attrsCompatible(Map<String, Object> a, Map<String, Object> b)
    {
        if (a == null || b == null) return true;
        for (Map.Entry<String, Object> e : a.entrySet())
        {
            if (!b.containsKey(e.getKey())) continue;
            String va = attrValue(e.getValue());
            String vb = attrValue(b.get(e.getKey()));
            if (!va.isEmpty() && !vb.isEmpty() && !va.equals(vb)) return false;
        }
        return true;
    }

    /** 扩展属性规范化：按 key 排序、忽略空值，数组按逗号连接，用于严格比对 */
    private String attrsKey(Map<String, Object> attrs)
    {
        if (attrs == null || attrs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> e : new TreeMap<>(attrs).entrySet())
        {
            String text = attrValue(e.getValue());
            if (text.isEmpty()) continue;
            sb.append(e.getKey()).append('=').append(text).append(';');
        }
        return sb.toString();
    }

    private String attrValue(Object v)
    {
        if (v == null) return "";
        String text = v instanceof Collection<?> c
            ? c.stream().map(String::valueOf).collect(Collectors.joining(","))
            : String.valueOf(v);
        return text.trim();
    }

    /** 可选字段比较：任一方为空视为未提供，不构成差异 */
    private boolean valuesCompatible(String a, String b)
    {
        String na = nullToEmpty(a).trim();
        String nb = nullToEmpty(b).trim();
        return na.isEmpty() || nb.isEmpty() || na.equals(nb);
    }

    private String generateStockItemCode(MdItemType type)
    {
        String prefix = StringUtils.isEmpty(type.getItemTypeCode()) ? "ITEM"
            : type.getItemTypeCode().toUpperCase().replaceAll("[^A-Z0-9-]", "");
        if (prefix.length() > 20) prefix = prefix.substring(0, 20);
        return prefix + "-" + DateUtils.dateTimeNow("yyyyMMddHHmmssSSS");
    }

    /**
     * 规格指纹：SPU + 身份维度（sku_dimension=1）的 SHA-256。
     * <p>供应商、分切厂、用途等库存属性不进入指纹；分类未配置身份维度时回退旧口径。
     */
    private String buildSpecFingerprint(MdItem spec)
    {
        StringBuilder sb = new StringBuilder();
        Long parentId = spec.getParentId() == null ? 0L : spec.getParentId();
        sb.append(parentId).append('|');
        List<MdItemTypeAttr> identity = identityAttrs(spec.getItemTypeId());
        if (!identity.isEmpty())
        {
            for (MdItemTypeAttr attr : identity)
            {
                sb.append(attr.getAttrCode()).append('=')
                  .append(attrText(spec.getExtAttrs(), attr.getAttrCode())).append(';');
            }
            return sha256(sb.toString());
        }
        sb.append(nullToEmpty(spec.getProductSize())).append('|')
          .append(nullToEmpty(spec.getPrintingReq())).append('|')
          .append(nullToEmpty(spec.getPackageSpec())).append('|')
          .append(nullToEmpty(spec.getSpecification()));
        if (spec.getExtAttrs() != null) {
            for (Map.Entry<String, Object> e : new TreeMap<>(spec.getExtAttrs()).entrySet()) {
                sb.append('|').append(e.getKey()).append('=').append(e.getValue());
            }
        }
        return sha256(sb.toString());
    }

    /** 身份维度中标记为“必填”的属性必须填写；非必填身份维度允许为空 */
    private void validateIdentityAttrs(MdItem spec)
    {
        List<MdItemTypeAttr> identity = identityAttrs(spec.getItemTypeId());
        for (MdItemTypeAttr attr : identity)
        {
            if ("1".equals(attr.getRequired())
                && StringUtils.isEmpty(attrText(spec.getExtAttrs(), attr.getAttrCode())))
            {
                throw new ServiceException("规格属性[" + attr.getAttrName() + "]不能为空");
            }
        }
    }

    /** 取某分类的有效身份维度（sku_dimension=1），按分类配置顺序 */
    private List<MdItemTypeAttr> identityAttrs(Long itemTypeId)
    {
        if (itemTypeId == null || itemTypeId <= 0 || mdItemTypeAttrService == null)
        {
            return Collections.emptyList();
        }
        List<MdItemTypeAttr> schema =
            mdItemTypeAttrService.selectEffAttrSchema(SecurityUtils.getFactoryId(), itemTypeId);
        if (schema == null || schema.isEmpty())
        {
            return Collections.emptyList();
        }
        return schema.stream()
            .filter(a -> "1".equals(a.getSkuDimension()) && StringUtils.isNotEmpty(a.getAttrCode()))
            .collect(Collectors.toList());
    }

    private List<MdItemTypeAttr> identityAttrs(MdItem item)
    {
        return item == null ? Collections.emptyList() : identityAttrs(item.getItemTypeId());
    }

    /** 从 ext_attrs 取属性值并规范化；缺失返回空串 */
    private String attrText(Map<String, Object> attrs, String attrCode)
    {
        if (attrs == null || StringUtils.isEmpty(attrCode)) return "";
        return attrValue(attrs.get(attrCode));
    }

    /** 由身份维度拼装展示规格，如 联盛/925mm/120g */
    private String buildSpecification(MdItem spec, List<MdItemTypeAttr> identity)
    {
        StringBuilder sb = new StringBuilder();
        for (MdItemTypeAttr attr : identity)
        {
            String value = attrText(spec.getExtAttrs(), attr.getAttrCode());
            if (value.isEmpty()) continue;
            if (sb.length() > 0) sb.append('/');
            sb.append(value);
            String unit = attr.getAttrUnit();
            if (StringUtils.isNotEmpty(unit) && !value.endsWith(unit)) sb.append(unit);
        }
        return sb.toString();
    }

    private void fillVariantDefaults(MdItem spec, MdItem parent)
    {
        // 身份维度存在时，规格展示串由维度自动拼装，避免手填造成同规格不同字面量
        List<MdItemTypeAttr> identity = identityAttrs(parent.getItemTypeId());
        if (!identity.isEmpty())
        {
            String generated = buildSpecification(spec, identity);
            if (StringUtils.isNotEmpty(generated)) spec.setSpecification(generated);
        }
        if (StringUtils.isEmpty(spec.getItemCode())) {
            String base = StringUtils.isNotEmpty(parent.getItemCode()) ? parent.getItemCode() : "ITEM";
            if (base.length() > 48) base = base.substring(0, 48);
            spec.setItemCode(base + "-V" + Long.toString(System.currentTimeMillis(), 36).toUpperCase());
        }
        if (StringUtils.isEmpty(spec.getItemName())) {
            String name = parent.getItemName() + (StringUtils.isNotEmpty(spec.getSpecification())
                    ? " " + spec.getSpecification() : "");
            spec.setItemName(name.length() > 255 ? name.substring(0, 255) : name);
        }
        if (StringUtils.isEmpty(spec.getUnitOfMeasure())) spec.setUnitOfMeasure(parent.getUnitOfMeasure());
        if (StringUtils.isEmpty(spec.getUnitName())) spec.setUnitName(parent.getUnitName());
        if (spec.getEnableFlag() == null) spec.setEnableFlag("1");
        if (spec.getBatchFlag() == null) spec.setBatchFlag(parent.getBatchFlag());
    }

    private String nullToEmpty(String v) { return v == null ? "" : v.trim(); }

    private String sha256(String text)
    {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new ServiceException("规格指纹计算失败：" + e.getMessage());
        }
    }

    /** 根据 itemTypeCode 查表补全 itemTypeId（前端可能只传了 code 没传 id） */
    private void resolveItemTypeId(MdItem item)
    {
        if ((item.getItemTypeId() == null || item.getItemTypeId() == 0)
            && StringUtils.isNotEmpty(item.getItemTypeCode()))
        {
            com.ruoyi.system.domain.mes.md.MdItemType query = new com.ruoyi.system.domain.mes.md.MdItemType();
            query.setItemTypeCode(item.getItemTypeCode());
            com.ruoyi.system.domain.mes.md.MdItemType type = itemTypeMapper.checkItemTypeCodeUnique(query);
            if (type != null)
            {
                item.setItemTypeId(type.getItemTypeId());
                if (StringUtils.isEmpty(item.getItemTypeName()))
                    item.setItemTypeName(type.getItemTypeName());
            }
        }
    }

    @Override
    @Transactional
    public int updateMdItem(MdItem mdItem)
    {
        resolveItemTypeId(mdItem);
        recomputeFingerprint(mdItem);
        mdItem.setUpdateTime(DateUtils.getNowDate());
        int rows = mdItemMapper.updateMdItem(mdItem);
        // 物料档案里调整实物件管理方式：直接落物料级批次配置（允许任意方向切换）
        syncItemInstanceMode(mdItem.getItemId(), mdItem.getInstanceFlag());
        return rows;
    }

    /** 修改物料时重算规格指纹：身份维度变化后必须同步，否则同规格查重失效 */
    private void recomputeFingerprint(MdItem mdItem)
    {
        if (mdItem == null || mdItem.getItemId() == null) return;
        MdItem existing = mdItemMapper.selectMdItemById(mdItem.getItemId());
        if (existing == null) return;
        Long typeId = mdItem.getItemTypeId() != null && mdItem.getItemTypeId() > 0
            ? mdItem.getItemTypeId() : existing.getItemTypeId();
        if (identityAttrs(typeId).isEmpty()) return;

        MdItem merged = new MdItem();
        merged.setParentId(mdItem.getParentId() != null ? mdItem.getParentId() : existing.getParentId());
        merged.setItemTypeId(typeId);
        merged.setProductSize(mdItem.getProductSize() != null ? mdItem.getProductSize() : existing.getProductSize());
        merged.setPrintingReq(mdItem.getPrintingReq() != null ? mdItem.getPrintingReq() : existing.getPrintingReq());
        merged.setPackageSpec(mdItem.getPackageSpec() != null ? mdItem.getPackageSpec() : existing.getPackageSpec());
        merged.setSpecification(mdItem.getSpecification() != null ? mdItem.getSpecification() : existing.getSpecification());
        merged.setExtAttrs(mdItem.getExtAttrs() != null ? mdItem.getExtAttrs() : existing.getExtAttrs());
        if (!shouldFingerprint(merged)) return;
        mdItem.setSpecFingerprint(buildSpecFingerprint(merged));
    }

    /**
     * 指纹生成条件：
     * 1) 变体（parentId>0）必生成；
     * 2) 独立物料要求“必填身份维度”已填，且至少有一个身份维度有值；
     *    全空视为 SPU 模板，不生成指纹，避免同分类多个 SPU 互撞。
     */
    private boolean shouldFingerprint(MdItem item)
    {
        if (item == null) return false;
        if (item.getParentId() != null && item.getParentId() > 0) return true;
        List<MdItemTypeAttr> identity = identityAttrs(item.getItemTypeId());
        if (identity.isEmpty()) return false;
        boolean anyValue = false;
        for (MdItemTypeAttr attr : identity)
        {
            boolean empty = StringUtils.isEmpty(attrText(item.getExtAttrs(), attr.getAttrCode()));
            if ("1".equals(attr.getRequired()) && empty) return false;
            if (!empty) anyValue = true;
        }
        return anyValue;
    }

    /**
     * 物料档案修改时同步实例模式到物料级批次配置。
     * <p>仅在携带 instanceFlag 时处理，不影响仅更新其他字段的调用；
     * 无配置行且选择总量口径时保持「无配置 = 不建实例」的既有语义。
     */
    private void syncItemInstanceMode(Long itemId, String instanceFlag)
    {
        if (itemId == null || itemId <= 0 || StringUtils.isEmpty(instanceFlag))
        {
            return;
        }
        if (!"0".equals(instanceFlag) && !"1".equals(instanceFlag) && !"2".equals(instanceFlag))
        {
            return;
        }
        MdItemBatchConfig config = mdItemBatchConfigService.selectMdItemBatchConfigByItemId(itemId);
        if (config == null)
        {
            if (!"0".equals(instanceFlag))
            {
                mdItemBatchConfigService.insertMdItemBatchConfig(newBatchConfig(itemId, instanceFlag));
            }
            return;
        }
        String current = StringUtils.isEmpty(config.getInstanceFlag()) ? "0" : config.getInstanceFlag();
        if (instanceFlag.equals(current))
        {
            return;
        }
        MdItemBatchConfig patch = new MdItemBatchConfig();
        patch.setConfigId(config.getConfigId());
        patch.setInstanceFlag(instanceFlag);
        mdItemBatchConfigService.updateMdItemBatchConfig(patch);
    }

    @Override
    @Transactional
    public int deleteMdItemById(Long itemId)
    {
        // ext_attrs 在主表，主表删即全删，无需级联清理子表
        return mdItemMapper.deleteMdItemById(itemId);
    }

    @Override
    @Transactional
    public int deleteMdItemByIds(Long[] itemIds)
    {
        return mdItemMapper.deleteMdItemByIds(itemIds);
    }

    @Override
    public String importItem(List<MdItem> itemList, boolean updateSupport, String operName)
    {
        if (itemList == null || itemList.isEmpty()) return "导入数据为空！";

        int success = 0, fail = 0;
        StringBuilder failMsg = new StringBuilder();

        for (MdItem item : itemList)
        {
            try
            {
                if (!checkItemCodeUnique(item))
                {
                    if (updateSupport)
                    {
                        MdItem exist = mdItemMapper.checkItemCodeUnique(item);
                        if (exist == null)
                        {
                            fail++;
                            failMsg.append("<br/>").append(item.getItemCode()).append("：编码已存在但查询失败");
                            continue;
                        }
                        item.setItemId(exist.getItemId());
                        updateMdItem(item);
                        success++;
                    }
                    else
                    {
                        fail++;
                        failMsg.append("<br/>").append(item.getItemCode()).append("：编码已存在");
                    }
                }
                else
                {
                    item.setCreateBy(operName);
                    insertMdItem(item);
                    success++;
                }
            }
            catch (Exception e)
            {
                fail++;
                failMsg.append("<br/>").append(item.getItemCode()).append("：").append(e.getMessage());
                log.error("导入物料失败: {}", item.getItemCode(), e);
            }
        }
        return "成功导入" + success + "条，失败" + fail + "条" + (fail > 0 ? failMsg.toString() : "");
    }
}
