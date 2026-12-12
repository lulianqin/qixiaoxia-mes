import type { PageDomain, BaseEntity } from "../../common";

/** 销售订单状态（五态主线 + CANCEL 链外） */
export type SalOrderStatus = 'PENDING_ACCEPT' | 'REJECTED' | 'CONFIRMED' | 'PRODUCING' | 'SHIPPED' | 'CLOSED' | 'CANCEL'

export interface SalOrderQueryParams extends PageDomain {
  orderCode?: string;
  orderName?: string;
  clientCode?: string;
  clientName?: string;
  clientOrderCode?: string;
  businessLine?: string;
  /** 订单类型：STANDARD=标品 SMALL_BATCH=小批量 GIFT=礼品 STOCK=备货订单 PLATE=制版（字典 mes_sal_order_type） */
  orderType?: string;
  status?: string;
  /** 多状态筛选（后端 List<String> 绑定，重复 statusList 参数） */
  statusList?: SalOrderStatus[];
  /** 是否在列表行内返回生产进度 progressPercent */
  includeProgress?: boolean;
  /** 订单来源：1=直接新增 2=CRM系统 3=ERP系统 */
  source?: number;
  /** 来源系统：MANUAL/CRM/ERP */
  sourceSystem?: string;
  /** ERP 单号 */
  externalOrderNo?: string;
}

export interface SalOrder extends BaseEntity {
  orderId?: number;
  factoryId?: number;
  orderCode?: string;
  orderName?: string;
  /** 供方主体（字典 sys_company，对应 ERP 采购单供方） */
  signCompany?: string;
  /** 需方主体（ERP 采购单需方名称，外部来源原样保存） */
  demanderName?: string;
  orderType?: string;
  /** 源订单类型（SRM 订单 Type：0未知 1新单 2翻单 3异常单 4打样） */
  sourceOrderType?: string;
  clientId?: number;
  clientCode?: string;
  clientName?: string;
  clientNick?: string;
  clientOrderCode?: string;
  salesperson?: string;
  businessLine?: string;
  sampleFlag?: string;
  /** 是否外发 Y/N */
  outsourceFlag?: string;
  /** 是否包装 Y/N */
  packageFlag?: string;
  /** 订单来源：1=直接新增 2=CRM系统 3=ERP系统 */
  source?: number;
  /** 来源系统：MANUAL/CRM/ERP */
  sourceSystem?: string;
  /** ERP 单号（采购单号） */
  externalOrderNo?: string;
  externalOrderId?: string;
  externalVersion?: number;
  /** 外部接单状态：PENDING/ACCEPTED/REJECTED */
  acceptStatus?: string;
  acceptTime?: string;
  rejectReason?: string;
  rejectBy?: string;
  rejectTime?: string;
  /** 回写ERP状态：PENDING/SUCCESS/FAILED */
  syncStatus?: string;
  syncTime?: string;
  orderDate?: string;
  requestDate?: string;
  totalAmount?: number;
  paymentMethod?: string;
  status?: SalOrderStatus;
  /** 生产进度百分比（includeProgress=true 时后端返回，0-100） */
  progressPercent?: number;
  /** 已派生未取消工单数（includeProgress=true 时后端返回；>0 时改/删隐藏） */
  workorderCount?: number;
  /** @deprecated 审核流已废弃，历史数据 */
  approveBy?: string;
  /** @deprecated 审核流已废弃，历史数据 */
  approveTime?: string;
  /** @deprecated 审核流已废弃，历史数据 */
  approveRemark?: string;
  lines?: SalOrderLine[];
  /** 生产备注（工单预填用） */
  productionRemark?: string;
}

export interface SalOrderLine extends BaseEntity {
  lineId?: number;
  factoryId?: number;
  orderId?: number;
  lineNo?: number;
  productId?: number;
  productCode?: string;
  /** 产品名称：外部单（ERP/SRM）为源单据名称 */
  productName?: string;
  /** MES 产品名称：外部单映射到的 MES 物料名称 */
  mesProductName?: string;
  /** 产品图片（ERP 下发，完整 URL） */
  productPhoto?: string;
  productSpc?: string;
  unitOfMeasure?: string;
  unitName?: string;
  quantity?: number;
  unitPrice?: number;
  lineAmount?: number;
  spacing?: string;
  productSize?: string;
  /** 材质（ERP 采购单来源订单明细 Material） */
  material?: string;
  /** 印刷（ERP 采购单来源订单明细 PrintingMode） */
  printingMode?: string;
  /** 工艺（ERP 采购单来源订单明细 ProcessTxt） */
  processTxt?: string;
  /** 「材质；印刷」合并值，保留兼容历史数据与产品建档 */
  printingReq?: string;
  ropeSpec?: string;
  packageReq?: string;
  shippingReq?: string;
  /** 绑定的产品-路线 record_id（开单按头维度自动带出，可手改）；null=显式清空 */
  routeProductId?: number | null;
  /** 路线编码快照 */
  routeCode?: string | null;
  /** 路线名称快照 */
  routeName?: string | null;
  requestDate?: string;
  /** 扩展属性(扁平JSON {attrCode:value})，分类驱动的动态属性快照 */
  lineAttrs?: Record<string, any>;
  /** 已转工单数量(后端计算) */
  quantityProduced?: number;
  /** 可转数量(后端计算) */
  quantityConvertible?: number;
}

export interface SalOrderCreateRequest {
  order: SalOrder;
  lines: SalOrderLine[];
}

export interface SalOrderToWorkorderRequest {
  lineId: number;
  quantity: number;
  workorderCode: string;
  workorderName?: string;
  requestDate?: string;
  routeProductId?: number;
  createSkuVariant?: boolean;
  skuCode?: string;
  skuName?: string;
  bomList?: any[];
  paramList?: any[];
  remark?: string;
}
