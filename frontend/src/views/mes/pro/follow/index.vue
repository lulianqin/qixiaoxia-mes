<template>
  <div class="app-container">
    <!-- 搜索区 -->
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="跟单编号" prop="followCode">
        <el-input v-model="queryParams.followCode" placeholder="请输入" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="工单号" prop="workorderCode">
        <el-input v-model="queryParams.workorderCode" placeholder="请输入" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="任务类型" prop="taskType">
        <el-select v-model="queryParams.taskType" placeholder="请选择" clearable style="width: 140px">
          <el-option v-for="d in mes_pro_follow_task_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="请选择" clearable style="width: 120px">
          <el-option v-for="d in mes_pro_follow_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="负责人" prop="assigneeName">
        <el-input v-model="queryParams.assigneeName" placeholder="请输入" clearable style="width: 140px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="创建时间">
        <el-date-picker v-model="dateRange" value-format="YYYY-MM-DD" type="daterange"
          range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mes:pro:follow:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Download" @click="handleExport" v-hasPermi="['mes:pro:follow:export']">导出</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="list">
      <el-table-column label="跟单编号" align="center" prop="followCode" width="170" :show-overflow-tooltip="true" />
      <el-table-column label="工单号" align="center" prop="workorderCode" width="150" :show-overflow-tooltip="true" />
      <el-table-column label="工单名称" align="left" prop="workorderName" min-width="180" :show-overflow-tooltip="true" />
      <el-table-column label="工序" align="center" prop="processName" width="100" :show-overflow-tooltip="true" />
      <el-table-column label="任务类型" align="center" prop="taskType" width="120" :show-overflow-tooltip="true">
        <template #default="s"><dict-tag :options="mes_pro_follow_task_type" :value="s.row.taskType" /></template>
      </el-table-column>
      <el-table-column label="任务标题" align="left" prop="title" min-width="200" :show-overflow-tooltip="true" />
      <el-table-column label="负责人" align="center" prop="assigneeName" width="90" :show-overflow-tooltip="true" />
      <el-table-column label="截止时间" align="center" prop="dueTime" width="160" :show-overflow-tooltip="true">
        <template #default="s">{{ s.row.dueTime ? parseTime(s.row.dueTime, '{y}-{m}-{d} {h}:{i}') : '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="status" width="90">
        <template #default="s"><dict-tag :options="mes_pro_follow_status" :value="s.row.status" /></template>
      </el-table-column>
      <el-table-column label="按时" align="center" prop="onTimeFlag" width="70">
        <template #default="s">
          <el-tag v-if="s.row.onTimeFlag === 'Y'" type="success" size="small">按时</el-tag>
          <el-tag v-else-if="s.row.onTimeFlag === 'N'" type="danger" size="small">超时</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="完成时间" align="center" prop="doneTime" width="160" :show-overflow-tooltip="true">
        <template #default="s">{{ s.row.doneTime ? parseTime(s.row.doneTime, '{y}-{m}-{d} {h}:{i}') : '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="220" fixed="right" class-name="follow-op">
        <template #default="s">
          <el-button v-if="canStart(s.row)" link type="primary" size="small" @click="handleStart(s.row)">开始</el-button>
          <el-button v-if="canSkip(s.row)" link type="success" size="small" @click="handleExecute(s.row)">执行</el-button>
          <el-button v-if="canSkip(s.row)" link type="warning" size="small" @click="handleSkip(s.row)">跳过</el-button>
          <el-button link type="danger" size="small" @click="handleDelete(s.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <!-- 新增 -->
    <el-dialog v-model="open" title="新增跟单任务" width="640px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="任务类型" prop="taskType">
              <el-select v-model="form.taskType" placeholder="请选择" style="width: 100%">
                <el-option v-for="d in mes_pro_follow_task_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="工单号">
              <div style="display: flex; gap: 8px; width: 100%">
                <el-input v-model="form.workorderCode" placeholder="输入工单号查询工序任务" clearable />
                <el-button @click="loadTasks">查询工序</el-button>
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="工序任务">
              <el-select v-model="form.taskId" placeholder="选择关联工序任务（可不选）" clearable style="width: 100%">
                <el-option v-for="t in taskOptions" :key="t.taskId" :label="`${t.taskCode} · ${t.processName || ''}`" :value="t.taskId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="任务标题">
              <el-input v-model="form.title" placeholder="留空时按「工序 + 任务类型」自动生成" maxlength="255" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人" prop="assigneeUserId">
              <el-select v-model="form.assigneeUserId" filterable remote :remote-method="searchUsers" :loading="userLoading"
                placeholder="输入姓名搜索" style="width: 100%" @change="onUserChange">
                <el-option v-for="u in userOptions" :key="u.userId" :label="u.nickName || u.userName" :value="u.userId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="截止时间">
              <el-date-picker v-model="form.dueTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="默认 1 小时后" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="执行要求">
              <el-input v-model="form.requirement" type="textarea" :rows="2" maxlength="500" placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="open = false">取 消</el-button>
      </template>
    </el-dialog>

    <!-- 执行跟单任务（提交跟进记录并完成任务） -->
    <FollowExecuteDialog ref="executeRef" @success="getList" />
  </div>
</template>

<script setup lang="ts" name="ProFollow">
import { ref, reactive, getCurrentInstance } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { listFollow, addFollow, delFollow, startFollow, skipFollow } from '@/api/mes/pro/follow'
import { listTask } from '@/api/mes/pro/task'
import { listUser } from '@/api/system/user'
import FollowExecuteDialog from './components/FollowExecuteDialog.vue'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const { mes_pro_follow_task_type, mes_pro_follow_status } = proxy.useDict('mes_pro_follow_task_type', 'mes_pro_follow_status')

const loading = ref(true)
const showSearch = ref(true)
const list = ref<any[]>([])
const total = ref(0)
const dateRange = ref<string[]>([])
const open = ref(false)
const formRef = ref()
const taskOptions = ref<any[]>([])
const userOptions = ref<any[]>([])
const userLoading = ref(false)

const queryParams = reactive({
  pageNum: 1, pageSize: 10,
  followCode: undefined, workorderCode: undefined, taskType: undefined, status: undefined, assigneeName: undefined,
  params: route.query.statusGroup ? { statusGroup: route.query.statusGroup } : undefined
} as any)
const form = ref<any>({})

const rules = {
  taskType: [{ required: true, message: '请选择任务类型', trigger: 'change' }],
  assigneeUserId: [{ required: true, message: '请选择负责人', trigger: 'change' }]
}

function getList() {
  loading.value = true
  listFollow(proxy.addDateRange(queryParams, dateRange.value)).then((r: any) => {
    list.value = r.rows || []
    total.value = r.total || 0
  }).finally(() => { loading.value = false })
}

function handleQuery() { queryParams.pageNum = 1; getList() }

function resetQuery() {
  dateRange.value = []
  proxy.resetForm('queryRef')
  handleQuery()
}

function handleAdd() {
  taskOptions.value = []
  userOptions.value = []
  form.value = {}
  open.value = true
  searchUsers('')
}

async function loadTasks() {
  if (!form.value.workorderCode) { proxy.$modal.msgWarning('请先输入工单号'); return }
  const res: any = await listTask({ workorderCode: form.value.workorderCode, pageNum: 1, pageSize: 50 })
  taskOptions.value = res.rows || []
  if (!taskOptions.value.length) proxy.$modal.msgWarning('该工单下未查询到工序任务')
}

function searchUsers(keyword: string) {
  userLoading.value = true
  listUser({ pageNum: 1, pageSize: 50, userName: keyword || undefined }).then((r: any) => {
    userOptions.value = r.rows || []
  }).finally(() => { userLoading.value = false })
}

function onUserChange(userId: number) {
  const user = userOptions.value.find((u: any) => u.userId === userId)
  form.value.assigneeName = user ? (user.nickName || user.userName) : undefined
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    addFollow(form.value).then(() => {
      proxy.$modal.msgSuccess('新增成功')
      open.value = false
      getList()
    })
  })
}

function canStart(row: any) {
  return row.status === 'PENDING' || row.status === 'OVERDUE'
}
function canSkip(row: any) {
  return !['DONE', 'SKIPPED', 'CANCELED'].includes(row.status)
}

function handleStart(row: any) {
  startFollow(row.followId).then(() => { proxy.$modal.msgSuccess('已开始'); getList() })
}

const executeRef = ref()
function handleExecute(row: any) {
  executeRef.value?.open(row)
}

function handleSkip(row: any) {
  ElMessageBox.prompt('请输入跳过原因', '跳过跟单任务', { inputPlaceholder: '选填' }).then(({ value }: any) => {
    skipFollow(row.followId, value).then(() => { proxy.$modal.msgSuccess('已跳过'); getList() })
  }).catch(() => {})
}

function handleDelete(row: any) {
  proxy.$modal.confirm(`确认删除跟单任务「${row.followCode}」？`).then(() => delFollow(row.followId)).then(() => {
    proxy.$modal.msgSuccess('删除成功'); getList()
  }).catch(() => {})
}

function handleExport() {
  proxy.download('/mes/pro/follow/export', { ...proxy.addDateRange(queryParams, dateRange.value) }, `pro_follow_${Date.now()}.xlsx`)
}

getList()
</script>

<style scoped lang="scss">
.app-container { padding: 16px; }
.mb8 { margin-bottom: 8px; }
:deep(.follow-op .el-button) {
  padding: 0 3px !important;
  margin-left: 0 !important;
  margin-right: 4px !important;
  height: 24px;
}
</style>
