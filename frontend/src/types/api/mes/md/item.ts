import type { PageDomain, BaseEntity } from "../../common";

/** 物料产品分页查询参数 */
export interface ItemQueryParams extends PageDomain {
  itemCode?: string;
  itemName?: string;
  itemTypeId?: number;
  specification?: string;
  enableFlag?: string;
  /** 产品类型筛选：spu=标准产品(parent_id=0) | variant=变体(parent_id>0) */
  parentIdFilter?: string;
  /** 按父产品精确查询子规格（树形懒加载用） */
  parentId?: number;
  /** 仅查询未分类物料（item_type_id 为空或 0） */
  uncategorized?: boolean;
}

/** 物料产品信息 */
export interface MdItem extends BaseEntity {
  itemId?: number;
  factoryId?: number;
  itemCode?: string;
  itemName?: string;
  specification?: string;
  /** 物料主图 */
  imageUrl?: string;
  unitOfMeasure?: string;
  unitName?: string;
  unit2?: string;
  unit2Name?: string;
  conversionRate?: number;
  itemTypeId?: number;
  itemTypeCode?: string;
  itemTypeName?: string;
  parentId?: number;
  /** 父产品编码（变体物料查询时后端带出，只读） */
  parentItemCode?: string;
  /** 父产品名称（变体物料查询时后端带出，只读） */
  parentItemName?: string;
  productSize?: string;
  packageSpec?: string;
  printingReq?: string;
  enableFlag?: string;
  safeStockFlag?: string;
  minStock?: number;
  maxStock?: number;
  alertStock?: number;
  highValue?: string;
  batchFlag?: string;
  /** 默认采购价(元/主单位)，供应商未维护报价时兜底 */
  defaultPurchasePrice?: number;
  /** 默认税率(%) */
  defaultTaxRate?: number;
  /** 扩展属性(扁平JSON {attrCode:value})，分类驱动的动态属性 */
  extAttrs?: Record<string, any>;
  /**
   * 实物件管理模式（非物料表字段，建档时传给后端写入 qxx_md_item_batch_config.instance_flag）：
   * 0 只记总量 / 1 强制逐件 / 2 自动单实例。不传则用分类默认实例模式。
   */
  instanceFlag?: string;
  /** 子规格数量（SPU 行返回） */
  variantCount?: number;
  /** 是否还有子节点（前端树形懒加载标记） */
  hasChildren?: boolean;
}
