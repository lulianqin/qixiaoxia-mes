<template>
  <el-card shadow="never" class="doc-card">
    <template #header>
      <div class="doc-head">
        <span class="doc-title">
          <el-tag type="warning" size="small">加工单</el-tag>
          <span class="ml8">{{ form.docTitle || '加工单' }}</span>
          <el-tag v-if="form.orderCode" size="small" type="success" class="ml8">{{ form.orderCode }}</el-tag>
          <el-tag size="small" type="info" class="ml8">{{ form.supplierType === 'INSIDE' ? '厂内' : '外协' }}</el-tag>
        </span>
        <span v-if="!readonly">
          <el-button link type="primary" icon="Plus" @click="addLine">加工序</el-button>
          <el-button link type="danger" icon="Delete" @click="$emit('remove')">删除单据</el-button>
        </span>
      </div>
    </template>

    <el-form :model="form" label-width="90px" :disabled="readonly" @submit.prevent>
      <el-row :gutter="12">
        <el-col :span="8">
          <el-form-item label="单据标题">
            <el-input v-model="form.docTitle" placeholder="如 印刷加工单" />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="加工类型">
            <el-radio-group v-model="form.supplierType">
              <el-radio value="OUTSIDE">外协</el-radio>
              <el-radio value="INSIDE">厂内</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="加工商" :required="form.supplierType !== 'INSIDE'">
            <el-input v-model="form.vendorName" readonly placeholder="请选择加工商" :disabled="form.supplierType === 'INSIDE'">
              <template #append><el-button icon="Search" :disabled="form.supplierType === 'INSIDE'" @click="vendorRef?.open()" /></template>
            </el-input>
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
    </el-form>

    <el-table :data="form.lines" size="small" border class="mt8" row-key="__key"
      :expand-row-keys="expandedKeys" @expand-change="onExpandChange">
      <el-table-column type="expand" width="36">
        <template #default="{ row }">
          <div class="attr-wrap">
            <el-empty v-if="!row.attrSchema || !row.attrSchema.length" description="该工序未配置属性模板" :image-size="40" />
            <el-form v-else label-width="120px" :disabled="readonly" @submit.prevent>
              <el-row :gutter="12">
                <el-col v-for="a in row.attrSchema" :key="a.attrId" :span="8">
                  <el-form-item>
                    <template #label>
                      <span v-if="a.required === '1'" class="req">*</span>{{ a.attrName }}
                    </template>
                    <el-input v-if="widgetOf(a) === 'TEXTAREA'" :model-value="attrVal(row, a)"
                      @update:model-value="(v: string) => setAttr(row, a, v)" type="textarea"
                      :autosize="{ minRows: 2, maxRows: 6 }" placeholder="请输入" />
                    <el-input v-else :model-value="attrVal(row, a)" @update:model-value="(v: string) => setAttr(row, a, v)"
                      :placeholder="a.attrType === 'NUMBER' ? '数字' : '请输入'" />
                  </el-form-item>
                </el-col>
              </el-row>
            </el-form>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="产品名称" min-width="150">
        <template #default="{ row }">
          <el-input v-model="row.productName" type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="工序" min-width="160">
        <template #default="{ row }">
          <el-select v-model="row.processId" filterable placeholder="选择工序" style="width:100%" :disabled="readonly" @change="onProcessChange(row)">
            <el-option v-for="p in processOptions" :key="p.processId" :label="p.processName" :value="p.processId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="材料+工艺" min-width="150">
        <template #default="{ row }">
          <el-input :model-value="craftOf(row)" @update:model-value="(v: string) => setCraft(row, v)"
            type="textarea" :autosize="{ minRows: 1, maxRows: 6 }" placeholder="材料+工艺" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column :label="sizeHeader" width="140">
        <template #default="{ row }">
          <el-input :model-value="sizeOf(row)" @update:model-value="(v: string) => setSize(row, v)"
            type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" placeholder="尺寸" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column width="120">
        <template #header><span class="req">*</span>数量</template>
        <template #default="{ row }">
          <el-input-number v-model="row.planQty" :min="0" :precision="4" controls-position="right"
            :class="['qty-input', { 'qty-invalid': Number(row.planQty || 0) <= 0 }]" style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="单价" width="110">
        <template #default="{ row }"><el-input-number v-model="row.unitPrice" :min="0" :precision="4" controls-position="right" style="width:100%" :disabled="readonly" /></template>
      </el-table-column>
      <el-table-column label="金额" width="100" align="right">
        <template #default="{ row }">{{ money(row.planQty, row.unitPrice) }}</template>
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
  </el-card>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import VendorSelect from '@/components/vendorSelect/single.vue'
import { getOutsourceProcessAttr } from '@/api/mes/wm/outsourceProcessAttr'
import { resolveBagCraft } from '../docSync'

const props = defineProps<{
  modelValue: any; processOptions: any[]; productSize?: string; printingReq?: string
  shippingReq?: string; productionAttrs?: any[]; lineAttrs?: Record<string, any>; readonly?: boolean
}>()
const emit = defineEmits<{ (e: 'update:modelValue', v: any): void; (e: 'remove'): void }>()

/** 单据固定列在 extAttrs 中的保留键（与后端 WmOutsourceController 保持一致） */
const CRAFT_KEY = 'MATERIAL_CRAFT'
const SIZE_KEY = 'FINISHED_SIZE'

const form = props.modelValue
const vendorRef = ref()
/** 当前展开的明细行（受控，避免编辑属性后自动收起） */
const expandedKeys = ref<string[]>([])
let keySeq = 0

function hasAttrValue(row: any) {
  const attrs = row?.extAttrs || {}
  // 固定列（材料+工艺/成品尺寸）不属于动态属性，不计入展开判断
  return Object.entries(attrs).some(([k, v]) =>
    k !== CRAFT_KEY && k !== SIZE_KEY && v !== null && v !== undefined && String(v).trim() !== '')
}

/** 服务端回显的 extAttrs 是 JSON 字符串，统一转成对象，避免回显丢失与提交类型不匹配 */
function normalizeAttrs(l: any) {
  if (typeof l.extAttrs !== 'string') {
    if (!l.extAttrs) l.extAttrs = {}
    return
  }
  try {
    l.extAttrs = l.extAttrs.trim() ? JSON.parse(l.extAttrs) : {}
  } catch (e) {
    l.extAttrs = {}
  }
}

/** 为每行生成稳定 row-key，并加载工序属性模板（生成单据时也能直接看到属性） */
function syncRows() {
  const lines = props.modelValue?.lines || []
  const autoExpand: string[] = []
  lines.forEach((l: any) => {
    normalizeAttrs(l)
    if (!l.__key) l.__key = 'line-' + (++keySeq)
    // 材料+工艺未填写时，按工序带出默认值并落库，保证导出/打印与页面一致
    if (!String(l.extAttrs?.[CRAFT_KEY] ?? '').trim()) {
      const dv = defaultCraftOf(l)
      if (dv) l.extAttrs[CRAFT_KEY] = dv
    }
    if (!l.attrSchema || !l.attrSchema.length) {
      if (l.processId && !l.__schemaLoading) {
        l.__schemaLoading = true
        getOutsourceProcessAttr(l.processId)
          .then((r: any) => { l.attrSchema = r.data || [] })
          .catch(() => {})
          .finally(() => { l.__schemaLoading = false })
      }
    }
    if (hasAttrValue(l)) autoExpand.push(l.__key)
  })
  if (autoExpand.length) {
    expandedKeys.value = Array.from(new Set([...expandedKeys.value, ...autoExpand]))
  }
}

watch(() => props.modelValue?.lines, () => { syncRows() }, { immediate: true })

function onExpandChange(_row: any, expanded: any) {
  const rows = Array.isArray(expanded) ? expanded : [expanded]
  expandedKeys.value = rows.filter(Boolean).map((r: any) => r.__key)
}

function onVendorSelected(row: any) {
  if (!row) return
  form.vendorId = row.vendorId
  form.vendorCode = row.vendorCode
  form.vendorName = row.vendorName
  // 单头供应商回填到未单独指定供应商的工序行
  ;(form.lines || []).forEach((l: any) => {
    if (!l.vendorId) {
      l.vendorId = row.vendorId
      l.vendorCode = row.vendorCode
      l.vendorName = row.vendorName
    }
  })
}

function onProcessChange(row: any) {
  const p = props.processOptions.find((x: any) => x.processId === row.processId)
  row.processCode = p?.processCode || null
  row.processName = p?.processName || null
  // 切换工序保留「成品尺寸」手填内容；「材料+工艺」默认值随工序变化，重置后重新带出
  const keep: any = {}
  if (row.extAttrs?.[SIZE_KEY] != null) keep[SIZE_KEY] = row.extAttrs[SIZE_KEY]
  row.extAttrs = keep
  const dv = defaultCraftOf(row)
  if (dv) row.extAttrs[CRAFT_KEY] = dv
  row.attrSchema = []
  if (row.processId) {
    getOutsourceProcessAttr(row.processId).then((r: any) => { row.attrSchema = r.data || [] }).catch(() => {})
  }
  if (!row.vendorId && form.vendorId) {
    row.vendorId = form.vendorId
    row.vendorCode = form.vendorCode
    row.vendorName = form.vendorName
  }
}

/** 材料+工艺默认值：制袋→生产属性拼接，包装→工单发货要求，其余→工单印刷要求 */
function defaultCraftOf(row: any) {
  const name = String(row?.processName || '')
  if (name.includes('制袋')) {
    const bag = resolveBagCraft(props.productionAttrs, props.lineAttrs)
    if (bag) return bag
  }
  if (name.includes('包装') && props.shippingReq) return props.shippingReq
  return props.printingReq ?? ''
}

/** 材料+工艺：手填优先，未填时按工序取默认值 */
function craftOf(row: any) {
  const v = row.extAttrs?.[CRAFT_KEY]
  return v !== null && v !== undefined && String(v).trim() !== '' ? v : defaultCraftOf(row)
}
function setCraft(row: any, v: string) {
  if (!row.extAttrs) row.extAttrs = {}
  row.extAttrs[CRAFT_KEY] = v
}

function sizeOf(row: any) {
  return row.extAttrs?.[SIZE_KEY] ?? (props.productSize ?? '')
}

function setSize(row: any, v: string) {
  if (!row.extAttrs) row.extAttrs = {}
  row.extAttrs[SIZE_KEY] = v
}

/** 尺寸列名：印刷工序用「上机尺寸」，其余用「成品尺寸mm」；多工序混合时并列展示 */
const sizeHeader = computed(() => {
  const lines = form.lines || []
  if (!lines.length) return '成品尺寸mm'
  const printCount = lines.filter((l: any) => String(l.processName || '').includes('印刷')).length
  if (printCount === 0) return '成品尺寸mm'
  return printCount === lines.length ? '上机尺寸' : '成品尺寸mm/上机尺寸'
})

/** 优先用控件类型；历史数据没有 widgetType 时兼容 attrType */
function widgetOf(a: any) {
  return String(a.widgetType || a.attrType || 'TEXT').toUpperCase()
}

function attrVal(row: any, a: any) {
  return row.extAttrs?.[a.attrCode] ?? ''
}

function setAttr(row: any, a: any, v: string) {
  if (!row.extAttrs) row.extAttrs = {}
  row.extAttrs[a.attrCode] = v
}

function addLine() {
  form.lines = form.lines || []
  form.lines.push({
    productName: '', planQty: 0, unitPrice: 0, vendorId: form.vendorId, vendorCode: form.vendorCode,
    vendorName: form.vendorName, extAttrs: {}, attrSchema: []
  })
}

/** 复制明细：插入到原行下方，重新生成 row-key 以便属性面板独立展开 */
function copyLine(index: number) {
  const lines = form.lines || []
  const src = lines[index]
  if (!src) return
  const clone = JSON.parse(JSON.stringify(src))
  delete clone.__key
  delete clone.__schemaLoading
  lines.splice(index + 1, 0, clone)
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
.attr-wrap { padding: 8px 16px; background: #fafafa; }
.req { color: #f56c6c; margin-right: 2px; }
.row-ops { display: flex; flex-wrap: nowrap; align-items: center; justify-content: center; white-space: nowrap; }
/* 覆盖全局 .el-button--small 的 0 15px !important 内边距，保证操作列紧凑 */
.row-ops :deep(.el-button) { padding: 0 2px !important; height: 22px; font-size: 12px; }
.row-ops :deep(.el-button + .el-button) { margin-left: 2px; }
.qty-invalid :deep(.el-input__wrapper) { box-shadow: 0 0 0 1px #f56c6c inset; }
:deep(.el-form-item__label) { padding-right: 12px !important; }
</style>
