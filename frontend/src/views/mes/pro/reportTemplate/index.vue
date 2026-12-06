<template>
  <div class="app-container">
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="模板编码" prop="templateCode">
        <el-input v-model="queryParams.templateCode" placeholder="请输入模板编码" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="模板名称" prop="templateName">
        <el-input v-model="queryParams.templateName" placeholder="请输入模板名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="启用" prop="enableFlag">
        <el-select v-model="queryParams.enableFlag" placeholder="全部" clearable style="width: 120px">
          <el-option label="启用" value="1" />
          <el-option label="停用" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mes:pro:reportTemplate:add']">新增</el-button>
      </el-col>
    </el-row>

    <el-table v-loading="loading" :data="templateList" border>
      <el-table-column label="模板编码" align="center" prop="templateCode" min-width="150" :show-overflow-tooltip="true" />
      <el-table-column label="模板名称" align="center" prop="templateName" min-width="160" :show-overflow-tooltip="true" />
      <el-table-column label="报表类型" align="center" width="110">
        <template #default="{ row }">{{ reportTypeLabel(row.reportType) }}</template>
      </el-table-column>
      <el-table-column label="绑定工序" align="center" prop="processName" min-width="120" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.processName || '全部工序' }}</template>
      </el-table-column>
      <el-table-column label="说明" align="center" prop="description" min-width="180" :show-overflow-tooltip="true" />
      <el-table-column label="启用" align="center" width="80">
        <template #default="{ row }">
          <el-tag :type="row.enableFlag === '1' ? 'success' : 'info'">{{ row.enableFlag === '1' ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" :show-overflow-tooltip="true" />
      <el-table-column label="操作" align="center" width="160" class-name="small-padding fixed-width">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="handleUpdate(row)" v-hasPermi="['mes:pro:reportTemplate:edit']">修改</el-button>
          <el-button link type="danger" size="small" @click="handleDelete(row)" v-hasPermi="['mes:pro:reportTemplate:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <el-dialog :title="title" v-model="open" width="1100px" top="4vh" append-to-body :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row>
          <el-col :span="6">
            <el-form-item label="报表类型" prop="reportType">
              <el-select v-model="form.reportType" style="width: 100%">
                <el-option label="印刷日报" value="PRINT_DAILY" />
                <el-option label="制袋日报" value="BAG_DAILY" />
                <el-option label="总表" value="ORDER_SUMMARY" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="模板编码" prop="templateCode">
              <el-input v-model="form.templateCode" placeholder="如 PRINT_FEEDBACK" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="模板名称" prop="templateName">
              <el-input v-model="form.templateName" placeholder="如：印刷日报" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="绑定工序">
              <el-select v-model="form.processId" placeholder="全部工序" clearable filterable style="width: 100%" @change="onProcessChange">
                <el-option v-for="p in processOptions" :key="p.processId" :label="p.processName" :value="p.processId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="8">
            <el-form-item label="是否启用">
              <el-radio-group v-model="form.enableFlag">
                <el-radio label="1">启用</el-radio>
                <el-radio label="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="说明">
              <el-input v-model="form.description" placeholder="模板用途说明" maxlength="500" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="columns-title">列配置</div>
      <report-column-editor v-model="form.columns" :report-type="form.reportType" />

      <template #footer>
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="open = false">取 消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, getCurrentInstance, onMounted } from 'vue'
import {
  listReportTemplate,
  getReportTemplate,
  addReportTemplate,
  updateReportTemplate,
  delReportTemplate,
} from '@/api/mes/pro/reportTemplate'
import { listAllProcess } from '@/api/mes/pro/process'
import ReportColumnEditor from './components/ReportColumnEditor.vue'

const { proxy } = getCurrentInstance() as any
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const templateList = ref<any[]>([])
const processOptions = ref<any[]>([])
const open = ref(false)
const title = ref('')
const formRef = ref()

const queryParams = reactive<any>({
  pageNum: 1,
  pageSize: 10,
  templateCode: '',
  templateName: '',
  enableFlag: '',
})

const form = reactive<any>({
  templateId: null,
  templateCode: '',
  templateName: '',
  reportType: 'PRINT_DAILY',
  processId: null,
  processName: '',
  description: '',
  enableFlag: '1',
  columns: [],
})

const rules = {
  reportType: [{ required: true, message: '请选择报表类型', trigger: 'change' }],
  templateCode: [{ required: true, message: '请输入模板编码', trigger: 'blur' }],
  templateName: [{ required: true, message: '请输入模板名称', trigger: 'blur' }],
}

const REPORT_TYPE_LABEL: Record<string, string> = {
  PRINT_DAILY: '印刷日报',
  BAG_DAILY: '制袋日报',
  ORDER_SUMMARY: '总表',
}
function reportTypeLabel(value: string) {
  return REPORT_TYPE_LABEL[value] || value || ''
}

function getList() {
  loading.value = true
  listReportTemplate(queryParams).then((res: any) => {
    templateList.value = res.rows || []
    total.value = res.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  queryParams.templateCode = ''
  queryParams.templateName = ''
  queryParams.enableFlag = ''
  handleQuery()
}

function resetForm() {
  form.templateId = null
  form.templateCode = ''
  form.templateName = ''
  form.reportType = 'PRINT_DAILY'
  form.processId = null
  form.processName = ''
  form.description = ''
  form.enableFlag = '1'
  form.columns = []
  formRef.value?.clearValidate()
}

function handleAdd() {
  resetForm()
  open.value = true
  title.value = '新增报表模板'
}

function handleUpdate(row: any) {
  resetForm()
  getReportTemplate(row.templateId).then((res: any) => {
    const data = res.data || {}
    form.templateId = data.templateId
    form.templateCode = data.templateCode
    form.templateName = data.templateName
    form.reportType = data.reportType || 'PRINT_DAILY'
    form.processId = data.processId
    form.processName = data.processName || ''
    form.description = data.description || ''
    form.enableFlag = data.enableFlag || '1'
    form.columns = data.columns || []
    open.value = true
    title.value = '修改报表模板'
  })
}

function onProcessChange(processId: number) {
  const process = processOptions.value.find(p => p.processId === processId)
  form.processName = process ? process.processName : ''
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (form.columns.length === 0) {
      proxy.$modal.msgWarning('请至少配置一列')
      return
    }
    const request = form.templateId ? updateReportTemplate(form) : addReportTemplate(form)
    request.then(() => {
      proxy.$modal.msgSuccess(form.templateId ? '修改成功' : '新增成功')
      open.value = false
      getList()
    })
  })
}

function handleDelete(row: any) {
  proxy.$modal.confirm('确认删除报表模板「' + row.templateName + '」？').then(() => {
    return delReportTemplate(row.templateId)
  }).then(() => {
    proxy.$modal.msgSuccess('删除成功')
    getList()
  }).catch(() => {})
}

onMounted(() => {
  listAllProcess().then((res: any) => { processOptions.value = res.data || [] })
  getList()
})
</script>

<style scoped>
.mb8 { margin-bottom: 8px; }
.columns-title {
  font-weight: 600;
  margin: 12px 0 8px;
  padding-left: 4px;
  border-left: 3px solid #409eff;
}
:deep(.el-form-item__label) { padding-right: 16px !important; }
</style>
