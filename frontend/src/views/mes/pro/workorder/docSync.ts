/**
 * 生产工单单据同步 — 以工序配置为准计算差异。
 *
 * 安全原则：
 * - 只补「新增/缺失」的明细；
 * - 只删「本次工序配置中已移除」的明细，且仅限草稿单据；
 * - 供应商/开单类型变更只提示，不自动增删或迁移；
 * - 手工物料行（processId 为空）永不参与匹配。
 *
 * 本模块不依赖 Vue，便于单测。
 */

export type DocKind = 'PURCHASE' | 'PROCESS' | 'SLITTING'

export interface SyncContext {
  productName?: string | null
  unitOfMeasure?: string | null
  unitName?: string | null
  orderDate?: string | null
  purchaser?: string | null
  deliveryAddress?: string | null
  /** 原纸采购默认规格（生产属性「订单门幅」含单位） */
  rollWidthSpec?: string | null
  /** 原纸采购默认物料名称（生产属性「订单材质」） */
  orderMaterial?: string | null
}

/** 取生产属性已填值：按属性编码优先、属性名包含匹配，无值返回空串 */
export function resolveProductionAttr(productionAttrs: any[] | undefined,
  lineAttrs: Record<string, any> | undefined, attrCode: string, attrName: string): string {
  const attr = (productionAttrs || []).find((a: any) =>
    a?.attrCode === attrCode || String(a?.attrName || '').includes(attrName))
  const val = lineAttrs?.[attr?.attrCode || attrCode]
  return val === null || val === undefined ? '' : String(val).trim()
}

/** 生产属性「订单门幅」默认规格（含单位）；无订单门幅时回退「材料规格」；值里已带单位则不重复拼接 */
export function resolveRollWidthSpec(productionAttrs?: any[], lineAttrs?: Record<string, any>): string {
  const attr = (productionAttrs || []).find((a: any) =>
    a?.attrCode === 'ROLL_WIDTH' || String(a?.attrName || '').includes('订单门幅'))
  let text = resolveProductionAttr(productionAttrs, lineAttrs, 'ROLL_WIDTH', '订单门幅')
  if (!text) {
    // 无「订单门幅」属性时回退生产属性「材料规格」
    const specAttr = (productionAttrs || []).find((a: any) =>
      a?.attrCode === 'MATERIAL_SPEC' || String(a?.attrName || '').includes('材料规格'))
    text = resolveProductionAttr(productionAttrs, lineAttrs, 'MATERIAL_SPEC', '材料规格')
    if (!text) return ''
    const specUnit = String(specAttr?.attrUnit || '').trim()
    if (!specUnit || text.toLowerCase().includes(specUnit.toLowerCase())) return text
    return text + specUnit
  }
  const unit = String(attr?.attrUnit || 'mm').trim()
  if (!unit || text.toLowerCase().includes(unit.toLowerCase())) return text
  return text + unit
}

/** 制袋工序「材质及工艺」默认值：绳料规格 + 口部提拔 + 底板类型 + 口板类型 */
export function resolveBagCraft(productionAttrs?: any[], lineAttrs?: Record<string, any>): string {
  return [
    resolveProductionAttr(productionAttrs, lineAttrs, 'BAG_ROPE_SPEC', '绳料规格'),
    resolveProductionAttr(productionAttrs, lineAttrs, 'BAG_MOUTH_TYPE', '口部提拔'),
    resolveProductionAttr(productionAttrs, lineAttrs, 'BAG_BOTTOM_TYPE', '底板类型'),
    resolveProductionAttr(productionAttrs, lineAttrs, 'BAG_MOUTH_BOARD_TYPE', '口板类型')
  ].filter(Boolean).join('；')
}

export interface SyncAdditionGroup {
  kind: DocKind
  vendorId: any
  vendorCode?: string | null
  vendorName: string
  /** 追加到已有草稿单的下标；-1 表示新建单据 */
  docIndex: number
  docTitle: string
  orderCode: string
  lines: any[]
  /** 新建单据的单头（docIndex === -1 时使用） */
  docHeader?: any
}

export interface SyncRemovalGroup {
  kind: DocKind
  docIndex: number
  docTitle: string
  orderCode: string
  vendorName: string
  lineIndexes: number[]
  lines: Array<{ processName: string }>
  /** 明细删完后是否整单移除 */
  removeDoc: boolean
}

export interface SyncManualItem {
  processName: string
  reason: string
  docTitle?: string
  orderCode?: string
}

export interface DocSyncPlan {
  additions: SyncAdditionGroup[]
  removals: SyncRemovalGroup[]
  manual: SyncManualItem[]
  warnings: string[]
  stats: { addLines: number; addDocs: number; removeLines: number; removeDocs: number }
  isEmpty: boolean
}

/** 开单类型归一化：PURCHASE-采购单，SLITTING-分切单，其余-加工单 */
export function normDocType(t: any): DocKind {
  const v = String(t || '').toUpperCase()
  if (v === 'PURCHASE') return 'PURCHASE'
  if (v === 'SLITTING') return 'SLITTING'
  return 'PROCESS'
}

/**
 * 单据实际归属：分切单与加工单同存 processDocs，用 sourceType 区分。
 * 分切单在库里就是 sourceType=SLITTING 的外协单（走分切外协策略）。
 */
export function docKindOf(doc: any): DocKind {
  return String(doc?.sourceType || '').toUpperCase() === 'SLITTING' ? 'SLITTING' : 'PROCESS'
}

/** 工序是否分切：以工序主数据的业务类型为准，不看工序名称/编码 */
export function isSlittingRow(row: any): boolean {
  return String(row?.bizType || '').toUpperCase() === 'SLITTING'
}

/** 某类单据对应的前端数组（分切单与加工单共用 processDocs） */
function docsOfKind(kind: DocKind, purchaseDocs: any[], processDocs: any[]): any[] {
  return kind === 'PURCHASE' ? purchaseDocs : processDocs
}

/** 草稿单：页面新建（无 orderId）或状态为 DRAFT */
export function isDraftDoc(doc: any): boolean {
  if (!doc) return false
  if (!doc.orderId) return true
  return String(doc.status || 'DRAFT').toUpperCase() === 'DRAFT'
}

/** 已保存且非草稿：后端会原样保留，前端也应只读 */
export function isLockedDoc(doc: any): boolean {
  return !!doc?.orderId && String(doc.status || 'DRAFT').toUpperCase() !== 'DRAFT'
}

function kindLabel(kind: DocKind): string {
  if (kind === 'PURCHASE') return '采购单'
  return kind === 'SLITTING' ? '分切单' : '加工单'
}

function sameId(a: any, b: any): boolean {
  return String(a ?? '') === String(b ?? '')
}

function toId(v: any): number {
  const n = Number(v)
  return Number.isFinite(n) ? n : 0
}

function hasIssueData(doc: any): boolean {
  return Number(doc?.issueTotalQty || 0) > 0 || !!doc?.issueTime
}

function buildPurLine(row: any, ctx: SyncContext): any {
  const rawPaper = /原纸|原料/.test(String(row.processName || ''))
  return {
    // 采购的是工序服务（非库存物料），用负数伪物料ID避免同一单据内物料重复校验
    itemId: -Math.abs(toId(row.processId) || 1),
    itemCode: 'PROC-' + (row.processCode || row.processId),
    // 原纸工序：物料默认取生产属性「订单材质」
    itemName: rawPaper && ctx.orderMaterial ? ctx.orderMaterial : row.processName,
    productName: ctx.productName || '',
    specification: rawPaper ? (ctx.rollWidthSpec || '') : '',
    unitOfMeasure: ctx.unitOfMeasure || '',
    unitName: ctx.unitName || '',
    // 数量/单价以主工单「工序设置」版块为准，开单后仍可在单据中微调
    quantity: Number(row.planQty || 0),
    unitPrice: row.unitPrice,
    expectedDate: row.expectedDate,
    processId: row.processId,
    processCode: row.processCode,
    processName: row.processName,
    lineAttrs: {},
    remark: ''
  }
}

function buildProcLine(row: any, ctx: SyncContext): any {
  return {
    processId: row.processId,
    processCode: row.processCode,
    processName: row.processName,
    productName: ctx.productName || '',
    // 数量/单价以主工单「工序设置」版块为准，开单后仍可在单据中微调
    planQty: Number(row.planQty || 0),
    unitPrice: row.unitPrice,
    expectedDate: row.expectedDate,
    vendorId: row.vendorId,
    vendorCode: row.vendorCode,
    vendorName: row.vendorName,
    extAttrs: {},
    attrSchema: [],
    remark: ''
  }
}

function buildNewDocHeader(kind: DocKind, row: any, ctx: SyncContext): any {
  const title = `${row.vendorName || ''}${kind === 'PURCHASE' ? '采购单' : (kind === 'SLITTING' ? '分切单' : '加工单')}`
  if (kind === 'SLITTING') {
    // 分切单：外协单 + sourceType=SLITTING，母卷发料明细在发料环节或卡片里补录
    return {
      docTitle: title,
      sourceType: 'SLITTING',
      supplierType: 'OUTSIDE',
      vendorId: row.vendorId,
      vendorCode: row.vendorCode || '',
      vendorName: row.vendorName || '',
      orderDate: ctx.orderDate,
      purchaser: ctx.purchaser || '',
      deliveryAddress: ctx.deliveryAddress || '',
      remark: '',
      lines: [],
      issueLines: []
    }
  }
  if (kind === 'PURCHASE') {
    return {
      docTitle: title,
      vendorId: row.vendorId,
      vendorCode: row.vendorCode || '',
      vendorName: row.vendorName || '',
      purchaseType: 'OTHER',
      orderDate: ctx.orderDate,
      purchaser: ctx.purchaser || '',
      deliveryAddress: ctx.deliveryAddress || '',
      remark: '',
      lines: []
    }
  }
  return {
    docTitle: title,
    supplierType: 'OUTSIDE',
    vendorId: row.vendorId,
    vendorCode: row.vendorCode || '',
    vendorName: row.vendorName || '',
    orderDate: ctx.orderDate,
    purchaser: ctx.purchaser || '',
    deliveryAddress: ctx.deliveryAddress || '',
    remark: '',
    lines: []
  }
}

/** 计算同步计划（不改动传入数据） */
export function buildDocSyncPlan(args: {
  routeProcesses: any[]
  purchaseDocs: any[]
  processDocs: any[]
  loadedProcessIds?: Set<number> | number[]
  ctx: SyncContext
}): DocSyncPlan {
  const rows = args.routeProcesses || []
  const ctx = args.ctx || {}
  const loaded = args.loadedProcessIds instanceof Set
    ? args.loadedProcessIds
    : new Set<number>(args.loadedProcessIds || [])
  const currentIds = new Set<number>()
  rows.forEach((r) => { const id = toId(r?.processId); if (id) currentIds.add(id) })
  const removedIds = new Set<number>()
  loaded.forEach((raw) => {
    const id = toId(raw)
    if (id && !currentIds.has(id)) removedIds.add(id)
  })

  const manual: SyncManualItem[] = []
  const existing = new Map<number, Array<{ kind: DocKind; docIndex: number; doc: any }>>()
  const collect = (fallbackKind: DocKind, docs: any[]) => {
    docs.forEach((doc, docIndex) => {
      const kind = fallbackKind === 'PURCHASE' ? 'PURCHASE' : docKindOf(doc)
      ;(doc.lines || []).forEach((line: any) => {
        const id = toId(line?.processId)
        if (!id) return
        if (!existing.has(id)) existing.set(id, [])
        existing.get(id)!.push({ kind, docIndex, doc })
      })
    })
  }
  collect('PURCHASE', args.purchaseDocs || [])
  collect('PROCESS', args.processDocs || [])

  const additions = new Map<string, SyncAdditionGroup>()
  rows.forEach((row) => {
    const id = toId(row?.processId)
    if (!id) return
    const kind: DocKind = isSlittingRow(row) ? 'SLITTING' : normDocType(row.docType)
    const refs = existing.get(id) || []
    if (refs.length) {
      const matched = refs.some((r) => r.kind === kind && sameId(r.doc?.vendorId, row.vendorId))
      if (matched) return
      const ref = refs[0]
      manual.push({
        processName: row.processName || '',
        reason: `供应商或开单类型已变更（原单据：${ref.doc?.vendorName || ''} / ${kindLabel(ref.kind)}），未自动迁移`,
        docTitle: ref.doc?.docTitle,
        orderCode: ref.doc?.orderCode
      })
      return
    }
    // 自动开单只服务外协工序（分切单同样是外协单，只是 sourceType=SLITTING）：
    // 厂内工序/厂内分切需单据时，请在「单据配置」手工新增
    if (String(row.isOutsource) !== '1') {
      manual.push({
        processName: row.processName || '',
        reason: isSlittingRow(row)
          ? '厂内分切不生成分切单（分切单＝分切商外协单），如需厂内加工单请在单据配置手工新增'
          : '厂内工序不自动生成单据，如需厂内加工单请在单据配置手工新增'
      })
      return
    }
    if (!row.vendorId) {
      manual.push({
        processName: row.processName || '',
        reason: isSlittingRow(row) ? '分切工序未选择分切商，未生成分切单' : '未选择供应商，未生成单据'
      })
      return
    }
    const docs = docsOfKind(kind, args.purchaseDocs || [], args.processDocs || [])
    const sameKind = (d: any) => (kind === 'PURCHASE' ? true : docKindOf(d) === kind)
    let docIndex = -1
    for (let i = 0; i < docs.length; i++) {
      const d = docs[i]
      if (sameKind(d) && isDraftDoc(d) && sameId(d.vendorId, row.vendorId)) { docIndex = i; break }
    }
    if (docIndex < 0) {
      const nonDraft = docs.find((d) => sameKind(d) && !isDraftDoc(d) && sameId(d.vendorId, row.vendorId))
      if (nonDraft) {
        manual.push({
          processName: row.processName || '',
          reason: `该供应商已有非草稿单据 ${nonDraft.orderCode || ''}，原单不变，本次将新建草稿单`,
          docTitle: nonDraft.docTitle,
          orderCode: nonDraft.orderCode
        })
      }
    }
    const key = `${kind}|${String(row.vendorId ?? '')}`
    let group = additions.get(key)
    if (!group) {
      const target = docIndex >= 0 ? docs[docIndex] : null
      group = {
        kind,
        vendorId: row.vendorId,
        vendorCode: row.vendorCode,
        vendorName: row.vendorName || '',
        docIndex,
        docTitle: target?.docTitle || '',
        orderCode: target?.orderCode || '',
        lines: [],
        docHeader: docIndex < 0 ? buildNewDocHeader(kind, row, ctx) : undefined
      }
      additions.set(key, group)
    }
    group.lines.push(kind === 'PURCHASE' ? buildPurLine(row, ctx) : buildProcLine(row, ctx))
  })

  const removals: SyncRemovalGroup[] = []
  const collectRemovals = (fallbackKind: DocKind, docs: any[]) => {
    docs.forEach((doc, docIndex) => {
      const kind: DocKind = fallbackKind === 'PURCHASE' ? 'PURCHASE' : docKindOf(doc)
      const lines = doc.lines || []
      const hitIndexes: number[] = []
      lines.forEach((line: any, li: number) => {
        const id = toId(line?.processId)
        if (id && removedIds.has(id)) hitIndexes.push(li)
      })
      if (!hitIndexes.length) return
      if (!isDraftDoc(doc)) {
        hitIndexes.forEach((li) => manual.push({
          processName: lines[li]?.processName || '',
          reason: '该单据非草稿状态，未自动删除对应明细，请到单据页面人工处理',
          docTitle: doc.docTitle,
          orderCode: doc.orderCode
        }))
        return
      }
      const removeAll = hitIndexes.length === lines.length
      if (removeAll && hasIssueData(doc)) {
        manual.push({
          processName: '',
          reason: `单据「${doc.docTitle || ''}」删除这些工序后会变空且已有发料数据，已保留，请人工处理`,
          docTitle: doc.docTitle,
          orderCode: doc.orderCode
        })
        return
      }
      removals.push({
        kind,
        docIndex,
        docTitle: doc.docTitle || (kind === 'PURCHASE' ? '采购单' : (kind === 'SLITTING' ? '分切单' : '加工单')),
        orderCode: doc.orderCode || '',
        vendorName: doc.vendorName || '',
        lineIndexes: hitIndexes,
        lines: hitIndexes.map((li) => ({ processName: lines[li]?.processName || '' })),
        removeDoc: removeAll
      })
    })
  }
  collectRemovals('PURCHASE', args.purchaseDocs || [])
  collectRemovals('PROCESS', args.processDocs || [])

  // 若某张单据已计划新增明细，则删空后也不会为空，取消整单移除
  const addGroups = Array.from(additions.values())
  const targeted = new Set(addGroups.filter((g) => g.docIndex >= 0).map((g) => `${g.kind}|${g.docIndex}`))
  removals.forEach((g) => {
    if (g.removeDoc && targeted.has(`${g.kind}|${g.docIndex}`)) g.removeDoc = false
  })

  const stats = {
    addLines: addGroups.reduce((s, g) => s + g.lines.length, 0),
    addDocs: addGroups.filter((g) => g.docIndex < 0).length,
    removeLines: removals.reduce((s, g) => s + g.lineIndexes.length, 0),
    removeDocs: removals.filter((g) => g.removeDoc).length
  }
  const warnings = [
    '非草稿单据不会被修改或删除',
    '已有明细的数量、单价、交期不会被覆盖',
    '新补明细的数量/单价取自主工单「工序设置」，可在单据中调整'
  ]
  return {
    additions: addGroups,
    removals,
    manual,
    warnings,
    stats,
    isEmpty: !addGroups.length && !removals.length && !manual.length
  }
}

/** 应用同步计划，返回新的单据数组与统计 */
export function applyDocSyncPlan(
  plan: DocSyncPlan,
  purchaseDocs: any[],
  processDocs: any[]
): {
  purchaseDocs: any[]
  processDocs: any[]
  addedLines: number
  addedDocs: number
  removedLines: number
  removedDocs: number
} {
  const purchase = (purchaseDocs || []).slice()
  const proc = (processDocs || []).slice()
  const pick = (kind: DocKind) => (kind === 'PURCHASE' ? purchase : proc)

  // 1. 先删明细（按下标，不改变单据数量，下标稳定）
  plan.removals.forEach((g) => {
    const doc = pick(g.kind)[g.docIndex]
    if (!doc) return
    const drop = new Set(g.lineIndexes)
    doc.lines = (doc.lines || []).filter((_: any, i: number) => !drop.has(i))
  })

  // 2. 追加到已有草稿单
  plan.additions.filter((g) => g.docIndex >= 0).forEach((g) => {
    const doc = pick(g.kind)[g.docIndex]
    if (!doc) return
    doc.lines = [...(doc.lines || []), ...g.lines]
  })

  // 3. 新建草稿单
  let addedDocs = 0
  plan.additions.filter((g) => g.docIndex < 0).forEach((g) => {
    const doc = { ...(g.docHeader || {}), __docKey: `sync-${g.kind}-${Date.now()}-${addedDocs}`, lines: [...g.lines] }
    pick(g.kind).push(doc)
    addedDocs++
  })

  // 4. 删除整单（下标仍与计划一致）
  const dropPur = new Set(plan.removals.filter((g) => g.kind === 'PURCHASE' && g.removeDoc).map((g) => g.docIndex))
  const dropProc = new Set(plan.removals.filter((g) => g.kind === 'PROCESS' && g.removeDoc).map((g) => g.docIndex))
  return {
    purchaseDocs: purchase.filter((_: any, i: number) => !dropPur.has(i)),
    processDocs: proc.filter((_: any, i: number) => !dropProc.has(i)),
    addedLines: plan.stats.addLines,
    addedDocs,
    removedLines: plan.stats.removeLines,
    removedDocs: plan.stats.removeDocs
  }
}
