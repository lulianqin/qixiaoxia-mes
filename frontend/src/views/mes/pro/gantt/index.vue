<template>
  <div class="gantt-page">
    <!-- 搜索栏 -->
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item v-if="viewMode==='workorder'" label="生产工单" prop="workorderId">
        <el-select v-model="queryParams.workorderId" placeholder="输入编号/名称搜索" clearable
          filterable remote :remote-method="searchWorkorders" :loading="woLoading"
          @update:model-value="onWorkorderChange" style="width:340px">
          <el-option v-for="wo in workorderList" :key="wo.workorderId"
            :label="wo.workorderCode + ' — ' + wo.productName"
            :value="wo.workorderId" />
        </el-select>
      </el-form-item>
      <el-form-item label="视角">
        <el-radio-group v-model="viewMode" @change="onViewChange" size="small">
          <el-radio-button value="workorder">工单</el-radio-button>
          <el-radio-button value="machine">机台</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="loadGanttData" :icon="Search">查询</el-button>
        <el-button v-if="viewMode==='workorder'" @click="resetQuery" :icon="Refresh">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 操作栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain @click="loadGanttData" :icon="Refresh" :loading="loading">刷新</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-if="autoScheduleEnabled" type="success" plain @click="autoSchedule" :loading="scheduling" v-hasPermi="['mes:pro:gantt:schedule']">
          自动排产
        </el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAddTask" v-hasPermi="['mes:pro:gantt:edit']" :disabled="!queryParams.workorderId">
          新增任务
        </el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" @click="handleDeleteTask" v-hasPermi="['mes:pro:gantt:edit']" :disabled="!selectedTask.id">
          删除任务
        </el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="loadGanttData" />
    </el-row>

    <div class="gantt-layout">
      <WorkOrderQueue v-if="viewMode==='workorder'" ref="queueRef" :auto-enabled="autoScheduleEnabled" @select="onQueueSelect" @scheduled="loadGanttData" />
      <div class="gantt-main">
        <GanttChart ref="ganttRef" :tasks="ganttTasks" :lanes="viewMode==='machine' ? laneRows : null"
          :loading="loading" @select="onTaskSelect" @bar-move="onBarMove" />
      </div>
    </div>

    <UtilizationBar v-if="viewMode==='workorder'" :tasks="ganttTasks" />

    <!-- 排产快照面板暂时下线（半成品：预览未接通/列表未按工单过滤/数据可能截断），恢复时取消本注释即可
    <SnapShotPanel ref="snapRef" :workorder-id="queryParams.workorderId" :tasks="ganttTasks" @refresh="loadGanttData" />
    -->

    <!-- 任务详情/编辑弹窗 -->
    <el-dialog :title="taskDialogTitle" v-model="detailOpen" width="500px" append-to-body @close="onDialogClose">
      <el-form ref="taskFormRef" :model="taskForm" :rules="taskRules" label-width="110px" :disabled="taskDialogMode==='view'">
        <el-form-item label="工序" prop="processId">
          <el-select v-model="taskForm.processId" style="width:100%" filterable
            :disabled="taskDialogMode==='view' || !!taskForm.taskId"
            placeholder="请选择工序"
            @change="onProcessChange">
            <el-option v-for="p in processOptions" :key="p.processId"
              :label="p.processName" :value="p.processId" />
          </el-select>
        </el-form-item>
        <el-form-item label="执行方式" prop="executeMode">
          <el-radio-group v-model="taskForm.executeMode" size="small" :disabled="taskDialogMode==='view'"
            @change="onExecuteModeChange">
            <el-radio value="INHOUSE">厂内</el-radio>
            <el-radio value="OUTSOURCE">外协</el-radio>
            <el-radio value="NO_WS">免机台</el-radio>
          </el-radio-group>
          <div class="form-tip">工艺路线工序的外发/免机台设置只是默认值，每个任务可单独调整</div>
        </el-form-item>
        <el-form-item :label="resourceLabel" :prop="resourceProp">
          <!-- 外协任务：不选机台，选择外协供应商（路线供应商为默认，任务级可更换） -->
          <template v-if="isOutsourceTask">
            <el-select v-model="taskForm.vendorId" style="width:100%" filterable clearable
              :loading="vendorLoading" @focus="loadVendorOptions"
              :disabled="taskDialogMode==='view'"
              placeholder="请选择外协供应商">
              <el-option v-for="v in vendorOptions" :key="v.vendorId"
                :label="v.vendorName + ' (' + v.vendorCode + ')'" :value="v.vendorId" />
            </el-select>
            <div class="form-tip">外协任务由供应商加工，无需指派厂内机台；默认带出工艺路线配置的供应商，可按任务更换</div>
          </template>
          <template v-else-if="isNoWorkstationTask">
            <el-input model-value="免机台（不占厂内机台，也不属于外协）" readonly />
            <div class="form-tip">适用于产品入库/销售出库/内部备料等非机台工序；开工不校验机台，负责人仍必填</div>
          </template>
          <template v-else>
            <el-select v-model="taskForm.workstationId" style="width:100%" filterable
              :disabled="taskDialogMode==='view'"
              placeholder="请选择机台（必选）"
              @focus="onWorkstationFocus" @change="onWorkstationChange">
              <el-option v-for="ws in filteredWorkstationList" :key="ws.workstationId"
                :label="ws.workstationName + (ws.idle === false ? '（占用）' : (ws.idle === true ? '（空闲）' : ''))"
                :value="ws.workstationId" />
            </el-select>
          </template>
        </el-form-item>
        <el-form-item label="报工人（派工）">
          <el-select v-model="taskForm.workerId" style="width:100%" filterable remote clearable
            :remote-method="searchWorkers" :loading="workerLoading"
            placeholder="不派则报工时默认当前登录人"
            :disabled="taskDialogMode==='view'">
            <el-option v-for="u in workerOptions" :key="u.userId"
              :label="`${u.nickName}（${u.userName}）`" :value="u.userId" />
          </el-select>
          <div class="form-tip">选机台后按「用户工作站」绑定自动推荐，可改派；不派则报工人取实际登录人</div>
        </el-form-item>
        <el-form-item label="负责人">
          <el-select v-model="taskForm.leaderId" style="width:100%" filterable remote clearable
            :remote-method="searchLeaders" :loading="leaderLoading"
            placeholder="下发必填：质检拦截等待办的处理责任人"
            :disabled="taskDialogMode==='view'">
            <el-option v-for="u in leaderOptions" :key="u.userId"
              :label="`${u.nickName}（${u.userName}）`" :value="u.userId" />
          </el-select>
          <div class="form-tip" :class="{ 'tip-warn': !taskForm.leaderId && !isOutsourceTask }">
            <template v-if="isOutsourceTask">外协任务不要求内部负责人；质检拦截等待办按实际报工人/判定人兜底</template>
            <template v-else>{{ taskForm.leaderId ? '已指定，任务可下发' : '未指定：任务可保存，但下发时会被拦截' }}</template>
          </div>
        </el-form-item>
        <el-form-item label="排产数量">
          <el-input-number v-model="taskForm.quantity" :min="1" style="width:100%" :disabled="taskDialogMode==='view'" />
        </el-form-item>
        <el-form-item label="开始时间">
          <el-date-picker v-model="taskForm.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" :disabled="taskDialogMode==='view'" />
        </el-form-item>
        <el-form-item label="结束时间">
          <el-date-picker v-model="taskForm.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" :disabled="taskDialogMode==='view'" />
        </el-form-item>
        <el-form-item label="计划时长(分钟)">
          <el-input-number v-model="taskForm.duration" :min="1" style="width:100%" :disabled="taskDialogMode==='view'" />
        </el-form-item>
        <el-form-item label="调机时长(分钟)">
          <el-input-number v-model="taskForm.setupDuration" :min="0" style="width:100%" :disabled="taskDialogMode==='view'" />
        </el-form-item>
        <el-form-item label="状态">
          <dict-tag v-if="mes_pro_task_status" :options="mes_pro_task_status" :value="selectedTask.status" />
          <span v-else>{{ selectedTask.status }}</span>
        </el-form-item>
        <el-form-item label="已生产">{{ selectedTask.quantityProduced || 0 }}</el-form-item>
        <el-form-item label="颜色">
          <el-color-picker v-model="taskForm.colorCode" :disabled="taskDialogMode==='view'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button v-if="taskDialogMode==='view'" type="primary" @click="taskDialogMode='edit'" v-hasPermi="['mes:pro:gantt:edit']">编辑</el-button>
        <el-button v-if="taskDialogMode==='edit'" type="primary" @click="submitTaskEdit" :loading="taskSaving">保存</el-button>
        <el-button @click="detailOpen=false">{{ taskDialogMode==='view' ? '关闭' : '取消' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts" name="ProGantt">
import { ref, reactive, onMounted, computed, watch, nextTick, getCurrentInstance } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import request from '@/utils/request'
import { getWorkOrderGantt, getAvailableWorkstations, getWorkstationView } from '@/api/mes/pro/gantt'
import { listWorkorder, getWorkorderDetail } from '@/api/mes/pro/workorder'
import { listWorkstation } from '@/api/mes/md/workstation'
import { listAllVendor } from '@/api/mes/md/vendor'
import { addTask, updateTask, delTask } from '@/api/mes/pro/task'
import { listUserWorkstation } from '@/api/mes/pro/userworkstation'
import { listUserOptions } from '@/api/system/user'
import GanttChart from '@/components/GanttChart/index.vue'
// import SnapShotPanel from './SnapShotPanel.vue'  // 排产快照面板暂时下线，恢复时取消注释
import WorkOrderQueue from './WorkOrderQueue.vue'
import UtilizationBar from './UtilizationBar.vue'
import type { GanttTask, WorkstationLane } from '@/types/api/mes/pro/gantt'

const route = useRoute()
const { proxy } = getCurrentInstance() as any
// 任务状态走字典 mes_pro_task_status（取代硬编码 statusMap）
// useDict 返回 toRefs，必须解构为顶层 ref，模板才能自动解包成数组
const { mes_pro_task_status } = proxy.useDict('mes_pro_task_status')

const showSearch = ref(true)
const loading = ref(false)
const scheduling = ref(false)
// 自动排产总开关（sys_config: mes.pro.schedule.autoEnabled）；停用则隐藏自动排产入口，默认启用
const autoScheduleEnabled = ref(true)
const woLoading = ref(false)
const wsLoading = ref(false)
const ganttRef = ref()
const queueRef = ref()
const ganttTasks = ref<GanttTask[]>([])
const laneRows = ref<WorkstationLane[]>([])
const workorderList = ref<any[]>([])
const workstationList = ref<any[]>([])

const viewMode = ref<'workorder'|'machine'>('workorder')
const queryParams = reactive({
  workorderId: null as number | null,
  workstationId: null as number | null
})

// 任务详情弹窗
const detailOpen = ref(false)
const selectedTask = ref<any>({})

// 外协占位机台编码（与后端 ProConstants.WS_CODE_VENDOR 对齐）：id=0
const WS_CODE_VENDOR = 'VENDOR'
// 免机台占位编码（与后端 ProConstants.WS_CODE_NO_WORKSTATION 对齐）：id=0，与 VENDOR 严格区分
const WS_CODE_NO_WORKSTATION = 'NO_WS'
// 工艺路线工序只提供默认值；任务级执行方式以弹窗选择为准，落库仍用占位码/真实机台区分
const currentRouteProcess = computed(() =>
  routeProcesses.value.find((p: any) => p.processId === taskForm.processId))
const isOutsourceTask = computed(() =>
  taskForm.executeMode === 'OUTSOURCE' || taskForm.workstationCode === WS_CODE_VENDOR)
const isNoWorkstationTask = computed(() =>
  taskForm.executeMode === 'NO_WS' || taskForm.needWorkstation === '0'
    || taskForm.workstationCode === WS_CODE_NO_WORKSTATION)
const resourceLabel = computed(() =>
  isOutsourceTask.value ? '外协供应商' : (isNoWorkstationTask.value ? '执行资源' : '工作站'))
const resourceProp = computed(() =>
  isOutsourceTask.value ? 'vendorId' : (isNoWorkstationTask.value ? undefined : 'workstationId'))

// 外协供应商下拉（懒加载，仅取外协/整单外发类型，与工艺路线工序编辑口径一致）
const vendorOptions = ref<any[]>([])
const vendorLoading = ref(false)
async function loadVendorOptions() {
  if (vendorOptions.value.length) return
  vendorLoading.value = true
  try {
    const res: any = await listAllVendor()
    vendorOptions.value = (res.data || []).filter((v: any) => v.vendorType === 'OUTSOURCE' || v.vendorType === 'BOTH')
  } finally { vendorLoading.value = false }
}

// 任务状态改用 useDict('mes_pro_task_status') + dict-tag 渲染，不再硬编码 statusMap

// 任务编辑弹窗状态
const taskDialogMode = ref<'view'|'edit'>('view')
const taskSaving = ref(false)
const routeProcesses = ref<any[]>([])  // 当前工单的工艺路线工序列表
const taskForm = reactive({
  taskId: null as number | null,
  processId: null as number | null,
  processName: '',
  executeMode: 'INHOUSE' as 'INHOUSE'|'OUTSOURCE'|'NO_WS',
  needWorkstation: '1' as string,
  workstationId: null as number | null,
  workstationCode: '',
  workstationName: '',
  vendorId: null as number | null,
  quantity: 1,
  startTime: '' as string | null,
  endTime: '' as string | null,
  duration: 1,
  setupDuration: 0,
  colorCode: '#409eff',
  workerId: null as number | null,
  leaderId: null as number | null,
})
// 报工人/负责人下拉选项（remote 搜索；编辑回显时用行内快照直接构造，不发请求）
const workerOptions = ref<any[]>([])
const leaderOptions = ref<any[]>([])
const workerLoading = ref(false)
const leaderLoading = ref(false)
let workerTimer: any = null
let leaderTimer: any = null
function searchWorkers(kw: string) {
  clearTimeout(workerTimer)
  workerTimer = setTimeout(() => doSearchUsers(kw, workerOptions, workerLoading), 300)
}
function searchLeaders(kw: string) {
  clearTimeout(leaderTimer)
  leaderTimer = setTimeout(() => doSearchUsers(kw, leaderOptions, leaderLoading), 300)
}
async function doSearchUsers(kw: string, opts: typeof workerOptions, loading: typeof workerLoading) {
  loading.value = true
  try {
    // 系统用户列表仅支持账号/手机号模糊（不支持姓名），两路并发查询后按 userId 去重合并
    const [byName, byPhone] = await Promise.all([
      listUserOptions({ userName: kw || undefined, status: '0', pageNum: 1, pageSize: 20 } as any),
      listUserOptions({ phonenumber: kw || undefined, status: '0', pageNum: 1, pageSize: 20 } as any)
    ])
    const rows: any[] = [...((byName as any)?.rows || []), ...((byPhone as any)?.rows || [])]
    const dedup = rows.filter((r, i) => rows.findIndex(x => x.userId === r.userId) === i)
    // 保留已选中但不在搜索结果里的回显项
    const keep = opts.value.filter((o: any) => !dedup.some((r: any) => r.userId === o.userId) && o.__echo)
    opts.value = [...keep, ...dedup.map((r: any) => ({ ...r, __echo: false }))]
  } finally { loading.value = false }
}
/** 用任务行内的人员快照构造回显 option（快照存在时无需请求用户接口） */
function echoUserOption(row: any, idKey: string, nameKey: string, nickKey: string) {
  const id = row?.[idKey]
  if (!id) return null
  return { userId: id, userName: row?.[nameKey] || '', nickName: row?.[nickKey] || '', __echo: true }
}
// 排产弹窗表单 ref + 校验规则：厂内必选机台，外协必选供应商（工艺路线仅提供默认值）
const taskFormRef = ref()
type RuleCallback = (error?: Error) => void
const taskRules = {
  processId: [{ required: true, message: '请选择工序', trigger: 'change' }],
  workstationId: [{
    validator: (_rule: unknown, value: unknown, callback: RuleCallback) => {
      if (!isOutsourceTask.value && !isNoWorkstationTask.value && !value) callback(new Error('请选择机台'))
      else callback()
    },
    trigger: 'change'
  }],
  vendorId: [{
    validator: (_rule: unknown, value: unknown, callback: RuleCallback) => {
      if (isOutsourceTask.value && !value) callback(new Error('请选择外协供应商'))
      else callback()
    },
    trigger: 'change'
  }]
}
const taskDialogTitle = computed(() => {
  const prefix = taskDialogMode.value === 'view' ? '任务详情 — ' : '编辑任务 — '
  return prefix + (selectedTask.value.processName || selectedTask.value.text || '')
})

// 工序选项：优先从 routeProcesses 获取，否则从当前甘特图任务中提取
const processOptions = computed(() => {
  if (routeProcesses.value.length > 0) {
    return routeProcesses.value.map((p: any) => ({
      processId: p.processId, processName: p.processName || p.processCode, processCode: p.processCode,
      processType: p.processType
    }))
  }
  // 从已加载的甘特图任务中提取去重工序
  const seen = new Set<number>()
  const list: any[] = []
  for (const p of ganttTasks.value) {
    for (const c of (p.children || [])) {
      const pid = (c as any).processId
      if (pid && !seen.has(pid)) {
        seen.add(pid)
        list.push({ processId: pid, processName: c.processName || `工序#${pid}` })
      }
    }
  }
  // 机台视角兜底：当前编辑任务的工序不在列表中时补进来（否则工序下拉显示空白）
  const st = selectedTask.value as any
  if (st?.processId && !list.some((o: any) => o.processId === st.processId)) {
    list.push({ processId: st.processId, processName: st.processName || `工序#${st.processId}`, processCode: st.processCode })
  }
  return list
})

// 按工序过滤的工作站列表：优先用后端 availableWorkstations（含 idle 标记），无则回退全量（避免用户选不到）
const availableWorkstations = ref<any[]>([])
// 当前选中工序的 processType（传后端做类型兜底匹配）
const currentProcessType = computed(() => {
  const p = processOptions.value.find((o: any) => o.processId === taskForm.processId)
  return p?.processType as string | undefined
})
const filteredWorkstationList = computed(() =>
  availableWorkstations.value.length ? availableWorkstations.value : workstationList.value
)

// 加载某工序的可用工作站：按工序类型过滤 + 给定时段空闲标记（300ms 防抖，避免时间联动频繁请求）
let awsTimer: any = null
function loadAvailableWorkstations() {
  if (!taskForm.processId) { availableWorkstations.value = []; return }
  clearTimeout(awsTimer)
  awsTimer = setTimeout(async () => {
    try {
      const res: any = await getAvailableWorkstations({
        processId: taskForm.processId!,
        processType: currentProcessType.value != null ? String(currentProcessType.value) : undefined,
        startTime: taskForm.startTime || undefined,
        endTime: taskForm.endTime || undefined,
        excludeTaskId: taskForm.taskId || undefined
      })
      availableWorkstations.value = res?.data || []
    } catch { /* 静默，保留旧列表 */ }
  }, 300)
}

// 应用执行方式：外协打 VENDOR 占位并选供应商；免机台打 NO_WS 占位；厂内清空供应商并加载可用机台
function applyExecuteMode(mode: 'INHOUSE'|'OUTSOURCE'|'NO_WS', defaultVendorId?: number | null) {
  taskForm.executeMode = mode
  taskForm.needWorkstation = mode === 'NO_WS' ? '0' : '1'
  taskForm.workstationId = null
  taskForm.workstationCode = ''
  taskForm.workstationName = ''
  taskForm.vendorId = null
  if (mode === 'OUTSOURCE') {
    taskForm.workstationId = 0
    taskForm.workstationCode = WS_CODE_VENDOR
    taskForm.workstationName = '外协'
    if (defaultVendorId) taskForm.vendorId = defaultVendorId
    loadVendorOptions()
  } else if (mode === 'NO_WS') {
    taskForm.workstationId = 0
    taskForm.workstationCode = WS_CODE_NO_WORKSTATION
    taskForm.workstationName = '免机台'
  } else {
    loadAvailableWorkstations()
  }
}

// 任务级切换厂内/外协/免机台：保留已选供应商，否则取工艺路线默认值
function onExecuteModeChange(mode: 'INHOUSE'|'OUTSOURCE'|'NO_WS') {
  applyExecuteMode(mode, taskForm.vendorId || currentRouteProcess.value?.vendorId || null)
}

// 工序变更时更新 taskForm；路线外发只作为默认执行方式，之后仍可手动切换
function onProcessChange(processId: number | null) {
  if (!processId) return
  const proc = processOptions.value.find((p: any) => p.processId === processId)
  if (proc) {
    taskForm.processId = proc.processId
    taskForm.processName = proc.processName || ''
  }
  const rp = routeProcesses.value.find((p: any) => p.processId === processId)
  const defaultMode = rp?.needWorkstation === '0' ? 'NO_WS' : (rp?.isOutsource === '1' ? 'OUTSOURCE' : 'INHOUSE')
  applyExecuteMode(defaultMode as 'INHOUSE'|'OUTSOURCE'|'NO_WS', rp?.vendorId)
}

// 对话框关闭时重置状态
function onDialogClose() {
  taskDialogMode.value = 'edit'
  resetTaskForm()
  availableWorkstations.value = []
}

function resetTaskForm() {
  taskForm.taskId = null
  taskForm.processId = null
  taskForm.processName = ''
  taskForm.executeMode = 'INHOUSE'
  taskForm.needWorkstation = '1'
  taskForm.workstationId = null
  taskForm.workstationCode = ''
  taskForm.workstationName = ''
  taskForm.vendorId = null
  taskForm.quantity = 1
  taskForm.startTime = null
  taskForm.endTime = null
  taskForm.duration = 1
  taskForm.setupDuration = 0
  taskForm.colorCode = '#409eff'
  taskForm.workerId = null
  taskForm.leaderId = null
  workerOptions.value = []
  leaderOptions.value = []
}

/** 将 ISO 格式时间转换为 yyyy-MM-dd HH:mm:ss（#6） */
function normalizeTime(isoStr: string | null | undefined): string | null {
  if (!isoStr) return null
  return isoStr.replace('T', ' ')
}

/** 将时间字符串解析为 Date（强制本地时间） */
function parseTimeStr(str: string | null): Date | null {
  if (!str) return null
  // 用正则提取各部分，避免 new Date('yyyy-MM-ddTHH:mm:ss') 的跨浏览器歧义
  const m = str.match(/^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})/)
  if (!m) return null
  return new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6])
}

/** 将 Date 格式化为 yyyy-MM-dd HH:mm:ss（本地时间） */
function formatLocalTime(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

// ── 时间联动：开始/结束 → 自动算时长，时长变更 → 自动算结束 ──
let _timeLock = false  // 防止循环触发

watch(() => taskForm.startTime, (val) => {
  if (_timeLock || !val || !taskForm.endTime) return
  const s = parseTimeStr(val), e = parseTimeStr(taskForm.endTime)
  if (s && e) {
    _timeLock = true
    taskForm.duration = Math.max(1, Math.round((e.getTime() - s.getTime()) / 60000))
    _timeLock = false
  }
})

watch(() => taskForm.endTime, (val) => {
  if (_timeLock || !val || !taskForm.startTime) return
  const s = parseTimeStr(taskForm.startTime), e = parseTimeStr(val)
  if (s && e) {
    _timeLock = true
    taskForm.duration = Math.max(1, Math.round((e.getTime() - s.getTime()) / 60000))
    _timeLock = false
  }
})

watch(() => taskForm.duration, (val) => {
  if (_timeLock || !val || !taskForm.startTime) return
  const s = parseTimeStr(taskForm.startTime)
  if (s) {
    _timeLock = true
    taskForm.endTime = formatLocalTime(new Date(s.getTime() + val * 60000))
    _timeLock = false
  }
})

// 时间变更后重新判定工作站空闲（仅弹窗打开时；防抖在 loadAvailableWorkstations 内）
watch([() => taskForm.startTime, () => taskForm.endTime], () => {
  if (detailOpen.value) loadAvailableWorkstations()
})

// 弹窗每次打开时清除上一次的校验红框
watch(detailOpen, (open) => {
  if (open) nextTick(() => taskFormRef.value?.clearValidate?.())
})

onMounted(async () => {
  // 预加载完整工作站列表，供编辑弹窗下拉选择 + 根据 id 显示名称（避免弹窗显示裸 id）
  loadWorkstations()
  // 读自动排产总开关：仅显式 "false" 停用（值在 response.msg）；接口失败/无此全局方法(测试环境)时默认启用
  if (proxy.getConfigKey) {
    proxy.getConfigKey('mes.pro.schedule.autoEnabled').then((res: any) => {
      autoScheduleEnabled.value = String(res?.msg ?? 'true').trim().toLowerCase() !== 'false'
    }).catch(() => {})
  }
  // 从URL query参数获取workorderId（来自工单列表的"排产"按钮跳转）
  const rawId = route.query.workorderId
  const woId = Array.isArray(rawId) ? rawId[0] : rawId  // #7 防数组NaN
  if (woId) {
    queryParams.workorderId = Number(woId)
    // 加载工单信息填充到搜索下拉框，同时缓存路线工序供新增任务使用
    try {
      const res: any = await getWorkorderDetail(Number(woId))
      const wo = res?.data?.workorder || res?.data
      if (wo) {
        workorderList.value = [{
          workorderId: wo.workorderId,
          workorderCode: wo.workorderCode,
          productName: wo.productName
        }]
      }
      // 缓存路线工序列表
      routeProcesses.value = res?.data?.routeProcesses || []
    } catch { /* ignore */ }
    loadGanttData()
  }
})

// remote搜索工单（300ms防抖，name LIKE + 排除取消/完成）
let woTimer: any = null
function searchWorkorders(kw: string) {
  if (!kw) { workorderList.value = []; return }
  clearTimeout(woTimer)
  woTimer = setTimeout(async () => {
    woLoading.value = true
    try {
      const res: any = await listWorkorder({ workorderCode: kw, pageSize: 20 })
      workorderList.value = res?.rows || []
    } finally { woLoading.value = false }
  }, 300)
}

// 无条件加载完整工作站列表（供编辑弹窗下拉选择 + 根据 id 匹配名称显示）
let wsLoadLock = false
async function loadWorkstations() {
  if (wsLoadLock) return
  wsLoadLock = true
  wsLoading.value = true
  try {
    const res: any = await listWorkstation({ pageSize: 999 } as any)
    workstationList.value = res?.rows || []
  } finally {
    wsLoading.value = false
    wsLoadLock = false
  }
}

// 加载工单工艺路线工序（新增任务下拉的数据源）。
// 队列选单/搜索选单/URL 跳转三个入口必须一致调用，否则下拉会退化成"仅已建任务的工序"，
// 未建任务的工序将永远无法选择
async function loadRouteProcesses(workorderId: number | null | undefined) {
  if (!workorderId) { routeProcesses.value = []; return }
  try {
    const res: any = await getWorkorderDetail(workorderId)
    routeProcesses.value = res?.data?.routeProcesses || []
  } catch { routeProcesses.value = [] }
}

function onQueueSelect(id: number) {
  queryParams.workorderId = id
  queryParams.workstationId = null
  queueRef.value?.setActive(id)
  loadRouteProcesses(id)
  loadGanttData()
}

function onWorkorderChange(val: number | null) {
  queryParams.workorderId = val
  queueRef.value?.setActive(val)
  loadRouteProcesses(val)
  loadGanttData()
}

// 视角切换：机台视角查全量机台泳道，工单视角查选中工单
function onViewChange() {
  loadGanttData()
}

async function loadGanttData() {
  loading.value = true
  try {
    // 机台泳道视图：全部启用机台分行 + 待指派/外协虚拟行
    if (viewMode.value === 'machine') {
      const res: any = await getWorkstationView()
      laneRows.value = res?.data?.rows || []
      ganttTasks.value = []
      // 等 props 更新后再定位，否则组件读到的还是上一次的工单/机台数据
      await nextTick()
      ganttRef.value?.fitToData({ keepMode: true, center: true })
      return
    }
    laneRows.value = []
    if (queryParams.workorderId) {
      const [ganttRes, matRes] = await Promise.all([
        getWorkOrderGantt(queryParams.workorderId),
        request({ url: `/mes/pro/workorder/checkMaterial/${queryParams.workorderId}`, method: 'get' }).catch(() => null)
      ])
      ganttTasks.value = ganttRes?.data?.tasks || []
      // 物料状态注入甘特图数据
      if (matRes?.data?.length) {
        const allOk = (matRes.data as any[]).every((m: any) => m.sufficient)
        const status = allOk ? 'ok' : 'shortage'
        const shortageNames = (matRes.data as any[]).filter((m: any) => !m.sufficient).map((m: any) => m.itemName).join('、')
        ganttTasks.value.forEach(p => p.materialStatus = { status, shortageNames })
      } else if (matRes?.data) {
        ganttTasks.value.forEach(p => p.materialStatus = { status: 'ok', shortageNames: '' })
      }
    } else {
      ganttTasks.value = []
    }
    // 自动把工序时间窗移到可视区中间：默认本周窗口会把排产任务甩到视口外
    await nextTick()
    ganttRef.value?.fitToData({ keepMode: true, center: true })
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  queryParams.workorderId = null
  queryParams.workstationId = null
  ganttTasks.value = []
  routeProcesses.value = []
  queueRef.value?.setActive(null)
}

async function onTaskSelect(task: GanttTask) {
  selectedTask.value = task
  taskDialogMode.value = 'edit'
  // 填充表单数据
  taskForm.taskId = Number(task.id) || null
  taskForm.processId = (task as any).processId || null         // #5 填充工序
  taskForm.processName = task.processName || (task as any).processName || ''
  // 执行方式取任务自身快照（NO_WS/VENDOR 占位），工艺路线只影响新建任务的默认值
  const noWs = (task as any).needWorkstation === '0' || (task as any).workstationCode === WS_CODE_NO_WORKSTATION
  taskForm.needWorkstation = noWs ? '0' : '1'
  taskForm.executeMode = noWs ? 'NO_WS'
    : ((task as any).isOutsource === '1' || (task as any).workstationCode === WS_CODE_VENDOR ? 'OUTSOURCE' : 'INHOUSE')
  taskForm.workstationId = (task as any).workstationId ?? null
  taskForm.workstationCode = (task as any).workstationCode || ''
  taskForm.workstationName = (task as any).workstationName || ''
  // 外协供应商回显：优先用甘特数据里的 vendorName；缺失时由供应商列表按 id 补名
  taskForm.vendorId = (task as any).vendorId ?? null
  if (isOutsourceTask.value) {
    loadVendorOptions().then(() => {
      if (taskForm.vendorId && !vendorOptions.value.some(v => v.vendorId === taskForm.vendorId)) {
        const vc = (task as any).vendorCode
        if (vc) vendorOptions.value.push({ vendorId: taskForm.vendorId, vendorCode: vc, vendorName: (task as any).vendorName || vc })
      }
    })
  }
  taskForm.quantity = task.quantity || 1
  taskForm.startTime = normalizeTime(task.start)               // #6 ISO→空格格式
  taskForm.endTime = normalizeTime(task.end)
  taskForm.duration = task.duration || 1
  taskForm.setupDuration = (task as any).setupDuration || 0
  taskForm.colorCode = task.colorCode || '#409eff'
  // 报工人/负责人回显：优先用甘特行内已有快照构造 option，不额外发请求
  taskForm.workerId = (task as any).workerId || null
  taskForm.leaderId = (task as any).leaderId || null
  const wo2 = echoUserOption(task as any, 'workerId', 'workerName', 'workerNick')
  workerOptions.value = wo2 ? [wo2] : []
  const lo = echoUserOption(task as any, 'leaderId', 'leaderName', 'leaderNick')
  leaderOptions.value = lo ? [lo] : []
  // 确保工作站列表已加载，使下拉能根据 id 显示名称（而非裸 id）
  const wid = (task as any).workstationId
  if (wid && !workstationList.value.some(w => w.workstationId === wid)) {
    await loadWorkstations()
  }
  detailOpen.value = true
  // 外协/免机台任务机台锁定，不需要加载厂内可用机台
  if (!isOutsourceTask.value && !isNoWorkstationTask.value) loadAvailableWorkstations()
}

// 工作站下拉框聚焦时加载列表
function onWorkstationFocus() {
  if (workstationList.value.length === 0) {
    loadWorkstations()
  }
}

// 换机台时按「用户工作站」绑定软推荐报工人：仅当未派人时预填，不覆盖人工选择
async function onWorkstationChange(wsId: number | null) {
  if (!wsId || taskForm.workerId) return
  try {
    const res: any = await listUserWorkstation({ workstationId: wsId, enableFlag: '1', pageNum: 1, pageSize: 10 })
    const bound: any[] = res?.rows || []
    if (!bound.length) return
    const u = bound[0]
    taskForm.workerId = u.userId
    if (!workerOptions.value.some(o => o.userId === u.userId)) {
      workerOptions.value = [{ userId: u.userId, userName: u.userName, nickName: u.nickName, __echo: true }]
    }
    ElMessage.info(`已按该机台绑定推荐报工人：${u.nickName || u.userName}，可改派`)
  } catch { /* 推荐失败静默：报工人本就可空，报工时登录人兜底 */ }
}

// 新增任务
async function handleAddTask() {
  const workorderId = queryParams.workorderId
  if (!workorderId) return
  // 兜底：路线工序尚未加载（如队列选单后立即点击、或上次加载失败）时先补拉，
  // 否则 processOptions 会从已建任务提取，导致未排产的工序选不到
  if (routeProcesses.value.length === 0) {
    await loadRouteProcesses(workorderId)
  }
  // 确保有工序可选
  if (processOptions.value.length === 0) {
    ElMessage.warning('请先加载工单的甘特图数据，确保工艺路线有工序')
    return
  }
  // 进入编辑模式：taskId=null 表示新增，工序选择器启用
  selectedTask.value = { processName: '新增任务', text: '新增任务', status: 'NORMAL' }
  taskDialogMode.value = 'edit'
  resetTaskForm()
  // 从甘特图 project 获取默认数量
  const project = ganttTasks.value[0]
  taskForm.quantity = (project as any).quantity || 1
  // 确保工作站下拉有选项可选
  if (workstationList.value.length === 0) {
    loadWorkstations()
  }
  detailOpen.value = true
}

// 删除选中任务
async function handleDeleteTask() {
  const taskId = selectedTask.value.id
  if (!taskId) return
  try {
    await ElMessageBox.confirm('确认删除该排产任务？', '提示', { type: 'warning' })
  } catch { return }
  try {
    await delTask(Number(taskId))
    ElMessage.success('删除成功')
    detailOpen.value = false
    selectedTask.value = {}
    loadGanttData()
  } catch { ElMessage.error('删除失败') }
}

// 提交任务编辑
async function submitTaskEdit() {
  // 表单校验：工序必选，厂内必选机台，外协必选供应商
  const valid = taskFormRef.value?.validate
    ? await taskFormRef.value.validate().catch(() => false)
    : true
  if (!valid) return
  // 兜底：表单规则未生效（如测试桩/程序化调用）时同样拦截缺机台/缺供应商的任务（免机台除外）
  if (!isOutsourceTask.value && !isNoWorkstationTask.value && !taskForm.workstationId) {
    ElMessage.warning('请选择机台')
    return
  }
  if (isOutsourceTask.value && !taskForm.vendorId) {
    ElMessage.warning('请选择外协供应商')
    return
  }
  taskSaving.value = true
  try {
    const ws = workstationList.value.find(w => w.workstationId === taskForm.workstationId)
    // 外协供应商快照（vendorId+code 后端落 qxx_pro_task，任务级可不同于路线默认供应商）
    const vendor = vendorOptions.value.find(v => v.vendorId === taskForm.vendorId)
    const payload: any = {
      workorderId: queryParams.workorderId || (selectedTask.value as any)?.workorderId,
      processId: taskForm.processId,
      processName: taskForm.processName,
      quantity: taskForm.quantity,
      startTime: taskForm.startTime,
      endTime: taskForm.endTime,
      duration: taskForm.duration,
      setupDuration: taskForm.setupDuration,
      colorCode: taskForm.colorCode,
      // 人员只提交 id，后端查 sys_user 回填账号/姓名快照；null 表示取消派人（后端清空快照）
      workerId: taskForm.workerId,
      leaderId: taskForm.leaderId,
      // 执行方式落任务快照：VENDOR=外协 / NO_WS=免机台 / 真实机台=厂内；后端以此判定，不再被路线覆盖
      needWorkstation: isNoWorkstationTask.value ? '0' : '1',
      workstationId: isOutsourceTask.value || isNoWorkstationTask.value ? 0 : taskForm.workstationId,
      workstationCode: isOutsourceTask.value ? WS_CODE_VENDOR
        : (isNoWorkstationTask.value ? WS_CODE_NO_WORKSTATION
          : (ws?.workstationCode || (filteredWorkstationList.value.find((x: any) => x.workstationId === taskForm.workstationId)?.workstationCode) || '')),
      workstationName: isOutsourceTask.value ? (taskForm.workstationName || vendor?.vendorName || '外协')
        : (isNoWorkstationTask.value ? '免机台'
          : (ws?.workstationName || (filteredWorkstationList.value.find((x: any) => x.workstationId === taskForm.workstationId)?.workstationName) || '')),
      // 外协供应商 id/code 落库；厂内任务置 null，避免历史脏值被当成外协
      vendorId: isOutsourceTask.value ? taskForm.vendorId : null,
      vendorCode: isOutsourceTask.value
        ? (vendor?.vendorCode || (selectedTask.value as any)?.vendorCode || currentRouteProcess.value?.vendorCode || null)
        : null
    }
    if (taskForm.taskId) {
      payload.taskId = taskForm.taskId
      await updateTask(payload)
    } else {
      await addTask(payload)
    }
    ElMessage.success(taskForm.taskId ? '修改成功' : '新增成功')
    detailOpen.value = false
    onDialogClose()
    selectedTask.value = {}
    loadGanttData()
  } catch { ElMessage.error('保存失败') }
  finally { taskSaving.value = false }
}

async function autoSchedule() {
  if (!queryParams.workorderId) return
  scheduling.value = true
  try {
    const res: any = await request({ url: '/mes/pro/gantt/schedule/' + queryParams.workorderId, method: 'post', timeout: 60000 })
    // 同工单已有排产在执行：不是失败，任务由并发请求创建，刷新即可看到
    if (res?.data?.alreadyRunning) {
      ElMessage.warning('该工单正在排产中，请稍后刷新查看结果')
      loadGanttData()
      return
    }
    const rawPending: string[] = res?.data?.pendingProcesses || []
    const pending: string[] = [...new Set(rawPending)]
    if (pending.length) {
      ElMessage.warning('排产完成，但以下工序未配置默认机台、已置「待指派机台」，请到【机台】视图点开红色行指派机台后再下发：' + pending.join('、'))
    } else {
      ElMessage.success('排产计算完成，全部工序已落到具体机台')
    }
    loadGanttData()
  } catch (e: any) {
    // 前端超时不等于后端失败：排产事务可能已提交；刷新确认任务是否已生成
    if ((e?.message || '').includes('timeout')) {
      ElMessage.warning('排产请求超时，任务可能已生成，正在刷新…')
      loadGanttData()
    } else {
      ElMessage.error('排产失败')
    }
  } finally { scheduling.value = false }
}

async function onBarMove(task: GanttTask, newStart: string, newEnd: string) {
  try {
    const res: any = await request({
      url: `/mes/pro/gantt/task/${task.id}/move`,
      method: 'put',
      params: { newStart, newEnd }
    })
    // move API 直接返回最新甘特图数据（含级联结果）
    if (res?.data?.tasks) {
      ganttTasks.value = res.data.tasks
    } else {
      // 兜底：本地更新当前任务
      for (const p of ganttTasks.value) {
        for (const c of p.children || []) {
          if (c.id === task.id) {
            c.start = newStart; c.end = newEnd
            c.duration = Math.round((new Date(newEnd).getTime() - new Date(newStart).getTime()) / 60000)
          }
        }
      }
    }
    ganttRef.value?.render()
    // 拖动结束弹出编辑任务弹窗：与点击任务一致走 onTaskSelect，完整回填表单
    // （此前只更新 selectedTask 不回填表单，弹窗显示空工序，看起来像"新增工序"）
    const updated = findTask(task.id)
    if (updated) await onTaskSelect(updated)
  } catch { /* 静默 */ }
}

function findTask(id: string): GanttTask|undefined {
  for (const p of ganttTasks.value)
    for (const c of p.children || [])
      if (c.id === id) return c
}
</script>

<style scoped lang="scss">
.gantt-page { padding: 8px; background: #fff; }
.mb8 { margin-bottom: 8px; }
.gantt-layout { display: flex; gap: 0; }
.gantt-main { flex: 1; overflow: hidden; }
.form-tip { font-size: 12px; line-height: 1.4; color: #909399; margin-top: 4px; }
.form-tip.tip-warn { color: #e6a23c; }
</style>
