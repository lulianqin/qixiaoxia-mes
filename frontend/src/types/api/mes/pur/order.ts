import type { PageDomain, BaseEntity } from "../../common";

export interface PurOrderQueryParams extends PageDomain {
  orderCode?: string;
  orderName?: string;
  vendorId?: number;
  vendorCode?: string;
  vendorName?: string;
  purchaseType?: string;
  status?: string;
  /** 状态多值筛选(查询专用):供选择器按业务语义默认筛选多个状态 */
  statusList?: string[];
}

export interface PurOrder extends BaseEntity {
  orderId: number;
  factoryId?: number;
  orderCode?: string;
  orderName?: string;
  /** 单据标题（导出/打印时作为文件与模板标题） */
  docTitle?: string;
  workorderCode?: string;
  vendorId?: number;
  vendorCode?: string;
  vendorName?: string;
  purchaseType?: string;
  orderDate?: string;
  expectedDate?: string;
  purchaser?: string;
  approver?: string;
  totalQuantity?: number;
  receivedQuantity?: number;
  totalAmount?: number;
  currency?: string;
  sourceOrderCode?: string;
  /** 送货地址 */
  deliveryAddress?: string;
  status?: string;
  /** 订单明细行（详情接口返回） */
  lines?: PurOrderLine[];
}

/** 采购订单明细行 */
export interface PurOrderLine extends BaseEntity {
  lineId?: number;
  orderId?: number;
  itemCode?: string;
  itemName?: string;
  /** 产品名称（开单页逐行录入，可为多行文本） */
  productName?: string;
  /** 关联工序 */
  processId?: number;
  processCode?: string;
  processName?: string;
  specification?: string;
  unitOfMeasure?: string;
  unitName?: string;
  quantityOrdered?: number;
  quantityReceived?: number;
  unitPrice?: number;
  amount?: number;
  taxRate?: number;
  /** 扩展属性（品牌 BRAND 等） */
  lineAttrs?: Record<string, any>;
  expectedDate?: string;
  status?: string;
}
