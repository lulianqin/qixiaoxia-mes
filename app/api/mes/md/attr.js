import request from '@/utils/request'

/** 分类有效扩展属性（含继承、skuDimension、optionsJson） */
export function getEffAttrSchema(itemTypeId) {
  return request({ url: '/mes/md/itemtype/effAttrSchema/' + itemTypeId, method: 'get' })
}

/** 某分类某规格属性的选项 */
export function listSpecOptions(itemTypeId, attrId) {
  return request({ url: '/mes/md/itemSpecOption/list', method: 'get', params: { itemTypeId, attrId } })
}

/** 批量保存规格选项（整组替换） */
export function saveSpecOptions(data) {
  return request({ url: '/mes/md/itemSpecOption/batch', method: 'post', data })
}
