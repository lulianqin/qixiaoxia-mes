import { PageDomain, BaseEntity } from "@/types/api/common"

export interface WmStorageAreaQueryParams extends PageDomain {
  areaCode?: string
  areaName?: string
  locationCode?: string
  locationName?: string
  warehouseCode?: string
  /** 库位ID（按库位反查库区） */
  locationId?: number
}

export interface WmStorageArea extends BaseEntity {
  areaId: number
  factoryId?: number
  areaCode?: string
  areaName?: string
  locationId?: number
  locationCode?: string
  locationName?: string
  warehouseId?: number
  warehouseCode?: string
  warehouseName?: string
  maxVolume?: number
  maxWeight?: number
  enableFlag?: string
}