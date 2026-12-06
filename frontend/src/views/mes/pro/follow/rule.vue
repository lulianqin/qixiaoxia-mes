<template>
  <div class="app-container">
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="规则编码" prop="ruleCode">
        <el-input v-model="queryParams.ruleCode" placeholder="请输入" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="规则名称" prop="ruleName">
        <el-input v-model="queryParams.ruleName" placeholder="请输入" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="任务类型" prop="taskType">
        <el-select v-model="queryParams.taskType" placeholder="请选择" clearable style="width: 150px">
          <el-option v-for="d in mes_pro_follow_task_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="启用" prop="enableFlag">
        <el-select v-model="queryParams.enableFlag" placeholder="请选择" clearable style="width: 120px">
          <el-option label="启用" value="1" /><el-option label="停用" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mes:pro:follow:rule:add']">新增</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="list">
      <el-table-column label="规则编码" prop="ruleCode" width="150" :show-overflow-tooltip="true" />
      <el-table-column label="规则名称" prop="ruleName" min-width="150" :show-overflow-tooltip="true" />
      <el-table-column label="范围" align="center" width="90">
        <template #default="s">{{ s.row.scopeType === 'PROCESS' ? '指定工序' : '全局' }}</template>
      </el-table-column>
      <el-table-column label="工序" prop="processName" width="100" :show-overflow-tooltip="true">
        <template #default="s">{{ s.row.processName || '-' }}</template>
      </el-table-column>
      <el-table-column label="任务类型" align="center" width="120">
        <template #default="s"><dict-tag :options="mes_pro_follow_task_type" :value="s.row.taskType" /></template>
      </el-table-column>
      <el-table-column label="触发方式" align="center" width="100">
        <template #default="s">{{ triggerLabel(s.row.triggerType) }}</template>
      </el-table-column>
      <el-table-column label="巡检间隔" align="center" width="100">
        <template #default="s">{{ s.row.intervalMinutes ? s.row.intervalMinutes + ' 分钟' : '-' }}</template>
      </el-table-column>
      <el-table-column label="时限" align="center" width="90">
        <template #default="s">{{ s.row.dueMinutes ? s.row.dueMinutes + ' 分钟' : '-' }}</template>
      </el-table-column>
      <el-table-column label="必填照片" align="center" width="90">
        <template #default="s">{{ s.row.needPhoto === 'Y' ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="必填数量" align="center" width="90">
        <template #default="s">{{ s.row.needQty === 'Y' ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="执行人" align="center" width="110">
        <template #default="s">{{ assigneeLabel(s.row.assigneeType) }}</template>
      </el-table-column>
      <el-table-column label="启用" align="center" width="80">
        <template #default="s">
          <el-tag :type="s.row.enableFlag === '1' ? 'success' : 'info'" size="small">{{ s.row.enableFlag === '1' ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="150" fixed="right">
        <template #default="s">
          <el-button link type="primary" size="small" @click="handleUpdate(s.row)" v-hasPermi="['mes:pro:follow:rule:edit']">修改</el-button>
          <el-button link type="danger" size="small" @click="handleDelete(s.row)" v-hasPermi="['mes:pro:follow:rule:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <el-dialog v-model="open" :title="form.ruleId ? '修改跟单规则' : '新增跟单规则'" width="680px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="规则编码" prop="ruleCode">
              <el-input v-model="form.ruleCode" placeholder="如 FL_PATROL_2H" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规则名称" prop="ruleName">
              <el-input v-model="form.ruleName" placeholder="如 周期巡检(每2小时)" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务类型" prop="taskType">
              <el-select v-model="form.taskType" style="width: 100%">
                <el-option v-for="d in mes_pro_follow_task_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="触发方式" prop="triggerType">
              <el-select v-model="form.triggerType" style="width: 100%">
                <el-option label="开工触发" value="ON_START" />
                <el-option label="周期触发" value="INTERVAL" />
                <el-option label="事件触发" value="ON_EVENT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="适用范围">
              <el-radio-group v-model="form.scopeType" @change="onScopeChange">
                <el-radio value="GLOBAL">全局</el-radio>
                <el-radio value="PROCESS">指定工序</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工序" v-if="form.scopeType === 'PROCESS'">
              <el-select v-model="form.processId" filterable clearable style="width: 100%" @change="onProcessChange">
                <el-option v-for="p in processOptions" :key="p.processId" :label="`${p.processCode} ${p.processName}`" :value="p.processId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="巡检间隔(分钟)" v-if="form.triggerType === 'INTERVAL'">
              <el-input-number v-model="form.intervalMinutes" :min="1" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务时限(分钟)">
              <el-input-number v-model="form.dueMinutes" :min="1" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="必填照片">
              <el-radio-group v-model="form.needPhoto"><el-radio value="Y">是</el-radio><el-radio value="N">否</el-radio></el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="必填进度数量">
              <el-radio-group v-model="form.needQty"><el-radio value="Y">是</el-radio><el-radio value="N">否</el-radio></el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行人">
              <el-select v-model="form.assigneeType" style="width: 100%">
                <el-option label="工序负责人" value="PROCESS_OWNER" />
                <el-option label="工单负责人" value="WORKORDER_OWNER" />
                <el-option label="创建人" value="CREATOR" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用">
              <el-radio-group v-model="form.enableFlag"><el-radio value="1">启用</el-radio><el-radio value="0">停用</el-radio></el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="open = false">取 消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts" name="ProFollowRule">
import { ref, reactive, getCurrentInstance } from 'vue'
import { listFollowRule, addFollowRule, updateFollowRule, delFollowRule } from '@/api/mes/pro/follow'
import { listAllProcess } from '@/api/mes/pro/process'

const { proxy } = getCurrentInstance() as any
const { mes_pro_follow_task_type } = proxy.useDict('mes_pro_follow_task_type')

const loading = ref(true)
const showSearch = ref(true)
const list = ref<any[]>([])
const total = ref(0)
const open = ref(false)
const formRef = ref()
const processOptions = ref<any[]>([])
const queryParams = reactive({ pageNum: 1, pageSize: 10, ruleCode: undefined, ruleName: undefined, taskType: undefined, enableFlag: undefined } as any)
const form = ref<any>({})

const rules = {
  ruleCode: [{ required: true, message: '请填写规则编码', trigger: 'blur' }],
  ruleName: [{ required: true, message: '请填写规则名称', trigger: 'blur' }],
  taskType: [{ required: true, message: '请选择任务类型', trigger: 'change' }],
  triggerType: [{ required: true, message: '请选择触发方式', trigger: 'change' }]
}

function triggerLabel(t: string) {
  return { ON_START: '开工触发', INTERVAL: '周期触发', ON_EVENT: '事件触发' }[t] || t || '-'
}
function assigneeLabel(t: string) {
  return { PROCESS_OWNER: '工序负责人', WORKORDER_OWNER: '工单负责人', CREATOR: '创建人' }[t] || t || '-'
}

function getList() {
  loading.value = true
  listFollowRule(queryParams).then((r: any) => {
    list.value = r.rows || []
    total.value = r.total || 0
  }).finally(() => { loading.value = false })
}
function handleQuery() { queryParams.pageNum = 1; getList() }
function resetQuery() { proxy.resetForm('queryRef'); handleQuery() }

function loadProcesses() {
  listAllProcess().then((r: any) => { processOptions.value = r.data || [] })
}

function handleAdd() {
  form.value = {
    scopeType: 'GLOBAL', taskType: 'PATROL', triggerType: 'INTERVAL',
    intervalMinutes: 120, dueMinutes: 60, needPhoto: 'Y', needQty: 'Y',
    assigneeType: 'PROCESS_OWNER', enableFlag: '1'
  }
  open.value = true
  loadProcesses()
}

function handleUpdate(row: any) {
  form.value = { ...row }
  open.value = true
  loadProcesses()
}

function onScopeChange() {
  if (form.value.scopeType !== 'PROCESS') {
    form.value.processId = null
    form.value.processCode = null
    form.value.processName = null
  }
}
function onProcessChange(processId: number) {
  const p = processOptions.value.find((i: any) => i.processId === processId)
  form.value.processCode = p?.processCode
  form.value.processName = p?.processName
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    const fn = form.value.ruleId ? updateFollowRule : addFollowRule
    fn(form.value).then(() => {
      proxy.$modal.msgSuccess('保存成功')
      open.value = false
      getList()
    })
  })
}

function handleDelete(row: any) {
  proxy.$modal.confirm(`确认删除规则「${row.ruleName}」？`).then(() => delFollowRule(row.ruleId)).then(() => {
    proxy.$modal.msgSuccess('删除成功'); getList()
  }).catch(() => {})
}

getList()
</script>

<style scoped lang="scss">
.app-container { padding: 16px; }
.mb8 { margin-bottom: 8px; }
:deep(.el-form-item__label) { padding-right: 16px !important; }
</style>
