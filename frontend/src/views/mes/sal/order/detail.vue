<template>
  <div class="app-container">
    <!-- 顶部：返回 + 单号 + 状态 + 导出 -->
    <el-page-header @back="goBack" class="mb16">
      <template #content>
        <span class="header-title">销售订单详情</span>
        <el-tag v-if="order.clientOrderCode || order.orderCode" type="info" class="ml8">{{ order.clientOrderCode || order.orderCode }}</el-tag>
        <el-tag v-if="order.status" :type="statusTagType" class="ml8">{{ statusLabel }}</el-tag>
        <el-progress v-if="order.orderCode" :percentage="Number(order.progressPercent || 0)" :stroke-width="12" style="width:220px;display:inline-flex;vertical-align:middle;margin-left:12px" />
      </template>
      <template #extra>
        <el-button type="primary" plain icon="Printer" @click="printOrder" v-hasPermi="['mes:sal:order:exportDetail']">打印</el-button>
        <el-button type="success" plain icon="Document" @click="exportExcel" v-hasPermi="['mes:sal:order:exportDetail']">导出 Excel</el-button>
      </template>
    </el-page-header>

    <div v-loading="loading">
      <el-card shadow="never" class="mb16">
        <template #header><span>订单信息</span></template>
        <el-descriptions :column="3" size="small" border label-width="100px" class="order-info">
          <el-descriptions-item label="销售订单号">{{ order.orderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="订单名称">{{ order.orderName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="供方主体">{{ signCompanyText }}</el-descriptions-item>
          <el-descriptions-item label="需方主体">{{ order.demanderName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="订单类型">{{ orderTypeText }}</el-descriptions-item>
          <el-descriptions-item v-if="order.sourceOrderType" label="源订单类型">{{ sourceOrderTypeText }}</el-descriptions-item>
          <el-descriptions-item label="订单来源">{{ sourceText }}</el-descriptions-item>
          <el-descriptions-item label="客户编码">{{ order.clientCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="客户名称">{{ order.clientName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="客户PO号">{{ order.clientOrderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="ERP单号">{{ order.externalOrderNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="业务员">{{ order.salesperson || '-' }}</el-descriptions-item>
          <el-descriptions-item label="业务线">{{ businessLineText }}</el-descriptions-item>
          <el-descriptions-item label="是否有样品">{{ order.sampleFlag === 'Y' ? '是' : '否' }}</el-descriptions-item>
          <el-descriptions-item label="是否外发">{{ order.outsourceFlag === 'Y' ? '是' : '否' }}</el-descriptions-item>
          <el-descriptions-item label="是否包装">{{ order.packageFlag === 'Y' ? '是' : '否' }}</el-descriptions-item>
          <el-descriptions-item label="订单日期">{{ fmtDate(order.orderDate) }}</el-descriptions-item>
          <el-descriptions-item label="需求交期">{{ fmtDate(order.requestDate) }}</el-descriptions-item>
          <el-descriptions-item label="总金额">
            <span style="font-weight:bold;color:#f56c6c">{{ order.totalAmount ?? '-' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="付款方式">{{ order.paymentMethod || '-' }}</el-descriptions-item>
          <el-descriptions-item label="生产备注" >{{ order.productionRemark || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ order.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 明细行 -->
      <el-card shadow="never">
        <template #header><span>明细行（共 {{ lines.length }} 行）</span></template>
        <el-table :data="lines" size="small" border class="line-table">
          <el-table-column label="行号" align="center" prop="lineNo" width="60" />
          <el-table-column label="产品图片" align="center" width="80">
            <template #default="s">
              <el-image
                v-if="s.row.productPhoto"
                :src="s.row.productPhoto"
                :preview-src-list="[s.row.productPhoto]"
                preview-teleported
                fit="cover"
                style="width:48px;height:48px"
              />
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="产品编码" align="center" prop="productCode" width="140">
            <template #default="s">{{ s.row.productCode || '-' }}</template>
          </el-table-column>
          <el-table-column label="产品名称" align="center" prop="productName" min-width="140" />
          <el-table-column v-if="isExternalSource" label="MES产品名称" align="center" prop="mesProductName" min-width="140">
            <template #default="s">{{ isExternalAccepted ? (s.row.mesProductName || '-') : '-' }}</template>
          </el-table-column>
          <el-table-column label="产品尺寸" align="center" width="130">
            <template #default="s">{{ s.row.productSize || s.row.productSpc || '-' }}</template>
          </el-table-column>
          <el-table-column label="材质" align="left" prop="material" min-width="150" :show-overflow-tooltip="true">
            <template #default="s">{{ s.row.material || s.row.printingReq || '-' }}</template>
          </el-table-column>
          <el-table-column label="印刷" align="left" prop="printingMode" min-width="130" :show-overflow-tooltip="true">
            <template #default="s">{{ s.row.printingMode || '-' }}</template>
          </el-table-column>
          <el-table-column label="工艺" align="left" prop="processTxt" min-width="160" :show-overflow-tooltip="true">
            <template #default="s">{{ s.row.processTxt || '-' }}</template>
          </el-table-column>
          <el-table-column label="包装方式" align="left" prop="packageReq" min-width="220" />
          <el-table-column label="数量" align="center" prop="quantity" width="90" />
          <el-table-column label="单位" align="center" prop="unitName" width="70" />
          <el-table-column label="单价" align="center" prop="unitPrice" width="90" />
          <el-table-column label="行金额" align="center" prop="lineAmount" width="100" />
          <el-table-column label="已转工单" align="center" prop="quantityProduced" width="90">
            <template #default="s">{{ s.row.quantityProduced || 0 }}</template>
          </el-table-column>
          <el-table-column label="可转数量" align="center" prop="quantityConvertible" width="90" />
          <el-table-column label="需求交期" align="center" width="110">
            <template #default="s">{{ fmtDate(s.row.requestDate) }}</template>
          </el-table-column>
          <el-table-column label="工艺路线" align="center" prop="routeName" min-width="130">
            <template #default="s">{{ isExternalSource && !isExternalAccepted ? '-' : (s.row.routeName || '-') }}</template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 生产工单看板 -->
      <el-card shadow="never" class="mt16">
        <template #header><span>生产工单（{{ workorders.length }}）</span></template>
        <el-table :data="workorders" size="small" border>
          <el-table-column label="工单编码" align="center" width="150">
            <template #default="s"><el-link type="primary" @click="goWorkorderBoard(s.row)">{{ s.row.workorderCode }}</el-link></template>
          </el-table-column>
          <el-table-column label="工单名称" align="center" prop="workorderName" min-width="130" :show-overflow-tooltip="true" />
          <el-table-column label="产品" align="center" prop="productName" min-width="120" :show-overflow-tooltip="true" />
          <el-table-column label="计划/已产" align="center" width="110">
            <template #default="s">{{ s.row.quantityProduced || 0 }}/{{ s.row.quantity || 0 }}</template>
          </el-table-column>
          <el-table-column label="状态" align="center" width="90">
            <template #default="s"><el-tag size="small" :type="({PREPARE:'info',PRODUCING:'warning',COMPLETED:'success',CANCEL:'danger',CLOSED:'info'} as any)[s.row.status] || 'info'">{{ woStatusText(s.row.status) }}</el-tag></template>
          </el-table-column>
          <el-table-column label="工序进度" align="center" min-width="220">
            <template #default="s">
              <div v-if="s.row.steps && s.row.steps.length" class="wo-chips">
                <el-tooltip v-for="(st, i) in s.row.steps" :key="i" :content="st.processName + ' ' + stepPct(st) + '%'" placement="top">
                  <span class="wo-chip" :class="{ done: stepPct(st) >= 100 }">{{ st.processName }}<em>{{ stepPct(st) }}%</em></span>
                </el-tooltip>
              </div>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="140">
            <template #default="s">
              <el-button link type="primary" size="small" @click="goWorkorderBoard(s.row)">看板</el-button>
              <el-button link type="primary" size="small" @click="copyWorkorder(s.row)" v-hasPermi="['mes:pro:workorder:add']">复制</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <!-- 创建/更新审计 -->
      <div class="audit-footer">
        创建人：{{ order.createBy || '-' }}　创建时间：{{ fmtDateTime(order.createTime) }}
        <span v-if="order.updateBy">　|　更新人：{{ order.updateBy }}　更新时间：{{ fmtDateTime(order.updateTime) }}</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, getCurrentInstance } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOrderBoard, fetchOrderPdf } from '@/api/mes/sal/order'
import { printPdfBlob } from '@/utils/pdfPrint'
import type { SalOrder, SalOrderLine } from '@/types'

const { proxy } = getCurrentInstance() as any
const { mes_sal_order_status: statusDict, mes_sal_order_type: orderTypeDict, mes_source_order_type: sourceOrderTypeDict, sys_company: signCompanyDict } = proxy.useDict('mes_sal_order_status', 'mes_sal_order_type', 'mes_source_order_type', 'sys_company')

const route = useRoute()
const router = useRouter()
const orderId = computed(() => Number(route.query.orderId))
const loading = ref(false)
const order = ref<SalOrder>({} as SalOrder)
const lines = ref<SalOrderLine[]>([])
const workorders = ref<any[]>([])

const statusLabel = computed(() => {
  const v = order.value.status
  const d = statusDict.value?.find((x: any) => x.value === v || x.dictValue === v)
  return d ? (d.label || d.dictLabel) : (v || '')
})
const statusTagType = computed(() => {
  const map: Record<string, string> = { PENDING_ACCEPT: 'info', CONFIRMED: 'success', PRODUCING: 'warning', SHIPPED: 'primary', CLOSED: 'info', CANCEL: 'danger' }
  return map[order.value.status || ''] || 'info'
})
const orderTypeText = computed(() => {
  const v = order.value.orderType
  const d = orderTypeDict.value?.find((x: any) => x.value === v || x.dictValue === v)
  return d ? (d.label || d.dictLabel) : (v || '-')
})
const sourceOrderTypeText = computed(() => {
  const v = order.value.sourceOrderType
  const d = sourceOrderTypeDict.value?.find((x: any) => x.value === v || x.dictValue === v)
  return d ? (d.label || d.dictLabel) : (v || '-')
})
const businessLineText = computed(() => ({ DOMESTIC: '内贸', FOREIGN: '外贸', SPOT: '现货' }[order.value.businessLine || ''] || order.value.businessLine || '-'))
const signCompanyText = computed(() => {
  const v = order.value.signCompany
  const d = signCompanyDict.value?.find((x: any) => x.value === v || x.dictValue === v)
  return d ? (d.label || d.dictLabel) : (v || '-')
})
const sourceText = computed(() => ({ 1: '直接新增', 2: 'CRM系统', 3: 'ERP系统' }[String(order.value.source)] || '-'))
/** 外部来源单据（ERP/SRM）才有「源产品名称 vs MES 产品名称」两列 */
const isExternalSource = computed(() => ['ERP', 'SRM'].includes(order.value.sourceSystem || ''))
/** 外部单据未接单前尚未生成 MES 产品/工艺路线，不展示预匹配结果 */
const isExternalAccepted = computed(() => !['PENDING_ACCEPT', 'REJECTED'].includes(order.value.status || ''))

function fmtDate(v?: string): string {
  return v ? proxy.parseTime(v, '{y}-{m}-{d}') : '-'
}
function fmtDateTime(v?: string): string {
  return v ? proxy.parseTime(v, '{y}-{m}-{d} {h}:{i}:{s}') : '-'
}

function loadDetail() {
  if (!orderId.value) return
  loading.value = true
  getOrderBoard(orderId.value).then(r => {
    if (r.data) {
      const o = r.data.order || {}
      order.value = o
      lines.value = o.lines || []
      workorders.value = r.data.workorders || []
    }
  }).finally(() => { loading.value = false })
}

function goWorkorderBoard(wo: any) {
  router.push({ path: '/mes/pro/workorder_board', query: { workorderId: wo.workorderId } })
}
function copyWorkorder(wo: any) {
  router.push({ path: '/mes/pro/workorder_edit', query: { mode: 'copy', sourceWorkorderId: wo.workorderId } })
}
function woStatusText(s?: string): string {
  return ({ PREPARE: '待生产', PRODUCING: '生产中', COMPLETED: '已完成', CANCEL: '已取消', CLOSED: '已关闭' } as any)[s || ''] || s || ''
}
function stepPct(s: any): number {
  if (s.done) return 100
  const q = Number(s.quantity) || 0, p = Number(s.quantityProduced) || 0
  return q <= 0 ? 0 : Math.min(100, Math.round(p / q * 100))
}

/** 打印：取 PDF blob 后直接调起系统打印，不下载 */
function printOrder() {
  if (!orderId.value) return
  fetchOrderPdf(orderId.value).then(blob => printPdfBlob(blob)).catch(() => {})
}
function exportExcel() {
  proxy.download('mes/sal/order/exportExcel/' + orderId.value, {}, `sal_order_${order.value.orderCode}.xlsx`)
}
function goBack() {
  router.push('/mes/sal/order')
}

loadDetail()
</script>

<style scoped>
.mb16 { margin-bottom: 16px; }
.ml8 { margin-left: 8px; }
.mt16 { margin-top: 16px; }
.header-title { font-weight: bold; font-size: 16px; margin-right: 8px; }
.audit-footer { color: #909399; font-size: 12px; margin-top: 12px; text-align: right; }
/* 订单信息：标题列固定 100px 不换行，内容列等宽（固定表格布局），避免长内容撑变形 */
.order-info :deep(.el-descriptions__table) {
  table-layout: fixed;
  width: 100%;
}
.order-info :deep(.el-descriptions__label) {
  width: 100px;
  min-width: 100px;
  white-space: nowrap;
}
.order-info :deep(.el-descriptions__content) {
  width: auto;
  white-space: normal;
  word-break: break-all;
}
/* 明细行：完整展示内容，按需自动换行，不隐藏 */
.line-table :deep(.el-table__cell) { vertical-align: top; }
.line-table :deep(.cell) {
  white-space: pre-wrap !important;
  word-break: break-all !important;
  overflow: visible !important;
  text-overflow: clip !important;
  line-height: 1.5;
}
.wo-chips { display: flex; flex-wrap: wrap; gap: 6px; justify-content: center; }
.wo-chip {
  display: inline-flex; align-items: center; gap: 4px; font-size: 12px;
  padding: 2px 8px; border-radius: 10px; white-space: nowrap;
  color: #909399; background: #f4f4f5; border: 1px solid #e9e9eb;
}
.wo-chip.done { color: #67c23a; background: #f0f9eb; border-color: #e1f3d8; }
.wo-chip em { font-style: normal; opacity: .85; }
</style>
