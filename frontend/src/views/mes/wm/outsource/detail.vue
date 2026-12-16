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
      <!-- 单据信息 -->
      <el-card shadow="never" class="mb16">
        <template #header><span>单据信息</span></template>
        <el-descriptions :column="3" size="small" border>
          <el-descriptions-item label="外协单号">{{ detail.orderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="来源类型">
            <dict-tag :options="mes_outsource_type" :value="detail.sourceType" />
          </el-descriptions-item>
          <el-descriptions-item label="加工类型">
            <dict-tag :options="mes_outsource_supplier_type" :value="detail.supplierType" />
          </el-descriptions-item>
          <el-descriptions-item label="外协厂商">{{ detail.vendorName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="工单编码">{{ detail.workorderCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="工序">{{ detail.processName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <dict-tag :options="mes_outsource_status" :value="detail.status" />
          </el-descriptions-item>
          <el-descriptions-item label="发料总量">
            {{ detail.issueTotalQty != null ? detail.issueTotalQty + '吨' : '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="收货总量">
            {{ detail.recptTotalQty ? detail.recptTotalQty + '吨' : '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="报工ID">{{ detail.feedbackId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="单据标题" :span="2">{{ detail.docTitle || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 发料明细 -->
      <el-card shadow="never" class="mb16">
        <template #header><span>发料明细（共 {{ (detail.issueLines || []).length }} 行）</span></template>
        <el-table :data="detail.issueLines || []" border size="small">
          <el-table-column label="物料编码" prop="itemCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="物料名称" prop="itemName" min-width="120" show-overflow-tooltip />
          <el-table-column label="数量" prop="quantity" width="90" :show-overflow-tooltip="true" />
          <el-table-column label="单位" prop="unitName" width="60" :show-overflow-tooltip="true" />
          <el-table-column label="母卷编号" prop="instanceCode" width="150" :show-overflow-tooltip="true" />
          <el-table-column label="批次" prop="batchCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="仓库" prop="warehouseName" width="100" :show-overflow-tooltip="true" />
        </el-table>
      </el-card>

      <!-- 收货明细 -->
      <el-card v-if="(detail.recptLines || []).length" shadow="never" class="mb16">
        <template #header><span>收货明细（共 {{ detail.recptLines.length }} 行）</span></template>
        <el-table :data="detail.recptLines" border size="small">
          <el-table-column label="物料编码" prop="itemCode" width="120" :show-overflow-tooltip="true" />
          <el-table-column label="物料名称" prop="itemName" min-width="120" show-overflow-tooltip />
          <el-table-column label="数量" prop="quantity" width="90" :show-overflow-tooltip="true" />
          <el-table-column label="单位" prop="unitName" width="60" :show-overflow-tooltip="true" />
          <el-table-column label="仓库" prop="warehouseName" width="100" :show-overflow-tooltip="true" />
        </el-table>
      </el-card>

      <!-- 工序明细 -->
      <el-card v-if="(detail.processLines || []).length" shadow="never">
        <template #header><span>工序明细（共 {{ detail.processLines.length }} 行）</span></template>
        <el-table :data="detail.processLines" border size="small">
          <el-table-column label="序号" prop="seq" width="60" align="center" />
          <el-table-column label="工序" prop="processName" min-width="120" :show-overflow-tooltip="true" />
          <el-table-column label="计划数量" prop="planQty" width="100" align="center" />
          <el-table-column label="完成数量" prop="doneQty" width="100" align="center" />
          <el-table-column label="扩展属性" prop="extAttrs" min-width="160" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ row.extAttrs || '-' }}</template>
          </el-table-column>
          <el-table-column label="备注" prop="remark" min-width="120" :show-overflow-tooltip="true" />
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, getCurrentInstance } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getOutsource } from '@/api/mes/wm/outsource'
import { exportProcessDocExcel, fetchProcessDocPdf } from '@/api/mes/pro/workorderFull'
import { printPdfBlob } from '@/utils/pdfPrint'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const router = useRouter()
const { mes_outsource_status, mes_outsource_type, mes_outsource_supplier_type } =
  proxy.useDict('mes_outsource_status', 'mes_outsource_type', 'mes_outsource_supplier_type')

const orderId = computed(() => Number(route.query.orderId))
const loading = ref(false)
const detail = ref<any>({})

function loadDetail() {
  if (!orderId.value) return
  loading.value = true
  getOutsource(orderId.value).then((r: any) => {
    detail.value = r.data || {}
  }).catch(() => {}).finally(() => { loading.value = false })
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
