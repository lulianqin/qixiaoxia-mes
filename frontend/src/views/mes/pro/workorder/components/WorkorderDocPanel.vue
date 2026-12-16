<template>
  <div>
    <el-row :gutter="10" class="mb8" v-if="!readonly">
      <el-col :span="1.5"><el-button type="primary" plain icon="Plus" size="small" @click="openPicker('PUR')">新增采购单</el-button></el-col>
      <el-col :span="1.5"><el-button type="warning" plain icon="Plus" size="small" @click="openPicker('PROC')">新增加工单</el-button></el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Scissor" size="small" :disabled="!slittingProcesses.length"
          :title="slittingProcesses.length ? '' : '路线中没有业务类型为「分切」的工序'" @click="addSlittingDoc">新增分切单</el-button>
      </el-col>
      <el-col :span="10"><span class="tip">采购单可挂工序也可只挂工单；加工单每道工序可指定供应商与交期；分切单按「分切」工序开，母卷发料后可追溯子件</span></el-col>
    </el-row>

    <el-alert v-if="!purchaseDocs.length && !processDocs.length" type="info" :closable="false" show-icon
      title="暂未配置单据。可只保存工单，稍后在采购单/加工单页面单独开单。" class="mb8" />

    <PurchaseDocCard v-for="(d, i) in purchaseDocs" :key="d.__docKey || ('p' + i)" :model-value="d" :process-options="processOptions"
      :roll-width-spec="rollWidthSpec" :order-material="orderMaterial"
      :readonly="readonly || isLockedDoc(d)" @remove="purchaseDocs.splice(i, 1)" />

    <ProcessDocCard v-for="item in normalProcDocs" :key="item.doc.__docKey || ('o' + item.index)" :model-value="item.doc"
      :process-options="normalProcesses" :product-size="productSize" :printing-req="printingReq"
      :shipping-req="shippingReq" :production-attrs="productionAttrs" :line-attrs="lineAttrs"
      :readonly="readonly || isLockedDoc(item.doc)" @remove="removeProcDoc(item.index)" />

    <SlittingDocCard v-for="item in slittingDocs" :key="item.doc.__docKey || ('s' + item.index)" :model-value="item.doc"
      :slitting-processes="slittingProcesses" :readonly="readonly || isLockedDoc(item.doc)"
      @remove="removeProcDoc(item.index)" />

    <el-divider v-if="savedDocs.length" content-position="left">已生成单据（点击单号查看详情 / 导出 / 打印）</el-divider>
    <el-table v-if="savedDocs.length" :data="savedDocs" size="small" border>
      <el-table-column label="类型" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.type === 'PUR' ? 'primary' : (row.slitting ? 'success' : 'warning')" size="small">
            {{ row.type === 'PUR' ? '采购单' : (row.slitting ? '分切单' : '加工单') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="单号" width="200">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row)">{{ row.orderCode }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="单据标题" prop="docTitle" min-width="140" />
      <el-table-column label="供应商" prop="vendorName" min-width="160" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <dict-tag :options="row.type === 'PUR' ? mes_order_status : mes_outsource_status" :value="row.status" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260" align="center">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="doExport(row, 'excel')">导出Excel</el-button>
          <el-button link type="primary" size="small" @click="doExport(row, 'pdf')">打印PDF</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div v-if="savedDocs.length" class="merge-bar">
      <span class="tip">同供应商多张单据的合并导出，请到采购单/加工单列表页勾选后操作。</span>
    </div>

    <el-dialog v-model="pickerOpen" :title="pickerKind === 'PUR' ? '选择工序生成采购单' : '选择工序生成加工单'"
      width="760px" append-to-body>
      <el-alert type="info" :closable="false" show-icon class="mb8"
        title="勾选工序自动生成明细；一次选择多道工序只生成一张单据，单据名称取工序名称+「采购单」或「加工单」" />
      <el-table ref="pickerTableRef" :data="pickerOptions" height="340" border @selection-change="onPickerSelection">
        <el-table-column type="selection" width="48" />
        <el-table-column label="工序编码" prop="processCode" width="140" />
        <el-table-column label="工序名称" prop="processName" min-width="140" />
        <el-table-column label="数量" prop="planQty" width="90" align="right" />
        <el-table-column label="单价" prop="unitPrice" width="90" align="right" />
        <el-table-column label="供应商/加工商" prop="vendorName" min-width="150" />
        <el-table-column label="送货日期" prop="expectedDate" width="120" />
      </el-table>
      <el-empty v-if="!pickerOptions.length" description="当前工艺路线暂无可开单工序" :image-size="60" />
      <template #footer>
        <el-button @click="pickerOpen = false">取 消</el-button>
        <el-button @click="addBlankDoc">新增空白单据</el-button>
        <el-button type="primary" :disabled="!pickerSelection.length" @click="confirmPicker">
          生成单据{{ pickerSelection.length ? `（${pickerSelection.length}）` : '' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, getCurrentInstance, nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PurchaseDocCard from './PurchaseDocCard.vue'
import ProcessDocCard from './ProcessDocCard.vue'
import SlittingDocCard from './SlittingDocCard.vue'
import { isLockedDoc, docKindOf, isSlittingRow, resolveRollWidthSpec, resolveProductionAttr } from '../docSync'
import { printPdfBlob } from '@/utils/pdfPrint'
import {
  exportPurDocExcel, fetchPurDocPdf, exportProcessDocExcel, fetchProcessDocPdf
} from '@/api/mes/pro/workorderFull'

const { proxy } = getCurrentInstance() as any
const router = useRouter()
const { mes_order_status, mes_outsource_status } = proxy.useDict('mes_order_status', 'mes_outsource_status')

const props = defineProps<{
  purchaseDocs: any[]
  processDocs: any[]
  processOptions: any[]
  productSize?: string
  printingReq?: string
  /** 工单发货要求（包装工序「材质及工艺」默认值） */
  shippingReq?: string
  /** 单据上下文：产品名称/单位/下单日期/申购人/送货地址 */
  context?: { productName?: string; unitOfMeasure?: string; unitName?: string; orderDate?: string; purchaser?: string; deliveryAddress?: string }
  /** 生产属性定义（用于按属性名/编码取默认值） */
  productionAttrs?: any[]
  /** 生产属性已填值 { attrCode: value } */
  lineAttrs?: Record<string, any>
  readonly?: boolean
}>()
const emit = defineEmits<{ (e: 'update:purchaseDocs', v: any[]): void; (e: 'update:processDocs', v: any[]): void }>()

/** 工艺路线中的分切工序（业务类型=分切） */
const slittingProcesses = computed(() => (props.processOptions || []).filter((p: any) => isSlittingRow(p)))
/** 加工单卡片的工序下拉：分切工序只出现在分切单里 */
const normalProcesses = computed(() => (props.processOptions || []).filter((p: any) => !isSlittingRow(p)))
/** 加工单 / 分切单同存 processDocs，按 sourceType 拆开展示（保留原始下标用于删除） */
const normalProcDocs = computed(() =>
  (props.processDocs || []).map((doc: any, index: number) => ({ doc, index }))
    .filter((item: any) => docKindOf(item.doc) !== 'SLITTING'))
const slittingDocs = computed(() =>
  (props.processDocs || []).map((doc: any, index: number) => ({ doc, index }))
    .filter((item: any) => docKindOf(item.doc) === 'SLITTING'))

const savedDocs = computed(() => {
  const rows: any[] = []
  ;(props.purchaseDocs || []).forEach((d: any) => {
    if (d.orderId) rows.push({ type: 'PUR', orderId: d.orderId, orderCode: d.orderCode, docTitle: d.docTitle, vendorName: d.vendorName, status: d.status })
  })
  ;(props.processDocs || []).forEach((d: any) => {
    if (d.orderId) {
      const slitting = docKindOf(d) === 'SLITTING'
      rows.push({
        type: 'PROC', slitting, orderId: d.orderId, orderCode: d.orderCode,
        docTitle: d.docTitle, vendorName: d.vendorName, status: d.status
      })
    }
  })
  return rows
})

let docKeySeq = 0

function emptyPurDoc() {
  return {
    __docKey: 'p-new-' + (++docKeySeq),
    docTitle: '采购单', vendorId: null, vendorCode: '', vendorName: '',
    purchaseType: 'PAPER', orderDate: today(), purchaser: '', deliveryAddress: '', remark: '', lines: []
  }
}

function emptyProcDoc() {
  return {
    __docKey: 'o-new-' + (++docKeySeq),
    docTitle: '加工单', supplierType: 'OUTSIDE', vendorId: null, vendorCode: '', vendorName: '',
    orderDate: today(), purchaser: '', deliveryAddress: '', remark: '', lines: []
  }
}

/** 分切单：与加工单同表（外协单），用 sourceType=SLITTING 区分 */
function emptySlittingDoc(vendor?: any) {
  return {
    __docKey: 's-new-' + (++docKeySeq),
    docTitle: '分切单', sourceType: 'SLITTING', supplierType: 'OUTSIDE',
    vendorId: vendor?.vendorId ?? null, vendorCode: vendor?.vendorCode || '', vendorName: vendor?.vendorName || '',
    orderDate: today(), purchaser: '', deliveryAddress: '', remark: '',
    lines: [] as any[], issueLines: [] as any[]
  }
}

/** 采购类型推断规则：原纸/原料/纸张 → 纸张；辅料/辅材/绳子 → 辅料；其余 → 其他 */
const PURCHASE_TYPE_RULES: Array<[RegExp, string]> = [
  [/原纸|原料|纸张/, 'PAPER'],
  [/辅料|辅材|绳/, 'AUX']
]

function purchaseTypeOf(processName: any): string {
  const name = String(processName || '')
  for (const [re, type] of PURCHASE_TYPE_RULES) {
    if (re.test(name)) return type
  }
  return 'OTHER'
}

/** 选择工序弹层：勾选后自动生成明细（多工序合并为一张单据） */
const pickerOpen = ref(false)
const pickerKind = ref<'PUR' | 'PROC'>('PUR')
const pickerSelection = ref<any[]>([])
const pickerTableRef = ref()
const pickerOptions = computed(() => (props.processOptions || []).filter((p: any) => !isSlittingRow(p)))

function openPicker(kind: 'PUR' | 'PROC') {
  pickerKind.value = kind
  pickerSelection.value = []
  pickerOpen.value = true
  nextTick(() => pickerTableRef.value?.clearSelection())
}

function onPickerSelection(rows: any[]) {
  pickerSelection.value = rows
}

function ctxOf() {
  return props.context || {}
}

/** 原纸采购默认规格：生产属性「订单门幅」的值 + 单位（值里已带单位则不重复拼接） */
const rollWidthSpec = computed(() => resolveRollWidthSpec(props.productionAttrs, props.lineAttrs))

/** 原纸采购默认物料名称：生产属性「订单材质」 */
const orderMaterial = computed(() =>
  resolveProductionAttr(props.productionAttrs, props.lineAttrs, 'ORDER_MATERIAL', '订单材质'))

/** 原纸工序判定：按工序名称包含「原纸」（工序编码各工厂不统一） */
function isRawPaperProcess(processName: any) {
  return String(processName || '').includes('原纸')
}

function buildPurLine(p: any) {
  const c = ctxOf()
  const rawPaper = isRawPaperProcess(p.processName)
  return {
    // 采购的是工序服务（非库存物料），用负数伪物料ID
    itemId: -Math.abs(Number(p.processId) || 1),
    itemCode: 'PROC-' + (p.processCode || p.processId),
    // 原纸工序：物料默认取生产属性「订单材质」
    itemName: rawPaper && orderMaterial.value ? orderMaterial.value : p.processName,
    productName: c.productName || '',
    specification: rawPaper ? rollWidthSpec.value : '',
    unitOfMeasure: c.unitOfMeasure || '',
    unitName: c.unitName || '',
    quantity: Number(p.planQty || 0),
    unitPrice: Number(p.unitPrice || 0),
    expectedDate: p.expectedDate || c.orderDate || null,
    processId: p.processId, processCode: p.processCode || null, processName: p.processName || null,
    lineAttrs: {}, remark: ''
  }
}

function buildProcLine(p: any) {
  const c = ctxOf()
  return {
    processId: p.processId, processCode: p.processCode || null, processName: p.processName || null,
    productName: c.productName || '',
    planQty: Number(p.planQty || 0), unitPrice: Number(p.unitPrice || 0),
    expectedDate: p.expectedDate || c.orderDate || null,
    vendorId: p.vendorId ?? null, vendorCode: p.vendorCode || '', vendorName: p.vendorName || '',
    extAttrs: {}, remark: ''
  }
}

function titleOf(rows: any[], suffix: string) {
  return rows.map((r: any) => r.processName).filter(Boolean).join('、') + suffix
}

/** 一次选择多道工序只生成一张单据，多工序作为单据明细 */
function confirmPicker() {
  const rows = pickerSelection.value.slice()
  if (!rows.length) return
  const c = ctxOf()
  const first = rows.find((r: any) => r.vendorId) || rows[0]
  const base = {
    vendorId: first.vendorId ?? null, vendorCode: first.vendorCode || '', vendorName: first.vendorName || '',
    orderDate: c.orderDate || today(), purchaser: c.purchaser || '', deliveryAddress: c.deliveryAddress || '',
    remark: ''
  }
  if (pickerKind.value === 'PUR') {
    // 多工序采购类型一致时取该类型，混合类型归为「其他」
    const types = Array.from(new Set(rows.map((r: any) => purchaseTypeOf(r.processName))))
    emit('update:purchaseDocs', [...props.purchaseDocs, {
      ...base, __docKey: 'p-new-' + (++docKeySeq), docTitle: titleOf(rows, '采购单'),
      purchaseType: types.length === 1 ? types[0] : 'OTHER',
      lines: rows.map(buildPurLine)
    }])
  } else {
    emit('update:processDocs', [...props.processDocs, {
      ...base, __docKey: 'o-new-' + (++docKeySeq), docTitle: titleOf(rows, '加工单'),
      supplierType: 'OUTSIDE', lines: rows.map(buildProcLine)
    }])
  }
  pickerOpen.value = false
  ElMessage.success('已生成 1 张单据')
}

/** 不选工序时直接新增空白单据（保持原有手工开单能力） */
function addBlankDoc() {
  if (pickerKind.value === 'PUR') emit('update:purchaseDocs', [...props.purchaseDocs, emptyPurDoc()])
  else emit('update:processDocs', [...props.processDocs, emptyProcDoc()])
  pickerOpen.value = false
}

function addSlittingDoc() {
  if (!slittingProcesses.value.length) return
  const doc = emptySlittingDoc()
  // 默认带上第一道未开单的分切工序及其供应商
  const used = new Set((props.processDocs || [])
    .filter((d: any) => docKindOf(d) === 'SLITTING')
    .flatMap((d: any) => (d.lines || []).map((l: any) => Number(l.processId))))
  const p = slittingProcesses.value.find((x: any) => !used.has(Number(x.processId))) || slittingProcesses.value[0]
  if (p?.vendorId) {
    doc.vendorId = p.vendorId
    doc.vendorCode = p.vendorCode || ''
    doc.vendorName = p.vendorName || ''
    doc.docTitle = `${p.vendorName || ''}分切单`
  }
  doc.lines.push({
    processId: p.processId, processCode: p.processCode, processName: p.processName,
    productName: '', planQty: Number(p.planQty || 0), unitPrice: Number(p.unitPrice || 0),
    vendorId: doc.vendorId, vendorCode: doc.vendorCode, vendorName: doc.vendorName,
    expectedDate: doc.orderDate, extAttrs: {}
  })
  emit('update:processDocs', [...props.processDocs, doc])
}

/** 删除加工单/分切单：按下标从 processDocs 移除 */
function removeProcDoc(index: number) {
  const next = (props.processDocs || []).slice()
  next.splice(index, 1)
  emit('update:processDocs', next)
}

function today() {
  const d = new Date()
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0')
}

/** 单号点击查看单据详情：采购单走采购详情页；加工单/分切单走加工单列表并自动展开详情 */
function openDetail(row: any) {
  if (!row.orderId) return
  if (row.type === 'PUR') {
    router.push({ path: '/mes/pur/order_detail', query: { orderId: String(row.orderId) } })
    return
  }
  router.push({ path: '/mes/pro/outsource', query: { openId: String(row.orderId) } })
}

/** 单张单据：Excel 下载文件名 = 供应商+单据名称+单号；PDF 直接调起系统打印 */
function doExport(row: any, format: 'excel' | 'pdf') {
  const filename = `${row.vendorName || ''}_${row.docTitle || (row.type === 'PUR' ? '采购单' : '加工单')}_${row.orderCode}.xlsx`
  if (format === 'excel') {
    row.type === 'PUR' ? exportPurDocExcel(row.orderId, filename) : exportProcessDocExcel(row.orderId, filename)
    return
  }
  const req = row.type === 'PUR' ? fetchPurDocPdf(row.orderId) : fetchProcessDocPdf(row.orderId)
  req.then((blob: Blob) => printPdfBlob(blob)).catch(() => {})
}
</script>

<style scoped>
.tip { color: #909399; font-size: 12px; }
.mb8 { margin-bottom: 8px; }
.merge-bar { margin-top: 12px; padding: 10px; background: #fafafa; border-radius: 4px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
</style>
