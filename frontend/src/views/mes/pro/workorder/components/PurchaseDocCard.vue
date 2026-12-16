<template>
  <el-card shadow="never" class="doc-card">
    <template #header>
      <div class="doc-head">
        <span class="doc-title">
          <el-tag type="primary" size="small">采购单</el-tag>
          <span class="ml8">{{ form.docTitle || '采购单' }}</span>
          <el-tag v-if="form.orderCode" size="small" type="success" class="ml8">{{ form.orderCode }}</el-tag>
        </span>
        <span v-if="!readonly">
          <el-button link type="primary" icon="Plus" @click="addLine">加明细</el-button>
          <el-button link type="danger" icon="Delete" @click="$emit('remove')">删除单据</el-button>
        </span>
      </div>
    </template>

    <el-form :model="form" label-width="90px" :disabled="readonly" @submit.prevent>
      <el-row :gutter="12">
        <el-col :span="8">
          <el-form-item label="单据标题">
            <el-input v-model="form.docTitle" placeholder="如 原纸采购单" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="供应商" required>
            <el-input v-model="form.vendorName" readonly placeholder="请选择供应商">
              <template #append><el-button icon="Search" @click="vendorRef?.open()" /></template>
            </el-input>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="采购类型">
            <el-select v-model="form.purchaseType" style="width:100%">
              <el-option v-for="d in purchaseTypes" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="8">
          <el-form-item label="下单日期">
            <el-date-picker v-model="form.orderDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="申购人">
            <el-input v-model="form.purchaser" placeholder="默认当前用户" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="送货地址">
            <el-input v-model="form.deliveryAddress" placeholder="送货地址" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="24">
          <el-form-item label="备注">
            <el-input v-model="form.remark" placeholder="备注" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>

    <el-table :data="form.lines" size="small" border class="mt8">
      <el-table-column label="产品名称" min-width="150">
        <template #default="{ row }">
          <el-input v-model="row.productName" type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="物料" min-width="180">
        <template #default="{ row }">
          <el-input v-model="row.itemName" readonly placeholder="选择物料">
            <template #append><el-button icon="Search" :disabled="readonly" @click="pickItem(row)" /></template>
          </el-input>
        </template>
      </el-table-column>
      <el-table-column label="关联工序" width="150">
        <template #default="{ row }">
          <el-select v-model="row.processId" clearable placeholder="不关联" style="width:100%" :disabled="readonly" @change="onProcessChange(row)">
            <el-option v-for="p in processOptions" :key="p.processId" :label="p.processName" :value="p.processId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="规格" width="140">
        <template #default="{ row }">
          <el-input v-model="row.specification" type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="品牌" width="110">
        <template #default="{ row }">
          <el-input :model-value="brandOf(row)" @update:model-value="(v: string) => setBrand(row, v)" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column width="120">
        <template #header><span class="req">*</span>数量</template>
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="0" :precision="4" controls-position="right"
            :class="['qty-input', { 'qty-invalid': !isQtyValid(row) }]" style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="单位" width="110">
        <template #default="{ row }">
          <el-select v-model="row.unitName" filterable placeholder="选择单位" style="width:100%" :disabled="readonly"
            @change="(v: any) => onUnitChange(row, v)">
            <el-option v-for="u in unitOptions" :key="u.unitCode" :label="u.unitName" :value="u.unitName" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="单价" width="110">
        <template #default="{ row }"><el-input-number v-model="row.unitPrice" :min="0" :precision="4" controls-position="right" style="width:100%" :disabled="readonly" /></template>
      </el-table-column>
      <el-table-column label="金额" width="100" align="right">
        <template #default="{ row }">{{ money(row.quantity, row.unitPrice) }}</template>
      </el-table-column>
      <el-table-column label="送货日期" width="140">
        <template #default="{ row }">
          <el-date-picker v-model="row.expectedDate" type="date" value-format="YYYY-MM-DD" style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="120">
        <template #default="{ row }">
          <el-input v-model="row.remark" type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="88" align="center" fixed="right" v-if="!readonly">
        <template #default="{ $index }">
          <div class="row-ops">
            <el-button link type="primary" size="small" @click="copyLine($index)">复制</el-button>
            <el-button link type="danger" size="small" @click="form.lines.splice($index, 1)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <VendorSelect ref="vendorRef" @onSelected="onVendorSelected" />
    <ItemSelect ref="itemRef" @onSelected="onItemSelected" />
  </el-card>
</template>

<script setup lang="ts">
import { ref, getCurrentInstance } from 'vue'
import VendorSelect from '@/components/vendorSelect/single.vue'
import ItemSelect from '@/components/itemSelect/single.vue'
import { listAllUnitmeasure } from '@/api/mes/md/unitmeasure'

const props = defineProps<{ modelValue: any; processOptions: any[]; rollWidthSpec?: string; orderMaterial?: string; readonly?: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: any): void; (e: 'remove'): void }>()

const { proxy } = getCurrentInstance() as any
const { mes_purchase_type } = proxy.useDict('mes_purchase_type')
const purchaseTypes = mes_purchase_type

const form = props.modelValue
const unitOptions = ref<any[]>([])
listAllUnitmeasure().then((r: any) => { unitOptions.value = r.data || [] }).catch(() => {})
const vendorRef = ref()
const itemRef = ref()
let currentRow: any = null

function onVendorSelected(row: any) {
  if (!row) return
  form.vendorId = row.vendorId
  form.vendorCode = row.vendorCode
  form.vendorName = row.vendorName
}

function pickItem(row: any) {
  currentRow = row
  itemRef.value?.open()
}

function onItemSelected(row: any) {
  if (!row || !currentRow) return
  currentRow.itemId = row.itemId
  currentRow.itemCode = row.itemCode
  currentRow.itemName = row.itemName
  currentRow.unitOfMeasure = row.unitOfMeasure
  currentRow.unitName = row.unitName
  currentRow.specification = row.specification || currentRow.specification
}

function onProcessChange(row: any) {
  const p = props.processOptions.find((x: any) => x.processId === row.processId)
  row.processCode = p?.processCode || null
  row.processName = p?.processName || null
  // 原纸/原料工序：物料默认「订单材质」，规格默认「订单门幅」（无则回退材料规格），已手填时不覆盖
  if (/原纸|原料/.test(String(p?.processName || ''))) {
    if (!String(row.itemName || '').trim()) row.itemName = props.orderMaterial || ''
    if (!String(row.specification || '').trim()) row.specification = props.rollWidthSpec || ''
  }
}

function addLine() {
  form.lines = form.lines || []
  // 数量默认 0（必填，提交前校验），单位跟随所选物料主单位
  form.lines.push({ quantity: 0, unitPrice: 0, unitOfMeasure: null, unitName: null, productName: '', lineAttrs: {} })
}

/** 复制明细：在原行下方插入一份完全相同的明细，便于相近物料快速录入 */
function copyLine(index: number) {
  const lines = form.lines || []
  const src = lines[index]
  if (!src) return
  lines.splice(index + 1, 0, JSON.parse(JSON.stringify(src)))
}

/** 数量必填且必须大于 0 */
function isQtyValid(row: any) {
  return Number(row?.quantity || 0) > 0
}

/** 单位选项：全部启用单位，不限该物料的主/辅单位 */
function onUnitChange(row: any, unitName: string) {
  const u = unitOptions.value.find((x: any) => x.unitName === unitName)
  row.unitOfMeasure = u?.unitCode || row.unitOfMeasure
}

function brandOf(row: any) {
  if (!row.lineAttrs) row.lineAttrs = {}
  return row.lineAttrs.BRAND || ''
}

function setBrand(row: any, v: string) {
  if (!row.lineAttrs) row.lineAttrs = {}
  row.lineAttrs.BRAND = v
}

function money(q: any, p: any) {
  return (Number(q || 0) * Number(p || 0)).toFixed(2)
}
</script>

<style scoped>
.doc-card { margin-bottom: 12px; }
.doc-head { display: flex; align-items: center; justify-content: space-between; }
.doc-title { display: flex; align-items: center; font-weight: 600; }
.ml8 { margin-left: 8px; }
.mt8 { margin-top: 8px; }
.req { color: #f56c6c; margin-right: 2px; }
.row-ops { display: flex; flex-wrap: nowrap; align-items: center; justify-content: center; white-space: nowrap; }
/* 覆盖全局 .el-button--small 的 0 15px !important 内边距，保证操作列紧凑 */
.row-ops :deep(.el-button) { padding: 0 2px !important; height: 22px; font-size: 12px; }
.row-ops :deep(.el-button + .el-button) { margin-left: 2px; }
.qty-invalid :deep(.el-input__wrapper) { box-shadow: 0 0 0 1px #f56c6c inset; }
:deep(.el-form-item__label) { padding-right: 12px !important; }
</style>
