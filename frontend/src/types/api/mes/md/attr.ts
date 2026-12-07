/**
 * 物料分类动态扩展属性 - 类型定义
 */

/** 属性类型（历史字段，新数据以 widgetType 为准） */
export type AttrType = 'TEXT' | 'NUMBER' | 'SELECT' | 'BOOL' | 'DATE'

/** 控件类型 */
export type WidgetType = 'TEXT' | 'TEXTAREA' | 'NUMBER' | 'DATE' | 'SELECT' | 'MULTI_SELECT' | 'BOOL' | 'IMAGE' | 'FILE'

/** 属性域：产品属性 / 生产（流转单）属性 / 单据属性 */
export type AttrScope = 'PRODUCT' | 'PRODUCTION' | 'DOC'

/** 属性字典（全局定义） */
export interface MdAttrDef {
  attrId?: number
  factoryId?: number
  attrCode: string
  attrName: string
  attrType: AttrType
  /** 属性域 */
  attrScope?: AttrScope
  /** 控件类型 */
  widgetType?: WidgetType
  attrUnit?: string
  /** SELECT 类型的可选值（JSON 字符串，如 '["锯齿口","平口"]'） */
  optionsJson?: string
  sortOrder?: number
  enableFlag?: string
  remark?: string
  /** 前端解析后的 SELECT 选项 */
  options?: string[]
}

/** 分类-属性绑定（含继承查询时的关联字段） */
export interface MdItemTypeAttr {
  id?: number
  factoryId?: number
  itemTypeId?: number
  attrId: number
  required?: string
  /** 是否参与 SKU 身份（1-是，0-否） */
  skuDimension?: string
  sortOrder?: number
  enableFlag?: string
  // 关联 attr_def 带出
  attrCode?: string
  attrName?: string
  attrType?: AttrType
  attrScope?: AttrScope
  widgetType?: WidgetType
  attrUnit?: string
  optionsJson?: string
  /** 继承深度：0=本类绑定，>0=继承自祖先 */
  inheritDepth?: number
}

/** 保存绑定的请求体 */
export interface SaveAttrBindRequest {
  typeId: number
  binds: Array<Pick<MdItemTypeAttr, 'attrId' | 'required' | 'skuDimension' | 'sortOrder' | 'enableFlag'>>
}

/** 规格选项 */
export interface MdItemSpecOption {
  optionId?: number
  factoryId?: number
  itemTypeId?: number
  attrId?: number
  optionValue: string
  sortOrder?: number
  enableFlag?: string
  remark?: string
}
