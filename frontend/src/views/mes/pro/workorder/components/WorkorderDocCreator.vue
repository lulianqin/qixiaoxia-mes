<template>
  <el-dialog v-model="visible" :title="title" width="1200px" append-to-body :close-on-click-modal="false" @open="load">
    <template v-if="step === 1">
      <el-alert type="info" :closable="false" show-icon class="mb8"
        title="勾选工序自动生成明细；一次选择多道工序只生成一张单据，单据名称取工序名称+「采购单」或「加工单」" />
      <el-table ref="pickerTableRef" :data="pickerOptions" height="340" border @selection-change="onSelection">
        <el-table-column type="selection" width="48" />
        <el-table-column label="工序编码" prop="processCode" width="140" />
        <el-table-column label="工序名称" prop="processName" min-width="140" />
        <el-table-column label="数量" prop="planQty" width="90" align="right" />
        <el-table-column label="单价" prop="unitPrice" width="90" align="right" />
        <el-table-column label="供应商/加工商" prop="vendorName" min-width="150" />
        <el-table-column label="送货日期" prop="expectedDate" width="120" />
      </el-table>
      <el-empty v-if="!pickerOptions.length" description="当前工艺路线暂无可开单工序" :image-size="60" />
    </template>
    <template v-else>
      <PurchaseDocCard v-if="kind === 'PUR'" :model-value="doc" :process-options="pickerOptions"
        :roll-width-spec="rollWidthSpec" :order-material="orderMaterial" />
      <ProcessDocCard v-else :model-value="doc" :process-options="pickerOptions"
        :product-size="ctx.productSize" :printing-req="ctx.printingReq" :shipping-req="ctx.shippingReq"
        :line-attrs="ctx.lineAttrs" />
    </template>
    <template #footer>
      <el-button @click="visible = false">取 消</el-button>
      <template v-if="step === 1">
        <el-button @click="addBlank">新增空白单据</el-button>
        <el-button type="primary" :disabled="!selection.length" @click="buildDoc">生成单据</el-button>
      </template>
      <template v-else>
        <el-button @click="step = 1">重新选择工序</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存单据</el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { getWorkorderFullDetail, createWorkorderPurchaseDoc, createWorkorderProcessDoc } from '@/api/mes/pro/workorderFull'
import { isSlittingRow, resolveRollWidthSpec, resolveProductionAttr } from '../docSync'
import PurchaseDocCard from './PurchaseDocCard.vue'
import ProcessDocCard from './ProcessDocCard.vue'
import useUserStore from '@/store/modules/user'

const props = defineProps<{ modelValue: boolean; workorderId: number | null; kind: 'PUR' | 'PROC' }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void; (e: 'success'): void }>()

const visible = ref(false)
const step = ref(1)
const saving = ref(false)
const pickerTableRef = ref()
const selection = ref<any[]>([])
const processes = ref<any[]>([])
const wo = ref<any>({})
const doc = ref<any>({ lines: [] })
const ctx = reactive<any>({ productName: '', unitOfMeasure: '', unitName: '', orderDate: '', purchaser: '', deliveryAddress: '', productSize: '', printingReq: '', shippingReq: '', lineAttrs: {} })

const title = computed(() => (props.kind === 'PUR' ? '新增采购单' : '新增加工单'))
const pickerOptions = computed(() => (processes.value || []).filter((p: any) => !isSlittingRow(p)))
const rollWidthSpec = computed(() => resolveRollWidthSpec([], ctx.lineAttrs))
const orderMaterial = computed(() => resolveProductionAttr([], ctx.lineAttrs, 'ORDER_MATERIAL', '订单材质'))

watch(() => props.modelValue, (v: boolean) => { visible.value = v })
watch(visible, (v: boolean) => { emit('update:modelValue', v) })

function today() {
  const d = new Date()
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0')
}

/** 加载工单定义层数据：工序、产品/单位、印刷/发货要求、生产属性值 */
function load() {
  step.value = 1
  selection.value = []
  doc.value = { lines: [] }
  if (!props.workorderId) return
  getWorkorderFullDetail(props.workorderId).then((r: any) => {
    const d = r.data || {}
    wo.value = d.workorder || {}
    processes.value = d.routeProcesses || []
    Object.assign(ctx, {
      productName: wo.value.productName || '',
      unitOfMeasure: wo.value.unitOfMeasure || '',
      unitName: wo.value.unitName || '',
      orderDate: today(),
      purchaser: useUserStore().name || '',
      deliveryAddress: wo.value.deliveryAddress || '',
      productSize: wo.value.productSize || '',
      printingReq: wo.value.printingReq || '',
      shippingReq: wo.value.shippingReq || '',
      lineAttrs: wo.value.lineAttrs || {}
    })
    nextTick(() => pickerTableRef.value?.clearSelection())
  }).catch(() => {})
}

function onSelection(rows: any[]) { selection.value = rows }

function purchaseTypeOf(processName: any): string {
  const name = String(processName || '')
  if (/原纸|原料|纸张/.test(name)) return 'PAPER'
  if (/辅料|辅材|绳/.test(name)) return 'AUX'
  return 'OTHER'
}

function titleOf(rows: any[], suffix: string) {
  return rows.map((r: any) => r.processName).filter(Boolean).join('、') + suffix
}

function buildPurLine(p: any) {
  const rawPaper = /原纸|原料/.test(String(p.processName || ''))
  return {
    itemId: -Math.abs(Number(p.processId) || 1),
    itemCode: 'PROC-' + (p.processCode || p.processId),
    itemName: rawPaper && orderMaterial.value ? orderMaterial.value : p.processName,
    productName: ctx.productName,
    specification: rawPaper ? rollWidthSpec.value : '',
    unitOfMeasure: ctx.unitOfMeasure,
    unitName: ctx.unitName,
    quantity: Number(p.planQty || 0),
    unitPrice: Number(p.unitPrice || 0),
    expectedDate: p.expectedDate || ctx.orderDate,
    processId: p.processId, processCode: p.processCode || null, processName: p.processName || null,
    lineAttrs: {}, remark: ''
  }
}

function buildProcLine(p: any) {
  return {
    processId: p.processId, processCode: p.processCode || null, processName: p.processName || null,
    productName: ctx.productName,
    planQty: Number(p.planQty || 0), unitPrice: Number(p.unitPrice || 0),
    expectedDate: p.expectedDate || ctx.orderDate,
    vendorId: p.vendorId ?? null, vendorCode: p.vendorCode || '', vendorName: p.vendorName || '',
    extAttrs: {}, remark: ''
  }
}

function docBase(rows: any[]) {
  const first = rows.find((r: any) => r.vendorId) || rows[0] || {}
  return {
    vendorId: first.vendorId ?? null, vendorCode: first.vendorCode || '', vendorName: first.vendorName || '',
    orderDate: ctx.orderDate, expectedDate: null, purchaser: ctx.purchaser,
    deliveryAddress: ctx.deliveryAddress, remark: '', sourceOrderCode: wo.value.clientOrderCode || ''
  }
}

/** 工序弹层确认：生成一张待编辑的单据（多工序合并为一张） */
function buildDoc() {
  const rows = selection.value.slice()
  if (!rows.length) return
  if (props.kind === 'PUR') {
    const types = Array.from(new Set(rows.map((r: any) => purchaseTypeOf(r.processName))))
    doc.value = {
      ...docBase(rows), docTitle: titleOf(rows, '采购单'),
      purchaseType: types.length === 1 ? types[0] : 'OTHER',
      lines: rows.map(buildPurLine)
    }
  } else {
    doc.value = {
      ...docBase(rows), docTitle: titleOf(rows, '加工单'), supplierType: 'OUTSIDE',
      lines: rows.map(buildProcLine)
    }
  }
  step.value = 2
}

function addBlank() {
  doc.value = props.kind === 'PUR'
    ? { docTitle: '采购单', purchaseType: 'OTHER', orderDate: ctx.orderDate, purchaser: ctx.purchaser, deliveryAddress: ctx.deliveryAddress, sourceOrderCode: wo.value.clientOrderCode || '', lines: [] }
    : { docTitle: '加工单', supplierType: 'OUTSIDE', orderDate: ctx.orderDate, purchaser: ctx.purchaser, deliveryAddress: ctx.deliveryAddress, sourceOrderCode: wo.value.clientOrderCode || '', lines: [] }
  step.value = 2
}

/** 校验：必填供应商/加工商、明细非空、数量>0 */
function validate(): boolean {
  const d = doc.value
  if (props.kind === 'PUR') {
    if (!d.vendorId) { ElMessage.warning('采购单请选择供应商'); return false }
    if (!(d.lines || []).length) { ElMessage.warning('采购单至少需要一行明细'); return false }
    const bad = (d.lines || []).findIndex((l: any) => Number(l.quantity || 0) <= 0)
    if (bad >= 0) { ElMessage.warning(`第 ${bad + 1} 行数量为 0，请填写采购数量`); return false }
  } else {
    const inside = String(d.supplierType || '').toUpperCase() === 'INSIDE'
    if (!inside && !d.vendorId) { ElMessage.warning('加工单请选择加工商'); return false }
    if (!(d.lines || []).length) { ElMessage.warning('加工单至少需要一行工序'); return false }
    const bad = (d.lines || []).findIndex((l: any) => Number(l.planQty || 0) <= 0)
    if (bad >= 0) { ElMessage.warning(`第 ${bad + 1} 行数量为 0，请填写外发数量`); return false }
  }
  return true
}

function purPayload(d: any) {
  return {
    docTitle: d.docTitle, vendorId: d.vendorId, vendorCode: d.vendorCode, vendorName: d.vendorName,
    purchaseType: d.purchaseType, orderDate: d.orderDate, expectedDate: d.expectedDate,
    purchaser: d.purchaser, sourceOrderCode: d.sourceOrderCode, deliveryAddress: d.deliveryAddress, remark: d.remark,
    lines: (d.lines || []).map((l: any) => ({
      itemId: l.itemId, itemCode: l.itemCode, itemName: l.itemName, productName: l.productName,
      specification: l.specification, unitOfMeasure: l.unitOfMeasure, unitName: l.unitName,
      quantity: l.quantity, unitPrice: l.unitPrice, taxRate: l.taxRate, expectedDate: l.expectedDate,
      processId: l.processId, processCode: l.processCode, processName: l.processName,
      lineAttrs: l.lineAttrs || {}, remark: l.remark
    }))
  }
}

function procPayload(d: any) {
  return {
    docTitle: d.docTitle, supplierType: d.supplierType || 'OUTSIDE', sourceType: 'GENERIC',
    vendorId: d.vendorId, vendorCode: d.vendorCode, vendorName: d.vendorName,
    orderDate: d.orderDate, expectedDate: d.expectedDate, purchaser: d.purchaser,
    sourceOrderCode: d.sourceOrderCode, deliveryAddress: d.deliveryAddress, remark: d.remark,
    lines: (d.lines || []).map((l: any) => ({
      processId: l.processId, processCode: l.processCode, processName: l.processName,
      productName: l.productName, planQty: l.planQty, unitPrice: l.unitPrice, expectedDate: l.expectedDate,
      vendorId: l.vendorId, vendorCode: l.vendorCode, vendorName: l.vendorName,
      extAttrs: l.extAttrs || {}, remark: l.remark
    }))
  }
}

function save() {
  if (!props.workorderId || !validate()) return
  saving.value = true
  const req = props.kind === 'PUR'
    ? createWorkorderPurchaseDoc(props.workorderId, purPayload(doc.value))
    : createWorkorderProcessDoc(props.workorderId, procPayload(doc.value))
  req.then(() => {
    ElMessage.success('单据已生成')
    visible.value = false
    emit('success')
  }).catch(() => {}).finally(() => { saving.value = false })
}
</script>

<style scoped>
.mb8 { margin-bottom: 8px; }
</style>
