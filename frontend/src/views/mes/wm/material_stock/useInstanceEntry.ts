import { ref, computed, watch } from 'vue'
import { getBatchConfigByItemId } from '@/api/mes/md/batchconfig'

/**
 * 库存新增的实例录入状态。
 * 物料级 instance_flag 决定模式：0 不建实例 / 1 强制逐件 / 2 自动单实例（不录件则后端补 1 件）。
 */
export function useInstanceEntry(form: any, isEdit: () => boolean) {
  const visible = ref(false)
  const rows = ref<any[]>([])
  const mode = ref('0')
  const tracked = computed(() => mode.value !== '0')
  const total = computed(() => Number(
    rows.value.reduce((s: number, r: any) => s + (Number(r.instanceQuantity) || 0), 0).toFixed(4)
  ))

  function loadFlag(itemId?: number | null) {
    mode.value = '0'
    rows.value = []
    if (!itemId || isEdit()) return
    getBatchConfigByItemId(itemId).then((r: any) => {
      const flag = r?.data?.instanceFlag
      if (flag !== '1' && flag !== '2') return
      mode.value = flag
      rows.value = [{ instanceCode: '', instanceQuantity: Number(form.quantityOnhand) || null }]
    }).catch(() => {})
  }

  watch(() => form.itemId, (id) => loadFlag(id), { immediate: true })

  /** 逐件弹窗确定：回写库存总量与件数（后端仍以各件合计为准） */
  function onConfirm(list: any[]) {
    rows.value = list
    form.quantityOnhand = total.value
    form.quantityOnhand2 = list.length
  }

  /** 提交前校验：只有「强制逐件」必须录件，「自动单实例」不录则由后端补 1 件 */
  function validate(): string | null {
    if (mode.value !== '1') return null
    return rows.value.some((r: any) => Number(r.instanceQuantity) > 0)
      ? null : '该物料已开启强制逐件管理，请按卷/件录入'
  }

  /** 转后端入参：数量用 originalQuantity（实例原始数量）；无有效行时返回空数组，由后端按模式处理 */
  function toPayload() {
    return rows.value
      .filter((r: any) => Number(r.instanceQuantity) > 0)
      .map((r: any) => ({ instanceCode: r.instanceCode || undefined, originalQuantity: Number(r.instanceQuantity) }))
  }

  return { visible, rows, mode, tracked, total, onConfirm, validate, toPayload, load: loadFlag }
}
