import { ref, computed, watch } from 'vue'
import { getBatchConfigByItemId } from '@/api/mes/md/batchconfig'
import { listInstancesByStock } from '@/api/mes/wm/stock_instance'

/**
 * 库存新增/编辑的实物实例状态。
 * 物料级 instance_flag 决定模式：0 不建实例 / 1 强制逐件 / 2 自动单实例（不录件则后端补 1 件）。
 * 新增态允许在页面上手动选模式（新增物料时物料还没有批次配置），选过之后不再被物料配置覆盖；
 * 编辑态加载该库存桶下的在库件，可直接改各件剩余量、加件、删件（数量清 0 即删除）。
 */
export function useInstanceEntry(form: any, isEdit: () => boolean) {
  const visible = ref(false)
  const rows = ref<any[]>([])
  const mode = ref('0')
  const loading = ref(false)
  /** 用户在本页手动选过模式：物料配置异步返回时不再覆盖 */
  const modeTouched = ref(false)
  const tracked = computed(() => mode.value !== '0')
  const total = computed(() => Number(
    rows.value.reduce((s: number, r: any) => s + (Number(r.instanceQuantity) || 0), 0).toFixed(4)
  ))
  const pieceCount = computed(() => rows.value.filter((r: any) => Number(r.instanceQuantity) > 0).length)

  /** 请求序号：并发加载只认最后一次，避免先发后到把结果覆盖回旧数据 */
  let reqSeq = 0

  /** 新增态手动选模式（0 不建实例 / 1 强制逐件 / 2 自动单实例） */
  function setMode(m?: string | null) {
    modeTouched.value = true
    mode.value = m === '1' || m === '2' ? m : '0'
    if (!tracked.value) rows.value = []
  }

  function load(itemId?: number | null) {
    const seq = ++reqSeq
    rows.value = []
    // 编辑态：模式由物料配置决定，并回填该库存桶下的在库件
    if (isEdit()) {
      mode.value = '0'
      if (!itemId) return
      getBatchConfigByItemId(itemId).then((r: any) => {
        if (seq !== reqSeq) return
        const flag = r?.data?.instanceFlag
        if (flag !== '1' && flag !== '2') return
        mode.value = flag
        if (form.materialStockId) loadExisting(form.materialStockId, seq)
      }).catch(() => {})
      return
    }
    // 新增态：用户手动选过就保留选择，否则跟随所选物料的配置
    if (modeTouched.value) return
    mode.value = '0'
    if (!itemId) return
    getBatchConfigByItemId(itemId).then((r: any) => {
      if (seq !== reqSeq) return
      const flag = r?.data?.instanceFlag
      if (flag !== '1' && flag !== '2') return
      mode.value = flag
    }).catch(() => {})
  }

  function loadExisting(stockId: number, seq: number) {
    loading.value = true
    listInstancesByStock(stockId).then((r: any) => {
      if (seq !== reqSeq) return
      rows.value = (r.data || []).map((i: any) => ({
        instanceId: i.instanceId,
        instanceCode: i.instanceCode,
        instanceQuantity: Number(i.remainingQuantity) || 0,
        originalQuantity: Number(i.originalQuantity) || 0,
        status: i.status
      }))
    }).catch(() => { rows.value = [] })
      .finally(() => { loading.value = false })
  }

  // 换物料时重新跟随该物料配置（用户再选仍以选择为准）
  watch(() => form.itemId, (id: number | null | undefined) => {
    modeTouched.value = false
    load(id)
  }, { immediate: true })

  /** 逐件弹窗确定：回写库存总量与件数（后端仍以各件合计为准） */
  function onConfirm(list: any[]) {
    rows.value = list
    form.quantityOnhand = total.value
    form.quantityOnhand2 = pieceCount.value
  }

  /** 提交前校验：只有新增态的「强制逐件」必须录件，编辑态允许只改部分件 */
  function validate(): string | null {
    if (isEdit() || mode.value !== '1') return null
    return rows.value.some((r: any) => Number(r.instanceQuantity) > 0)
      ? null : '该物料已开启强制逐件管理，请按卷/件录入'
  }

  /**
   * 转后端入参：
   * 新增态 = 本次要建的件；编辑态 = 期望保留的完整清单（数量 0 的件由后端按删除处理）。
   */
  function toPayload() {
    if (isEdit()) {
      return rows.value
        .filter((r: any) => r.instanceId || Number(r.instanceQuantity) > 0)
        .map((r: any) => {
          const qty = Number(r.instanceQuantity) || 0
          // 新增件以「剩余数量」为准，原始数量同步为同一个值，避免两套口径打架
          const original = r.instanceId ? (Number(r.originalQuantity) || qty) : qty
          return {
            instanceId: r.instanceId,
            instanceCode: r.instanceCode || undefined,
            originalQuantity: original,
            remainingQuantity: qty
          }
        })
    }
    return rows.value
      .filter((r: any) => Number(r.instanceQuantity) > 0)
      .map((r: any) => ({ instanceCode: r.instanceCode || undefined, originalQuantity: Number(r.instanceQuantity) }))
  }

  /** 弹窗重新打开：清掉上次的手动选择，重新跟随物料配置 */
  function resetTouched() {
    modeTouched.value = false
  }

  return {
    visible, rows, mode, tracked, loading, total, pieceCount,
    setMode, resetTouched, onConfirm, validate, toPayload, load
  }
}
