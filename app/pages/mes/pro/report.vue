<template>
  <view class="container">
    <!-- 流转卡报工标识条（扫码进入时显示） -->
    <view class="card-banner" v-if="card">
      <uni-tag text="流转卡报工" type="primary" size="small" />
      <text class="card-banner-code">{{ card.cardCode }} · {{ card.currentProcessName }}</text>
    </view>

    <!-- 步骤 1：扫码/输入工单编码 -->
    <view class="section">
      <uni-section title="生产工单" type="line">
        <template #right>
          <text class="scan-tip">扫码或输入工单号</text>
        </template>
      </uni-section>
      <view class="search-row">
        <uni-easyinput
          v-model="workorderCode"
          placeholder="输入工单号或扫码"
          :inputBorder="false"
          class="search-input"
          @confirm="searchWorkorder"
        />
        <button class="scan-btn" @click="handleScan" size="mini">
          <uni-icons type="scan" size="20"></uni-icons>
        </button>
        <button class="search-btn cu-btn bg-blue sm" @click="searchWorkorder">查询</button>
      </view>
    </view>

    <!-- 步骤 2：选择工序任务 -->
    <view v-if="workorder" class="section">
      <uni-section title="工单详情" type="line"></uni-section>
      <view class="order-info">
        <view class="info-row">
          <text class="label">工单编码</text>
          <text class="value bold">{{ workorder.workorderCode }}</text>
        </view>
        <view class="info-row">
          <text class="label">工单名称</text>
          <text class="value">{{ workorder.workorderName }}</text>
        </view>
        <view class="info-row">
          <text class="label">产品</text>
          <text class="value">{{ workorder.productName || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="label">状态</text>
          <uni-tag :type="woStatusTagType(workorder.status)" :text="woStatusText(workorder.status)" size="small" />
        </view>
      </view>

      <view class="line-header">
        <text class="bold">选择工序（任务）</text>
      </view>
      <view v-for="(task, idx) in taskList" :key="idx"
        class="task-item" :class="{ active: selectedTaskId === task.taskId }"
        @click="selectTask(task)">
        <view class="task-top">
          <text class="task-name">{{ task.processName || '工序' }}</text>
          <view class="task-tags">
            <uni-tag v-if="task.isOutsource === '1'" type="warning" text="外协" size="small" />
            <uni-tag v-if="task.qcBlocked" type="error" text="不可开工" size="small" />
            <uni-tag v-if="(task.pendingFeedbackCount || 0) > 0" type="warning" :text="'待审核' + task.pendingFeedbackCount" size="small" />
            <uni-tag v-if="selectedTaskId === task.taskId" type="primary" text="已选" size="small" />
          </view>
        </view>
        <view class="task-sub">
          <text class="text-grey">工作站：{{ task.workstationName || '-' }} · 进度：{{ task.quantityProduced || 0 }}/{{ task.quantity || 0 }} {{ workorder.unitName || 'PCS' }}</text>
        </view>
      </view>
      <view v-if="taskList.length === 0" class="empty-tip">该工单暂无可报工的工序任务</view>

      <!-- 外协工序任务（展示用，不可点击报工，厂商手机端录结果） -->
      <view v-if="outsourceTaskList.length > 0" class="completed-section">
        <view class="line-header">
          <text class="bold completed-title">外协工序</text>
        </view>
        <view v-for="(task, idx) in outsourceTaskList" :key="'co-' + idx" class="task-item completed">
          <view class="task-top">
            <text class="task-name">{{ task.processName || '工序' }}</text>
            <uni-tag :type="taskStatusTagType(task.status)" :text="taskStatusLabel(task.status)" size="small" />
          </view>
          <view class="task-sub">
            <text class="text-grey">厂商：{{ task.workstationName || '-' }} · 进度：{{ task.quantityProduced || 0 }}/{{ task.quantity || 0 }} {{ workorder.unitName || 'PCS' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 步骤 3：填报工数量 -->
    <view v-if="selectedTask" class="section">
      <uni-section title="报工数量" type="line"></uni-section>
      <!-- 跟单质检不合格硬拦：展示原因，授权角色可在此一键放行 -->
      <qc-block-bar v-if="isBlocked" :task="selectedTask" @released="onBlockReleased" />
      <!-- 异常上报入口：为当前选中的工序任务报异常（质检硬拦时也可上报） -->
      <view class="exception-entry" @click="goReportException">
        <text class="exception-entry-text">⚠ 报异常</text>
        <uni-icons type="right" size="14" color="#f56c6c"></uni-icons>
      </view>
      <view class="form-box">
        <view class="worker-row">
          <text class="qty-label">报工人</text>
          <text class="worker-val">{{ workerDisplay }}</text>
        </view>
        <view v-show="!isBlocked">
        <input-qty-row v-model="form.quantityInput" :default-val="selectedTask.defaultQuantityInput"
          :unit="inputUnitName" />
        <view class="qty-row">
          <text class="qty-label"><text class="required">*</text>合格数</text>
          <view class="qty-input">
            <uni-number-box v-model="form.quantityQualified" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ outputUnitName }}</text>
          </view>
        </view>
        <view class="qty-row">
          <text class="qty-label">不合格数</text>
          <view class="qty-input">
            <uni-number-box v-model="form.quantityUnqualified" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ outputUnitName }}</text>
          </view>
        </view>
        <view class="qty-row">
          <text class="qty-label">工废</text>
          <view class="qty-input">
            <uni-number-box v-model="form.quantityLaborScrap" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ outputUnitName }}</text>
          </view>
        </view>
        <view class="qty-row">
          <text class="qty-label">料废</text>
          <view class="qty-input">
            <uni-number-box v-model="form.quantityMaterialScrap" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ outputUnitName }}</text>
          </view>
        </view>
        <view class="qty-row">
          <text class="qty-label">待检测</text>
          <view class="qty-input">
            <uni-number-box v-model="form.quantityUncheck" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ outputUnitName }}</text>
          </view>
        </view>
        <view class="qty-row total-row">
          <text class="qty-label">本次报工</text>
          <text class="total-val">{{ totalQuantity }} {{ outputUnitName }}</text>
        </view>
        </view>
      </view>
    </view>

    <!-- 物料消耗（默认带出本工单物料，可调整数量；支持选择其他物料） -->
    <view v-if="selectedTask && !isBlocked" class="section">
      <uni-section title="物料消耗" type="line">
        <template #right>
          <text class="scan-tip">优先带出BOM物料</text>
        </template>
      </uni-section>
      <view class="form-box">
        <view v-for="(c, idx) in consumeList" :key="'consume-' + idx" class="qty-row">
          <text class="qty-label">{{ c.itemName }}<text v-if="c.sourceLabel" class="source-tag">{{ c.sourceLabel }}</text></text>
          <view class="qty-input">
            <uni-number-box v-model="c.quantity" :min="0" :max="99999999" :step="1" :width="110" />
            <text class="unit">{{ c.unitName || 'KG' }}</text>
            <text class="return-del" @click="removeConsume(idx)">删除</text>
          </view>
        </view>
        <view v-if="consumeList.length === 0" class="empty-tip">暂无BOM物料，可手动选择</view>
        <button class="add-return-btn" size="mini" @click="goSelectItem">+ 选择其他物料</button>
      </view>
    </view>

    <!-- 退料（有退料才生成退料单，审核后独立过账） -->
    <view v-if="selectedTask && !isBlocked && consumeList.length > 0" class="section">
      <uni-section title="退料" type="line">
        <template #right>
          <text class="scan-tip">有退料才填写</text>
        </template>
      </uni-section>
      <view class="form-box">
        <view v-for="(r, idx) in returnList" :key="'return-' + idx" class="return-row">
          <picker :range="consumeOptions" range-key="label" @change="onReturnItemChange(r, $event)">
            <view class="return-picker">{{ returnItemLabel(r) }}</view>
          </picker>
          <view class="qty-input">
            <uni-number-box v-model="r.quantityRt" :min="0" :max="99999999" :step="1" :width="100" />
          </view>
          <text class="return-del" @click="removeReturn(idx)">删除</text>
        </view>
        <button class="add-return-btn" size="mini" @click="addReturn">+ 新增退料</button>
      </view>
    </view>

    <!-- 报工扩展属性（工序参数模版中 paramGroup=FEEDBACK_EXT：收袋工/工时/件数等），按参数类型渲染 -->
    <view v-if="selectedTask && !isBlocked && feedbackExtParams.length > 0" class="section">
      <uni-section title="报工扩展属性" type="line"></uni-section>
      <view class="form-box">
        <view v-for="(p, idx) in feedbackExtParams" :key="'ext-' + idx" class="qty-row">
          <text class="qty-label">{{ p.paramName }}</text>
          <view class="qty-input">
            <picker
              v-if="p.paramType === 'PERSON'"
              :range="personOptions"
              range-key="displayName"
              @change="onExtPersonPick(p, $event)"
            >
              <view class="ext-picker">{{ personDisplay(p) || '请选择人员' }}</view>
            </picker>
            <picker
              v-else-if="p.paramType === 'ENUM'"
              :range="extEnumOptions(p)"
              @change="onExtEnumPick(p, $event)"
            >
              <view class="ext-picker">{{ p.actualValue || '请选择' }}</view>
            </picker>
            <picker
              v-else-if="p.paramType === 'DATE'"
              mode="date"
              :value="p.actualValue || ''"
              @change="p.actualValue = $event.detail.value"
            >
              <view class="ext-picker">{{ p.actualValue || '请选择日期' }}</view>
            </picker>
            <switch
              v-else-if="p.paramType === 'BOOLEAN'"
              :checked="p.actualValue === '1'"
              color="#409eff"
              @change="p.actualValue = $event.detail.value ? '1' : '0'"
            />
            <uni-easyinput
              v-else
              v-model="p.actualValue"
              :type="p.paramType === 'INT' || p.paramType === 'DECIMAL' ? 'digit' : 'text'"
              placeholder="请输入"
              :inputBorder="false"
              class="param-easyinput"
            />
            <text v-if="p.unit" class="unit">{{ p.unit }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 完工（仅生产末道工序可勾选） -->
    <view v-if="selectedTask && !isBlocked && isProductionEnd" class="section">
      <uni-section title="完工" type="line"></uni-section>
      <view class="form-box">
        <view class="qty-row">
          <text class="qty-label">本次报工后完成工单</text>
          <switch :checked="form.completeFlag === 'Y'" color="#409eff" @change="onCompleteChange" />
        </view>
        <view v-if="form.completeFlag === 'Y'" class="qty-row">
          <text class="qty-label">完工原因</text>
          <input v-model="form.completeReason" class="reason-input" placeholder="欠产强制完工时填写原因" />
        </view>
        <text class="complete-tip">生产完成不代表交付完成，后续入库/出库节点继续执行</text>
      </view>
    </view>

    <!-- 步骤 3.5：工序参数填报 -->
    <view v-if="selectedTask && !isBlocked && processParams.length > 0" class="section">
      <uni-section title="工序参数" type="line"></uni-section>
      <view class="form-box">
        <view v-for="(p, idx) in processParams" :key="idx" class="param-row">
          <view class="param-head">
            <view class="param-title">
              <text class="param-name">{{ p.paramName }}</text>
              <text v-if="p.unit" class="param-unit">{{ p.unit }}</text>
            </view>
            <!-- 标准图样缩略图，点击放大对照 -->
            <image v-if="p.imageUrl" class="param-thumb"
              :src="fullImgUrl(p.imageUrl.split(',')[0])" mode="aspectFill"
              @click="previewParamImage(p)" />
          </view>
          <text v-if="formatRange(p)" class="param-range">标准范围：{{ formatRange(p) }}</text>
          <view class="param-input">
            <uni-easyinput v-model="p.actualValue" placeholder="输入实际值" :inputBorder="false" class="param-easyinput" />
            <uni-tag v-if="p.isDeviation === 'Y'" type="error" text="偏差" size="mini" />
            <uni-tag v-else-if="p.isDeviation === 'N'" type="success" text="正常" size="mini" />
          </view>
        </view>
      </view>
    </view>

    <!-- 步骤 4：备注 -->
    <view v-if="selectedTask && !isBlocked" class="section">
      <uni-section title="备注（选填）" type="line"></uni-section>
      <view class="form-box">
        <uni-easyinput
          type="textarea"
          v-model="form.remark"
          placeholder="可填写异常说明等"
          :maxlength="200"
        />
      </view>
    </view>

    <!-- 底部提交（质检不合格未放行时隐藏，硬拦以服务端断言为准） -->
    <view v-if="selectedTask && !isBlocked" class="footer-bar">
      <button type="primary" class="confirm-btn" @click="submitReport" :disabled="submitting">
        {{ submitting ? '提交中...' : '提交报工' }}
      </button>
    </view>
  </view>
</template>

<script setup>
import { ref, reactive, computed, watch, getCurrentInstance } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { addFeedback, getFeedbackEntry, getProcessConfig, getConsumeDefaults, getPersonOptions } from '@/api/mes/pro/feedback'
import { getCardScanResult } from '@/api/mes/pro/procard'
import { parseQrPayload } from '@/utils/qrPayload'
import { listParamTemplateByProcessId } from '@/api/mes/pro/paramtemplate'
import InputQtyRow from './components/input-qty-row.vue'
import QcBlockBar from './components/qc-block-bar.vue'
import { useUserStore } from '@/store/modules/user'
import config from '@/config.js'

const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const workorderCode = ref('')
const workorder = ref(null)
const taskList = ref([])
const outsourceTaskList = ref([])
const selectedTaskId = ref(null)
const selectedTask = ref(null)
const submitting = ref(false)

const form = reactive({
  quantityInput: null,
  quantityQualified: 0,
  quantityUnqualified: 0,
  quantityLaborScrap: 0,
  quantityMaterialScrap: 0,
  quantityUncheck: 0,
  overReason: '',
  remark: '',
  completeFlag: 'N',
  completeReason: ''
})
const paramList = ref([])
const processConfig = ref({})
const consumeList = ref([])
const returnList = ref([])
// 人员候选（报工扩展属性 paramType=PERSON，如收袋工）
const personOptions = ref([])

function loadPersonOptions() {
  if (personOptions.value.length > 0) return
  getPersonOptions().then(res => {
    personOptions.value = (res.data || []).map(u => ({
      ...u,
      displayName: u.nickName || u.userName || ''
    }))
  }).catch(() => {})
}

function personDisplay(p) {
  const u = personOptions.value.find(x => x.userId === p.actualUserId)
  return u ? u.displayName : ''
}

function onExtPersonPick(p, e) {
  const u = personOptions.value[Number(e.detail.value)]
  if (!u) return
  p.actualUserId = u.userId
  p.actualValue = u.displayName
}

function extEnumOptions(p) {
  if (!p.enumValues) return []
  try {
    const arr = JSON.parse(p.enumValues)
    return Array.isArray(arr) ? arr.map(v => String(v)) : []
  } catch (e) {
    return p.enumValues.split(',').map(s => s.trim()).filter(Boolean)
  }
}

function onExtEnumPick(p, e) {
  p.actualValue = extEnumOptions(p)[Number(e.detail.value)] || ''
}

const inputUnitName = computed(() => processConfig.value.inputUnitName || workorder.value?.unitName || 'PCS')
const outputUnitName = computed(() => processConfig.value.outputUnitName || workorder.value?.unitName || 'PCS')
const isProductionEnd = computed(() => processConfig.value.isProductionEnd === 'Y')
const consumeOptions = computed(() => consumeList.value.map(c => ({
  ...c,
  label: (c.itemCode || '') + ' ' + (c.itemName || '')
})))
const feedbackExtParams = computed(() => paramList.value.filter(p => p.paramGroup === 'FEEDBACK_EXT'))
const processParams = computed(() => paramList.value.filter(p => p.paramGroup !== 'FEEDBACK_EXT'))
const card = ref(null)                       // 扫码得到的流转卡
const reportedQualifiedSum = ref(0)          // 该卡该工序已报合格数
const pendingTaskId = ref(null)              // 待报工列表带入的 taskId，加载后自动选中

// 本次报工总数 = 合格 + 不合格 + 工废 + 料废 + 待检测
const totalQuantity = computed(() => {
  return Number(form.quantityQualified || 0)
    + Number(form.quantityUnqualified || 0)
    + Number(form.quantityLaborScrap || 0)
    + Number(form.quantityMaterialScrap || 0)
    + Number(form.quantityUncheck || 0)
})

// 报工人：优先任务派工人昵称，未派工显示当前登录人账号（store 仅持久化 userName）
const workerDisplay = computed(() => {
  return selectedTask.value?.workerNick || userStore.name || '当前登录人'
})

// 跟单质检不合格硬拦：锁态由后端入口接口富化，放行后需重拉入口数据解除
const isBlocked = computed(() => selectedTask.value?.qcBlocked === true)

// 放行成功后按当前入口（流转卡 / 工单编码）重拉任务列表并重新选中该任务
function onBlockReleased(releasedTaskId) {
  if (card.value?.cardCode) {
    pendingTaskId.value = releasedTaskId
    scanByCard(card.value.cardCode)
  } else if (workorderCode.value) {
    pendingTaskId.value = releasedTaskId
    searchWorkorder()
  }
}

const WO_STATUS_MAP = {
  PREPARE: '待生产', PRODUCING: '生产中', COMPLETED: '已完成', CANCEL: '已取消', CLOSED: '已关闭'
}
function woStatusText(s) { return WO_STATUS_MAP[s] || s || '' }
function woStatusTagType(s) {
  const m = { COMPLETED: 'success', CANCEL: 'error', CLOSED: 'info', PRODUCING: 'warning' }
  return m[s] || 'default'
}

// 外协任务状态标签（覆盖外协流转状态：PRODUCING/COMPLETED 等）
function taskStatusLabel(s) {
  const m = { PREPARE: '待外发', PRODUCING: '外协中', COMPLETED: '已完工', CANCEL: '已取消' }
  return m[s] || s || ''
}
function taskStatusTagType(s) {
  const m = { COMPLETED: 'success', PRODUCING: 'warning', CANCEL: 'error', PREPARE: 'default' }
  return m[s] || 'default'
}

// 页面入口：扫码分发（Task 5）带入 cardCode / workorderCode / rawCode
onLoad((options) => {
  loadPersonOptions()
  if (!options) return
  // 待报工列表带入 taskId：加载完工单任务后自动选中该工序
  if (options.taskId) pendingTaskId.value = Number(options.taskId)
  if (options.cardCode) {
    scanByCard(options.cardCode)
  } else if (options.workorderCode) {
    workorderCode.value = options.workorderCode
    searchWorkorder()
  } else if (options.rawCode) {
    // 裸码兜底：像卡号就当卡，否则当工单
    const parsed = parseQrPayload(options.rawCode)
    if (parsed && parsed.type === 'CARD') {
      scanByCard(parsed.code)
    } else {
      workorderCode.value = options.rawCode
      searchWorkorder()
    }
  }
})

// 不可报工原因文案
function reasonText(reason) {
  const map = {
    CARD_NOT_FOUND: '未找到该流转卡',
    CARD_COMPLETED: '该流转卡已完工，无需报工',
    CARD_OUTSOURCING: '该流转卡外协中，请到外协收货页操作',
    CARD_SCRAPPED: '该流转卡已报废',
    PROCESS_OUTSOURCED: '下一道工序为外协工序，请在厂商端录结果或到「外协任务」处理',
    NO_REPORTABLE_TASK: '当前工序无可报工任务'
  }
  return map[reason] || '当前不可报工'
}

// 外协工序报工 → 自动跳转外协管理（新建/查看外协单，工单号带入）
function gotoOutsource() {
  const code = (workorder.value && workorder.value.workorderCode) || workorderCode.value.trim()
  if (!code) return
  uni.navigateTo({ url: '/pages/mes/wm/outsource-create?workorderCode=' + encodeURIComponent(code) })
}

// 扫流转卡码 → 后端反查报工上下文 → 单任务自动选中直进填数量步（4 步压成 2 步）
function scanByCard(cardCode) {
  proxy.$modal.loading('查询流转卡...')
  getCardScanResult(cardCode).then(res => {
    proxy.$modal.closeLoading()
    const data = res.data || {}
    if (!data.card) {
      proxy.$modal.msgError('未找到流转卡：' + cardCode)
      return
    }
    // 重置已选状态（与 searchWorkorder 一致）
    workorder.value = null
    taskList.value = []
    outsourceTaskList.value = []
    selectedTaskId.value = null
    selectedTask.value = null
    paramList.value = []
    Object.assign(form, { quantityInput: null, quantityQualified: 0, quantityUnqualified: 0, quantityLaborScrap: 0, quantityMaterialScrap: 0, quantityUncheck: 0, overReason: '', remark: '', completeFlag: 'N', completeReason: '' })
    processConfig.value = {}
    consumeList.value = []
    returnList.value = []

    card.value = data.card
    // 用卡的冗余字段填充 workorder 供 doSubmit 复用 + 页面展示工单信息/外协任务（字段名与 doSubmit body 一致）
    workorder.value = {
      workorderId: data.card.workorderId,
      workorderCode: data.card.workorderCode,
      workorderName: data.card.workorderName,
      productId: data.card.itemId,
      productCode: data.card.itemCode,
      productName: data.card.itemName,
      unitOfMeasure: data.card.unitOfMeasure,
      unitName: data.card.unitName
    }
    taskList.value = data.reportableTasks || []
    outsourceTaskList.value = data.outsourceTasks || []
    reportedQualifiedSum.value = data.reportedQualifiedSum || 0
    if (!data.canReport) {
      // 外协工序：直接跳转外协管理，不再弹「无法报工」阻断
      if (data.reason === 'PROCESS_OUTSOURCED') {
        const doing = outsourceTaskList.value.find(t => t.status === 'PRODUCING')
        proxy.$modal.msg('下一道工序' + (doing && doing.processName ? '「' + doing.processName + '」' : '') + '为外协工序，前往外协管理处理')
        gotoOutsource()
        return
      }
      proxy.$modal.alert(reasonText(data.reason), '无法报工')
      return
    }
    // 单任务自动选中 → 直接进填数量步；放行后重拉携带 taskId 时选中指定任务
    const targetTaskId = pendingTaskId.value
    pendingTaskId.value = null
    if (targetTaskId) {
      const target = taskList.value.find(t => t.taskId === targetTaskId)
      if (target) selectTask(target)
    } else if (taskList.value.length === 1) {
      selectTask(taskList.value[0])
    }
  }).catch(() => {
    proxy.$modal.closeLoading()
    proxy.$modal.msgError('查询流转卡失败')
  })
}

// 扫码
function handleScan() {
  // #ifdef APP-PLUS || H5
  uni.scanCode({
    onlyFromCamera: false,
    scanType: ['barCode', 'qrCode'],
    success: (res) => {
      workorderCode.value = res.result
      searchWorkorder()
    },
    fail: (err) => { console.log('扫码取消:', err) }
  })
  // #endif
  // #ifdef MP-WEIXIN
  uni.scanCode({
    success: (res) => {
      workorderCode.value = res.result
      searchWorkorder()
    }
  })
  // #endif
}

// 查询工单 + 可报工任务（一次请求）
function searchWorkorder() {
  if (!workorderCode.value.trim()) {
    proxy.$modal.msgError('请输入工单号')
    return
  }
  // 待报工列表带入的 taskId：立即取出并清空，保证本次查询只消费一次
  // （失败/工单不存在/无可报工任务等分支也不会残留到下次手动查询）
  const targetTaskId = pendingTaskId.value
  pendingTaskId.value = null

  proxy.$modal.loading('查询中...')
  // 重置已选状态
  workorder.value = null
  taskList.value = []
  outsourceTaskList.value = []
  selectedTaskId.value = null
  selectedTask.value = null
  paramList.value = []
  Object.assign(form, { quantityInput: null, quantityQualified: 0, quantityUnqualified: 0, quantityLaborScrap: 0, quantityMaterialScrap: 0, quantityUncheck: 0, overReason: '', remark: '', completeFlag: 'N', completeReason: '' })
  processConfig.value = {}
  consumeList.value = []
  returnList.value = []

  getFeedbackEntry(workorderCode.value.trim()).then(res => {
    proxy.$modal.closeLoading()
    const data = res.data || {}
    if (!data.workorder) {
      proxy.$modal.msgError(res.msg || '未找到该工单')
      return
    }
    workorder.value = data.workorder
    taskList.value = data.tasks || []
    outsourceTaskList.value = data.outsourceTasks || []
    if (taskList.value.length === 0 && outsourceTaskList.value.length > 0) {
      proxy.$modal.msg('该工单仅剩外协工序，前往外协管理处理')
      gotoOutsource()
    } else if (taskList.value.length === 0) {
      proxy.$modal.msgError('该工单暂无可报工的工序任务')
    }
    // 待报工列表带入 taskId：自动选中对应工序，直进填数量步
    if (targetTaskId) {
      const target = taskList.value.find(t => t.taskId === targetTaskId)
      if (target) {
        selectTask(target)
      } else {
        proxy.$modal.msgError('该工序不可报工或已不在可报工列表中')
      }
    }
  }).catch((err) => {
    proxy.$modal.closeLoading()
    // request.js 已全局 toast 显示后端错误信息，这里不再覆盖
    if (!err) proxy.$modal.msgError('查询失败，请检查工单号')
  })
}

// 选择工序任务
function selectTask(task) {
  // 外协工序任务不可内部报工：提示并引导转外协发货（分切、外协加工等所有外协工序一致）
  if (task.isOutsource === '1') {
    proxy.$modal.confirm('【' + (task.processName || '该工序') + '】为外协工序，不可内部报工。是否前往外协发货？', '转向外协发货')
      .then(() => { gotoOutsource() }).catch(() => {})
    return
  }
  // 重复点击当前已选任务卡：保留用户手改值（上机数量/参数模板等），不重新选中与重载
  if (selectedTaskId.value != null && selectedTaskId.value === task.taskId) return
  selectedTaskId.value = task.taskId
  selectedTask.value = task
  // 上机数量重置为该任务的系统默认值（数字或 null，子组件挂载后会自动带出）
  form.quantityInput = task.defaultQuantityInput != null ? Number(task.defaultQuantityInput) : null
  // 合格数默认带上一道工序审定合格数（后端富化；首道工序无默认值时保持 0）
  form.quantityQualified = task.defaultQuantityQualified != null ? Number(task.defaultQuantityQualified) : 0
  // 加载该工序报工可见的参数模板
  paramList.value = []
  if (task.processId) {
    loadParams(task.processId)
  }
  // 工序单位/生产末道配置 + 工单物料（退料/消耗）
  returnList.value = []
  loadProcessConfig(task.routeId, task.processId)
  loadConsumeDefaults(workorder.value?.workorderId, task.processId)
}

/** 加载工序报工配置：投入/产出单位、是否生产末道 */
function loadProcessConfig(routeId, processId) {
  processConfig.value = {}
  form.completeFlag = 'N'
  form.completeReason = ''
  if (!routeId || !processId) return
  getProcessConfig(routeId, processId).then(res => {
    processConfig.value = res.data || {}
  }).catch(() => { processConfig.value = {} })
}

/** 加载工单默认物料：用于物料消耗与退料物料选择 */
function loadConsumeDefaults(workorderId, processId) {
  consumeList.value = []
  if (!workorderId) return
  getConsumeDefaults(workorderId, processId).then(res => {
    consumeList.value = (res.data || []).map(c => ({
      itemId: c.itemId,
      itemCode: c.itemCode || '',
      itemName: c.itemName || '',
      quantity: Number(c.quantity || 0),
      batchCode: c.batchCode || '',
      unitName: c.unitName || '',
      sourceType: c.sourceType || 'OTHER',
      sourceLabel: c.sourceLabel || '其他'
    }))
  }).catch(() => { consumeList.value = [] })
}

/** 打开物料主数据搜索页，选中后回填到物料消耗 */
function goSelectItem() {
  uni.navigateTo({
    url: '/pages/mes/pro/item-select',
    events: {
      itemSelected: (item) => addConsumeItem(item)
    }
  })
}

function addConsumeItem(item) {
  if (!item || !item.itemId) return
  if (consumeList.value.some(c => c.itemId === item.itemId)) {
    proxy.$modal.msgWarning('该物料已在消耗列表中')
    return
  }
  consumeList.value.push({
    itemId: item.itemId,
    itemCode: item.itemCode || '',
    itemName: item.itemName || '',
    quantity: 1,
    batchCode: '',
    unitName: item.unitName || item.unitOfMeasure || '',
    sourceType: 'OTHER',
    sourceLabel: '其他'
  })
}

function removeConsume(index) {
  consumeList.value.splice(index, 1)
}

function addReturn() {
  returnList.value.push({ itemId: null, itemCode: '', itemName: '', quantityRt: 0, batchCode: '' })
}

function removeReturn(index) {
  returnList.value.splice(index, 1)
}

function onReturnItemChange(row, e) {
  const c = consumeOptions.value[Number(e.detail.value)]
  if (c) {
    row.itemId = c.itemId
    row.itemCode = c.itemCode
    row.itemName = c.itemName
  }
}

function returnItemLabel(row) {
  const c = consumeList.value.find(x => x.itemId === row.itemId)
  return c ? (c.itemCode + ' ' + c.itemName) : '选择退料物料'
}

function onCompleteChange(e) {
  form.completeFlag = e.detail.value ? 'Y' : 'N'
  if (!e.detail.value) form.completeReason = ''
}

// 携当前任务跳转异常上报页
function goReportException() {
  if (!selectedTask.value) return
  uni.navigateTo({ url: '/pages/mes/pro/exception-create?taskId=' + selectedTask.value.taskId })
}

// 加载工序参数模板（只加载报工可见 isReportVisible=Y 且启用 enableFlag=1 的）
function loadParams(processId) {
  listParamTemplateByProcessId(processId).then(res => {
    paramList.value = (res.data || [])
      .filter(t => t.isReportVisible === 'Y' && t.enableFlag === '1')
      .map(t => ({
        templateId: t.templateId,
        workorderParamId: null,
        paramName: t.paramName,
        paramGroup: t.paramGroup || '',
        paramType: t.paramType || '',
        enumValues: t.enumValues || '',
        unit: t.unit || '',
        minValue: t.minValue,
        maxValue: t.maxValue,
        imageUrl: t.imageUrl,
        actualValue: '',
        actualUserId: null,
        isDeviation: null
      }))
  }).catch(() => { paramList.value = [] })
}

// 图片相对路径 → 完整 URL（拼接 baseUrl）
function fullImgUrl(rel) {
  if (!rel) return ''
  if (/^https?:/.test(rel)) return rel
  return config.baseUrl + rel
}

// 点击缩略图全屏预览（支持多图逗号分隔）
function previewParamImage(p) {
  const urls = (p.imageUrl || '').split(',').filter(Boolean).map(fullImgUrl)
  if (urls.length === 0) return
  uni.previewImage({ current: urls[0], urls })
}

// 标准范围格式化
function formatRange(p) {
  if (p.minValue != null && p.maxValue != null) return `${p.minValue} ~ ${p.maxValue}`
  if (p.minValue != null) return `≥ ${p.minValue}`
  if (p.maxValue != null) return `≤ ${p.maxValue}`
  return ''
}

// 实际值变化时本地预判偏差（提交前给工人即时反馈，最终以后端判定为准）
watch(() => paramList.value.map(p => p.actualValue).join(','), () => {
  paramList.value.forEach(p => {
    if (!p.actualValue || (p.minValue == null && p.maxValue == null)) {
      p.isDeviation = null; return
    }
    const v = Number(p.actualValue)
    if (isNaN(v)) { p.isDeviation = null; return }
    p.isDeviation = ((p.minValue != null && v < p.minValue) || (p.maxValue != null && v > p.maxValue)) ? 'Y' : 'N'
  })
})

// 提交报工
async function submitReport() {
  if (isBlocked.value) {
    proxy.$modal.msgError('该工序因质检不合格被拦截，请先放行')
    return
  }
  if (totalQuantity.value <= 0) {
    proxy.$modal.msgError('请至少填写一项报工数量')
    return
  }
  // 防超报软提醒：扫码报工且卡有流转数量时，校验累计合格是否超过流转数
  if (card.value && card.value.quantityTransfered != null) {
    const willTotal = (Number(form.quantityQualified) || 0) + Number(reportedQualifiedSum.value || 0)
    if (willTotal > Number(card.value.quantityTransfered)) {
      try {
        await proxy.$modal.confirm(
          '该卡流转数量 ' + card.value.quantityTransfered + '，已报合格 ' +
          reportedQualifiedSum.value + '，本次合格将超报，是否继续？',
          '超报提醒'
        )
      } catch (e) {
        return
      }
    }
  }
  doSubmit()
}

function doSubmit() {
  const pending = selectedTask.value?.pendingFeedbackCount || 0
  // 第一步：有待审核报工时先提醒
  const pendingConfirm = pending > 0
    ? proxy.$modal.confirm('该工序已有 ' + pending + ' 条待审核报工，是否继续提交？', '重复报工提醒')
    : Promise.resolve()
  pendingConfirm.then(() => {
    // 第二步：正常提交确认
    return proxy.$modal.confirm('确认提交报工？合格' + form.quantityQualified + '，不合格' + form.quantityUnqualified + '。')
  }).then(() => {
    submitting.value = true
    const t = selectedTask.value
    const w = workorder.value
    const body = {
      feedbackType: 'INTERNAL',
      feedbackCode: '',
      taskId: t.taskId,
      cardId: card.value?.cardId || null,
      taskCode: t.taskCode,
      workorderId: w.workorderId,
      workorderCode: w.workorderCode,
      workorderName: w.workorderName,
      processId: t.processId,
      processName: t.processName,
      workstationId: t.workstationId,
      workstationName: t.workstationName,
      itemId: w.productId || t.itemId,
      itemCode: w.productCode || t.itemCode,
      itemName: w.productName || t.itemName,
      unitOfMeasure: w.unitOfMeasure || t.unitOfMeasure,
      unitName: w.unitName || t.unitName,
      routeId: t.routeId,
      quantityInput: form.quantityInput != null ? Number(form.quantityInput) : null,
      quantityFeedback: totalQuantity.value,
      quantityQualified: Number(form.quantityQualified || 0),
      quantityUnqualified: Number(form.quantityUnqualified || 0),
      quantityLaborScrap: Number(form.quantityLaborScrap || 0),
      quantityMaterialScrap: Number(form.quantityMaterialScrap || 0),
      quantityUncheck: Number(form.quantityUncheck || 0),
      overReason: form.overReason || null,
      quantityOtherScrap: 0,
      feedbackChannel: 'APP',
      feedbackTime: null,
      userName: null,
      remark: form.remark || null,
      inputUnitCode: processConfig.value.inputUnitCode || null,
      inputUnitName: inputUnitName.value,
      outputUnitCode: processConfig.value.outputUnitCode || null,
      outputUnitName: outputUnitName.value,
      completeFlag: isProductionEnd.value ? form.completeFlag : 'N',
      completeReason: form.completeFlag === 'Y' ? (form.completeReason || null) : null,
      consumeList: consumeList.value
        .filter(c => c.itemId && Number(c.quantity) > 0)
        .map(c => ({ ...c })),
      returnList: returnList.value
        .filter(r => r.itemId && Number(r.quantityRt) > 0)
        .map(r => ({ ...r, quantityRt: Number(r.quantityRt) })),
      status: 'PREPARE',
      paramList: paramList.value
        .filter(p => p.actualValue !== null && p.actualValue !== '')
        .map(p => ({
          templateId: p.templateId,
          workorderParamId: p.workorderParamId,
          actualValue: p.actualValue,
          actualUserId: p.actualUserId || null
        }))
    }
    return addFeedback(body)
  }).then(() => {
    proxy.$modal.msgSuccess('报工提交成功！')
    setTimeout(() => { proxy.$tab.navigateBack() }, 1500)
  }).catch(e => {
    if (e === false || e === undefined || e === 'cancel' || e?.cancel) return // 用户取消，不提示
    const errMsg = typeof e === 'string' ? e : (e?.msg || e?.message || '未知错误')
    // 外协工序误报工：引导直接转外协发货页
    if (errMsg.indexOf('外发工序') !== -1 || errMsg.indexOf('外协收货回写') !== -1) {
      proxy.$modal.confirm('该工序为外协工序，需走外协发货流程。是否前往外协发货？', '转向外协发货')
        .then(() => { gotoOutsource() }).catch(() => {})
      return
    }
    // 未领料拦截：引导跳转领料页
    if (errMsg.indexOf('尚未领料') !== -1) {
      proxy.$modal.confirm(errMsg + '。是否前往领料？', '去领料')
        .then(() => { uni.navigateTo({ url: '/pages/mes/wm/issue/list' }) }).catch(() => {})
      return
    }
    // 超报拦截：有授权权限的人员填写原因后可重新提交
    if (errMsg.indexOf('超过任务计划数量') !== -1 || errMsg.indexOf('超报原因') !== -1) {
      uni.showModal({
        title: '超报授权',
        editable: true,
        placeholderText: '请填写超报原因（至少2字）',
        success: (res) => {
          if (!res.confirm) return
          const reason = (res.content || '').trim()
          if (reason.length < 2) {
            proxy.$modal.msgError('请填写超报原因（至少2字）')
            return
          }
          form.overReason = reason
          doSubmit()
        }
      })
      return
    }
    proxy.$modal.alert(errMsg, '报工失败')
  }).finally(() => {
    submitting.value = false
  })
}
</script>

<style lang="scss" scoped>
page { background-color: #f5f6f7; min-height: 100%; }

.container { padding-bottom: 120rpx; }

.card-banner {
  display: flex; align-items: center;
  gap: 16rpx;
  padding: 16rpx 24rpx;
  background: #ecf5ff;
  border-radius: 12rpx;
  margin: 20rpx 24rpx 0;
}
.card-banner-code { font-size: 28rpx; color: #303133; }

.section {
  margin: 20rpx 0;
  background: #fff;
}

.scan-tip { color: #999; font-size: 24rpx; }

.search-row {
  display: flex;
  align-items: center;
  padding: 20rpx 24rpx;
  gap: 16rpx;
}
.search-input { flex: 1; }
.scan-btn {
  width: 72rpx; height: 72rpx;
  display: flex; align-items: center; justify-content: center;
  border: 1px solid #e5e5e5; border-radius: 12rpx;
  background: #fff;
  padding: 0; margin: 0;
}
.scan-btn::after { border: none; }
.search-btn { margin: 0; font-size: 26rpx; height: 64rpx; line-height: 64rpx; }

.order-info {
  padding: 16rpx 24rpx 24rpx;
  border-bottom: 1px solid #f0f0f0;
}
.info-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: 8rpx 0;
}
.label { color: #999; font-size: 26rpx; }
.value { font-size: 28rpx; color: #333; }
.bold { font-weight: 600; }

.line-header {
  display: flex; justify-content: space-between;
  padding: 24rpx 24rpx 12rpx;
  font-size: 28rpx;
}
.task-item {
  padding: 24rpx;
  border-bottom: 1px solid #f5f5f5;
  border-left: 6rpx solid transparent;
}
.task-item.active {
  background: #ecf5ff;
  border-left-color: #409eff;
}
.task-top {
  display: flex; justify-content: space-between; align-items: center;
  margin-bottom: 8rpx;
}
.task-tags {
  display: flex; align-items: center; gap: 8rpx;
}
.task-name { font-size: 30rpx; font-weight: 600; color: #333; }
.task-sub { margin-top: 4rpx; }
.text-grey { color: #999; font-size: 24rpx; }
.completed-section { margin-top: 8rpx; }
.completed-title { color: #67c23a; }
.task-item.completed { opacity: 0.75; background: #f0f9eb; border-left-color: #67c23a; }
.empty-tip {
  text-align: center; padding: 40rpx;
  color: #999; font-size: 26rpx;
}

.form-box { padding: 16rpx 24rpx 24rpx; }

.exception-entry {
  display: flex; align-items: center; justify-content: space-between;
  margin: 16rpx 24rpx 0; padding: 18rpx 24rpx;
  background: #fef0f0; border: 1rpx solid #fab6b6; border-radius: 12rpx;
}
.exception-entry-text { font-size: 26rpx; color: #f56c6c; font-weight: 500; }

.param-row {
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f5f5f5;
}
.param-row:last-child { border-bottom: none; }
.param-head {
  display: flex; justify-content: space-between; align-items: center;
  margin-bottom: 8rpx;
}
.param-title { display: flex; align-items: baseline; gap: 12rpx; }
.param-name { font-size: 28rpx; color: #333; font-weight: 600; }
.param-unit { font-size: 24rpx; color: #999; }
.param-thumb {
  width: 64rpx; height: 64rpx; border-radius: 8rpx;
  border: 1rpx solid #e5e5e5; background: #f9f9f9;
}
.param-range { font-size: 24rpx; color: #e6a23c; display: block; margin-bottom: 12rpx; }
.param-input {
  display: flex; align-items: center; gap: 16rpx;
}
.param-easyinput { flex: 1; }
.ext-picker { font-size: 28rpx; color: #303133; min-width: 160rpx; text-align: right; }

.qty-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: 16rpx 0;
  border-bottom: 1px solid #f5f5f5;
}
.worker-row {
  display: flex; justify-content: space-between; align-items: center;
  padding: 16rpx 0;
  border-bottom: 1px solid #f5f5f5;
}
.worker-val { font-size: 28rpx; color: #606266; }
.qty-row:last-child { border-bottom: none; }
.qty-label { font-size: 28rpx; color: #333; }
.required { color: #f56c6c; margin-right: 4rpx; }
.qty-input {
  display: flex; align-items: center; gap: 12rpx;
}
.unit { color: #666; font-size: 24rpx; }
.source-tag {
  margin-left: 8rpx; padding: 2rpx 8rpx;
  font-size: 20rpx; color: #409eff;
  background: #ecf5ff; border-radius: 6rpx;
}
.total-row {
  padding-top: 24rpx;
  border-top: 2rpx solid #e5e5e5;
}
.total-val { font-size: 32rpx; font-weight: 700; color: #409eff; }

.return-row {
  display: flex; align-items: center; gap: 12rpx;
  padding: 12rpx 0;
  border-bottom: 1px solid #f5f5f5;
}
.return-picker {
  flex: 1; min-height: 64rpx; line-height: 64rpx;
  padding: 0 16rpx; background: #f7f8fa; border-radius: 8rpx;
  font-size: 26rpx; color: #333;
}
.return-del { color: #f56c6c; font-size: 24rpx; }
.add-return-btn { margin-top: 16rpx; }
.reason-input {
  flex: 1; height: 64rpx; padding: 0 16rpx;
  background: #f7f8fa; border-radius: 8rpx; font-size: 26rpx;
}
.complete-tip { display: block; margin-top: 8rpx; font-size: 22rpx; color: #909399; }

.footer-bar {
  position: fixed; bottom: 0; left: 0; right: 0;
  padding: 20rpx 32rpx; padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
  background: #fff; border-top: 1px solid #f0f0f0;
  z-index: 100;
}
.confirm-btn {
  width: 100%; height: 88rpx; line-height: 88rpx;
  font-size: 32rpx; border-radius: 12rpx;
}
</style>
