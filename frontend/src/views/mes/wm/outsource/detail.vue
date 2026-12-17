<template>
  <div class="app-container">
    <!-- 顶部：返回 + 单号 + 状态 + 导出/打印 -->
    <el-page-header @back="goBack" class="mb16">
      <template #content>
        <span class="header-title">加工单详情</span>
        <el-tag v-if="detail.orderCode" type="info" class="ml8">{{ detail.orderCode }}</el-tag>
        <dict-tag v-if="detail.status" :options="mes_outsource_status" :value="detail.status" class="ml8" />
      </template>
      <template #extra>
        <el-button type="success" plain icon="Document" :disabled="!detail.orderId" @click="exportExcel"
          v-hasPermi="['mes:wm:outsource:query']">导出 Excel</el-button>
        <el-button type="primary" plain icon="Printer" :disabled="!detail.orderId" @click="printPdf"
          v-hasPermi="['mes:wm:outsource:query']">打印 PDF</el-button>
      </template>
    </el-page-header>

    <div v-loading="loading">
      <!-- 单据信息：字段与工单「单据配置」新增加工单表单保持一致 -->
      <el-card shadow="never" class="mb16">
        <template #header><span>单据信息</span></template>
        <el-descriptions :column="3" size="small" border>
          <el-descriptions-item label="单据标题">{{ detail.docTitle || '加工单' }}</el-descriptions-item>
          <el-descriptions-item label="外协单号">{{ detail.orderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <dict-tag :options="mes_outsource_status" :value="detail.status" />
          </el-descriptions-item>
          <el-descriptions-item label="加工类型">
            <dict-tag :options="mes_outsource_supplier_type" :value="detail.supplierType" />
          </el-descriptions-item>
          <el-descriptions-item label="加工商">{{ detail.vendorName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="来源类型">
            <dict-tag :options="mes_outsource_type" :value="detail.sourceType" />
          </el-descriptions-item>
          <el-descriptions-item label="工单编码">{{ detail.workorderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="下单日期">{{ fmtDate(detail.orderDate) }}</el-descriptions-item>
          <el-descriptions-item label="申购人">{{ detail.purchaser || '-' }}</el-descriptions-item>
          <el-descriptions-item label="发料总量">
            {{ detail.issueTotalQty != null ? detail.issueTotalQty + '吨' : '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="收货总量">
            {{ detail.recptTotalQty ? detail.recptTotalQty + '吨' : '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="报工ID">{{ detail.feedbackId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="送货地址" :span="2">{{ detail.deliveryAddress || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 发料明细：保留，新增发料状态列 -->
      <el-card shadow="never" class="mb16">
        <template #header><span>发料明细（共 {{ (detail.issueLines || []).length }} 行）</span></template>
        <el-table :data="detail.issueLines || []" border size="small">
          <el-table-column label="物料编码" prop="itemCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="物料名称" prop="itemName" min-width="120" show-overflow-tooltip />
          <el-table-column label="规格" prop="specification" min-width="120" show-overflow-tooltip />
          <el-table-column label="数量" prop="quantity" width="90" :show-overflow-tooltip="true" />
          <el-table-column label="单位" prop="unitName" width="60" :show-overflow-tooltip="true" />
          <el-table-column label="母卷编号" prop="instanceCode" width="150" :show-overflow-tooltip="true" />
          <el-table-column label="批次" prop="batchCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="仓库" prop="warehouseName" width="100" :show-overflow-tooltip="true" />
          <el-table-column label="状态" width="90" align="center">
            <template #default>
              <el-tag :type="issueStatus.type" size="small">{{ issueStatus.label }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 收货明细 -->
      <el-card v-if="(detail.recptLines || []).length" shadow="never" class="mb16">
        <template #header><span>收货明细（共 {{ detail.recptLines.length }} 行）</span></template>
        <el-table :data="detail.recptLines" border size="small">
          <el-table-column label="物料编码" prop="itemCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="物料名称" prop="itemName" min-width="120" show-overflow-tooltip />
          <el-table-column label="规格" prop="specification" min-width="120" show-overflow-tooltip />
          <el-table-column label="数量" prop="quantity" width="90" :show-overflow-tooltip="true" />
          <el-table-column label="单位" prop="unitName" width="60" :show-overflow-tooltip="true" />
          <el-table-column label="仓库" prop="warehouseName" width="100" :show-overflow-tooltip="true" />
        </el-table>
      </el-card>

      <!-- 工序明细：列与新增加工单明细一致 -->
      <el-card v-if="(detail.processLines || []).length" shadow="never">
        <template #header><span>工序明细（共 {{ detail.processLines.length }} 行）</span></template>
        <el-table :data="detail.processLines" border size="small">
          <el-table-column label="序号" prop="seq" width="60" align="center" />
          <el-table-column label="产品名称" prop="productName" min-width="140" :show-overflow-tooltip="true" />
          <el-table-column label="工序" prop="processName" min-width="110" :show-overflow-tooltip="true" />
          <el-table-column label="材料+工艺" min-width="150" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ craftOf(row) }}</template>
          </el-table-column>
          <el-table-column :label="sizeHeader" width="130" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ sizeOf(row) }}</template>
          </el-table-column>
          <el-table-column label="数量" prop="planQty" width="90" align="center" />
          <el-table-column label="完成数量" prop="doneQty" width="90" align="center" />
          <el-table-column label="单价" prop="unitPrice" width="90" align="center" />
          <el-table-column label="金额" width="100" align="right">
            <template #default="{ row }">{{ moneyOf(row) }}</template>
          </el-table-column>
          <el-table-column label="送货日期" width="110" align="center">
            <template #default="{ row }">{{ fmtDate(row.expectedDate) }}</template>
          </el-table-column>
          <el-table-column label="备注" prop="remark" min-width="110" :show-overflow-tooltip="true" />
          <el-table-column label="扩展属性" min-width="180" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ attrText(row) }}</template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, getCurrentInstance } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOutsource } from '@/api/mes/wm/outsource'
import { getOutsourceProcessAttr } from '@/api/mes/wm/outsourceProcessAttr'
import { exportProcessDocExcel, fetchProcessDocPdf } from '@/api/mes/pro/workorderFull'
import { printPdfBlob } from '@/utils/pdfPrint'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const router = useRouter()
const { mes_outsource_status, mes_outsource_type, mes_outsource_supplier_type } =
  proxy.useDict('mes_outsource_status', 'mes_outsource_type', 'mes_outsource_supplier_type')

/** 单据固定列在 extAttrs 中的保留键（与开单页 ProcessDocCard 一致） */
const CRAFT_KEY = 'MATERIAL_CRAFT'
const SIZE_KEY = 'FINISHED_SIZE'

const orderId = computed(() => Number(route.query.orderId))
const loading = ref(false)
const detail = ref<any>({})
/** 工序属性模板：processId → 属性列表（attrCode/attrName） */
const schemaMap = ref<Record<number, any[]>>({})

function loadDetail() {
  if (!orderId.value) return
  loading.value = true
  getOutsource(orderId.value).then((r: any) => {
    detail.value = r.data || {}
    loadAttrSchemas()
  }).catch(() => {}).finally(() => { loading.value = false })
}

/** 按工序加载扩展属性模板，用于把 JSON 键翻译成「属性名称」 */
function loadAttrSchemas() {
  const processIds = Array.from(new Set(
    (detail.value.processLines || []).map((l: any) => l.processId).filter(Boolean)
  ))
  processIds.forEach((pid: any) => {
    getOutsourceProcessAttr(pid)
      .then((r: any) => { schemaMap.value[pid] = r.data || [] })
      .catch(() => {})
  })
}

/** extAttrs 为 JSON 字符串，统一转成对象 */
function parseAttrs(row: any): Record<string, any> {
  const v = row?.extAttrs
  if (!v) return {}
  if (typeof v !== 'string') return v
  try {
    return JSON.parse(v) || {}
  } catch (e) {
    return {}
  }
}

function craftOf(row: any): string {
  return parseAttrs(row)[CRAFT_KEY] || '-'
}

function sizeOf(row: any): string {
  return parseAttrs(row)[SIZE_KEY] || '-'
}

/** 尺寸列名：全部为印刷工序用「上机尺寸」，其余用「成品尺寸mm」 */
const sizeHeader = computed(() => {
  const lines = detail.value.processLines || []
  if (!lines.length) return '成品尺寸mm'
  return lines.every((l: any) => String(l.processName || '').includes('印刷')) ? '上机尺寸' : '成品尺寸mm'
})

/** 扩展属性展示：属性名称 + 值（材料+工艺/尺寸已有独立列，不重复展示） */
function attrText(row: any): string {
  const attrs = parseAttrs(row)
  const schema = schemaMap.value[row.processId] || []
  const pairs: string[] = []
  if (schema.length) {
    schema.forEach((a: any) => {
      if (a.attrCode === CRAFT_KEY || a.attrCode === SIZE_KEY) return
      const v = attrs[a.attrCode]
      if (v === null || v === undefined || String(v).trim() === '') return
      pairs.push(`${a.attrName || a.attrCode}：${v}`)
    })
  } else {
    Object.entries(attrs).forEach(([k, v]) => {
      if (k === CRAFT_KEY || k === SIZE_KEY) return
      if (v === null || v === undefined || String(v).trim() === '') return
      pairs.push(`${k}：${v}`)
    })
  }
  return pairs.length ? pairs.join('；') : '-'
}

/** 金额优先用落库值，缺失时按数量×单价计算 */
function moneyOf(row: any): string {
  if (row?.amount !== null && row?.amount !== undefined) return String(row.amount)
  return (Number(row?.planQty || 0) * Number(row?.unitPrice || 0)).toFixed(2)
}

/** 发料状态：草稿单未发料，执行发料后为已发料 */
const issueStatus = computed(() =>
  detail.value.status === 'DRAFT'
    ? { label: '未发料', type: 'info' }
    : { label: '已发料', type: 'success' }
)

function fmtDate(v?: string): string {
  return v ? proxy.parseTime(v, '{y}-{m}-{d}') : '-'
}

/** 单据文件名：加工商 + 单据标题 + 单号（与工单开单页「已生成单据」导出一致） */
function docBaseName() {
  const parts = [detail.value.vendorName, detail.value.docTitle || '加工单', detail.value.orderCode]
  return parts.map(v => String(v ?? '').trim()).filter(Boolean).join('_')
}

function exportExcel() {
  exportProcessDocExcel(orderId.value, docBaseName() + '.xlsx')
}

function printPdf() {
  fetchProcessDocPdf(orderId.value).then((blob: Blob) => printPdfBlob(blob)).catch(() => {})
}

function goBack() {
  router.push('/mes/pro/outsource')
}

loadDetail()
</script>

<style scoped>
.mb16 { margin-bottom: 16px; }
.ml8 { margin-left: 8px; }
.header-title { font-weight: bold; font-size: 16px; margin-right: 8px; }
</style>
