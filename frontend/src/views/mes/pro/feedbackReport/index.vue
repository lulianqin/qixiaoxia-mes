<template>
  <div class="app-container">
    <el-tabs v-model="reportType" @tab-change="onReportTypeChange">
      <el-tab-pane label="印刷日报" name="PRINT_DAILY" />
      <el-tab-pane label="制袋日报" name="BAG_DAILY" />
      <el-tab-pane label="总表" name="ORDER_SUMMARY" />
    </el-tabs>

    <el-form :model="query" :inline="true" label-width="80px">
      <el-form-item label="报表模板" required>
        <el-select v-model="query.templateId" filterable placeholder="请选择模板" style="width: 220px" @change="onTemplateChange">
          <el-option v-for="t in templateOptions" :key="t.templateId" :label="t.templateName" :value="t.templateId" />
        </el-select>
      </el-form-item>
      <el-form-item label="日期范围">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="-"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 240px"
        />
      </el-form-item>
      <el-form-item v-if="isDaily" label="机台号">
        <el-select v-model="query.workstationId" placeholder="全部机台" clearable filterable style="width: 160px">
          <el-option v-for="w in workstationOptions" :key="w.workstationId" :label="w.workstationName" :value="w.workstationId" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!isDaily" label="工单状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option label="已完成" value="COMPLETED" />
          <el-option label="生产中" value="PRODUCING" />
          <el-option label="待生产" value="PREPARE" />
          <el-option label="已关闭" value="CLOSED" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="订单号/产品/工单" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        <el-button type="warning" plain icon="Download" :disabled="!query.templateId" @click="handleExport" v-hasPermi="['mes:pro:feedbackReport:export']">导出</el-button>
      </el-form-item>
    </el-form>

    <el-table
      v-if="displayColumns.length > 0"
      v-loading="loading"
      :data="rows"
      border
      show-summary
      :summary-method="getSummaries"
    >
      <el-table-column
        v-for="col in displayColumns"
        :key="col.columnKey + '-' + (col.columnId || col.extParamName || '')"
        :label="col.columnLabel"
        :width="col.width || undefined"
        :min-width="col.width ? undefined : 110"
        :align="col.align || 'center'"
        show-overflow-tooltip
      >
        <template #default="{ row }">{{ cellText(row, col) }}</template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="请选择报表模板" :image-size="80" />
    <el-empty v-if="displayColumns.length > 0 && rows.length === 0 && !loading" description="暂无数据" :image-size="60" />
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, getCurrentInstance, onMounted } from 'vue'
import { getReportTemplateOptions, getReportTemplate } from '@/api/mes/pro/reportTemplate'
import { getFeedbackReportData, exportFeedbackReport } from '@/api/mes/pro/feedbackReport'
import { listWorkstation } from '@/api/mes/md/workstation'

const { proxy } = getCurrentInstance() as any
const reportType = ref('PRINT_DAILY')
const templateOptions = ref<any[]>([])
const templateColumns = ref<any[]>([])
const autoExtNames = ref<string[]>([])
const rows = ref<any[]>([])
const loading = ref(false)
const workstationOptions = ref<any[]>([])
const dateRange = ref<[string, string] | []>([])

const now = new Date()
const firstDay = new Date(now.getFullYear(), now.getMonth(), 1)
const fmt = (d: Date) => proxy.parseTime(d, '{y}-{m}-{d}')
dateRange.value = [fmt(firstDay), fmt(now)]

const query = reactive<any>({
  templateId: null,
  workstationId: null,
  status: '',
  keyword: '',
})

const isDaily = computed(() => reportType.value !== 'ORDER_SUMMARY')

const autoExtColumns = computed(() => {
  const covered = new Set(
    templateColumns.value.filter((c: any) => c.columnType === 'EXT').map((c: any) => c.extParamName)
  )
  return autoExtNames.value
    .filter((name) => !covered.has(name))
    .map((name) => ({
      columnKey: 'ext:' + name,
      columnLabel: name,
      columnType: 'EXT',
      extParamName: name,
      align: 'center',
      width: 100,
    }))
})

const displayColumns = computed(() => [...templateColumns.value, ...autoExtColumns.value])

function loadWorkstations() {
  listWorkstation({ pageNum: 1, pageSize: 999, enableFlag: '1' } as any).then((res: any) => {
    workstationOptions.value = res.rows || []
  })
}

function loadTemplateOptions() {
  templateOptions.value = []
  templateColumns.value = []
  autoExtNames.value = []
  rows.value = []
  query.templateId = null
  getReportTemplateOptions(reportType.value).then((res: any) => {
    templateOptions.value = res.data || []
    if (templateOptions.value.length > 0) {
      query.templateId = templateOptions.value[0].templateId
      onTemplateChange(query.templateId)
    }
  })
}

function onTemplateChange(templateId: number) {
  if (!templateId) return
  getReportTemplate(templateId).then((res: any) => {
    const data = res.data || {}
    templateColumns.value = (data.columns || []).filter((c: any) => c.visibleFlag !== 'N')
    loadData()
  })
}

function buildParams() {
  const params: any = {
    reportType: reportType.value,
    templateId: query.templateId,
    workstationId: isDaily.value ? (query.workstationId || undefined) : undefined,
    status: !isDaily.value ? (query.status || undefined) : undefined,
    keyword: query.keyword || undefined,
  }
  const range = dateRange.value as string[]
  if (range && range.length === 2) {
    params.beginTime = range[0] + ' 00:00:00'
    params.endTime = range[1] + ' 23:59:59'
  }
  return params
}

function loadData() {
  if (!query.templateId) return
  loading.value = true
  getFeedbackReportData(buildParams()).then((res: any) => {
    const data = res.data || {}
    rows.value = data.rows || []
    autoExtNames.value = data.extColumns || []
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  loadData()
}

function onReportTypeChange() {
  loadTemplateOptions()
}

function resetQuery() {
  query.workstationId = null
  query.status = ''
  query.keyword = ''
  dateRange.value = [fmt(firstDay), fmt(now)]
  loadData()
}

function cellText(row: any, col: any) {
  if (col.columnType === 'EXT') {
    const value = row.extValues ? row.extValues[col.extParamName] : ''
    return value == null ? '' : value
  }
  const key = col.columnKey
  const value = row[key]
  if (key === 'lossRate') {
    return value == null ? '' : (Number(value) * 100).toFixed(2) + '%'
  }
  if (key === 'bagLossRate') {
    return value == null ? '' : value + '%'
  }
  return value == null ? '' : value
}

function getSummaries(param: any) {
  const { columns, data } = param
  return columns.map((_: any, index: number) => {
    const cfg = displayColumns.value[index]
    if (!cfg) return ''
    if (index === 0) return '合计'
    if (cfg.columnKey === 'lossRate') {
      const values = data.map((r: any) => Number(r.lossRate)).filter((v: number) => !isNaN(v))
      return values.length ? ((values.reduce((a: number, b: number) => a + b, 0) / values.length) * 100).toFixed(2) + '%' : ''
    }
    const shouldSum = cfg.summaryType === 'SUM' || (cfg.columnType === 'EXT' && data.some((r: any) => !isNaN(Number((r.extValues || {})[cfg.extParamName]))))
    if (!shouldSum) return ''
    let total = 0
    let hasNumber = false
    data.forEach((r: any) => {
      const raw = cfg.columnType === 'EXT' ? (r.extValues || {})[cfg.extParamName] : r[cfg.columnKey]
      const num = Number(raw)
      if (!isNaN(num) && raw !== null && raw !== '') {
        total += num
        hasNumber = true
      }
    })
    return hasNumber ? total.toFixed(2) : ''
  })
}

function handleExport() {
  if (!query.templateId) {
    proxy.$modal.msgWarning('请先选择报表模板')
    return
  }
  const template = templateOptions.value.find((t) => t.templateId === query.templateId)
  exportFeedbackReport(buildParams(), (template ? template.templateName : '报工报表'))
}

onMounted(() => {
  loadWorkstations()
  loadTemplateOptions()
})
</script>

<style scoped>
:deep(.el-form-item__label) { padding-right: 12px !important; }
</style>
