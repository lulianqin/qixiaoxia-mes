<template>
  <view class="follow-page">
    <!-- 状态 Tab -->
    <view class="tabs">
      <view
        v-for="tab in tabs"
        :key="tab.value"
        class="tab-item"
        :class="{ active: activeTab === tab.value }"
        @click="switchTab(tab.value)"
      >
        {{ tab.label }}
      </view>
    </view>

    <view class="summary" v-if="summaryText">
      <text class="summary-text">{{ summaryText }}</text>
    </view>

    <view v-if="loading" class="empty-box"><text>加载中…</text></view>
    <view v-else-if="!list.length" class="empty-box">
      <text>暂无跟单任务</text>
    </view>

    <view
      v-for="item in list"
      :key="item.followId"
      class="card"
      :class="{ overdue: item.status === 'OVERDUE' }"
      @click="goDetail(item)"
    >
      <view class="card-head">
        <text class="card-title">{{ item.title }}</text>
        <text class="status" :class="statusClass(item.status)">{{ statusText(item.status) }}</text>
      </view>
      <view class="card-line">
        <text class="label">工单</text>
        <text class="value">{{ item.workorderCode || '-' }}<text v-if="item.workorderName"> · {{ item.workorderName }}</text></text>
      </view>
      <view class="card-line" v-if="item.processName">
        <text class="label">工序</text>
        <text class="value">{{ item.processName }}</text>
      </view>
      <view class="card-line">
        <text class="label">截止</text>
        <text class="value" :class="{ 'text-danger': item.status === 'OVERDUE' }">{{ formatTime(item.dueTime) }}</text>
      </view>
      <view class="card-foot">
        <text class="requirement">{{ item.requirement || '' }}</text>
        <button class="go-btn" size="mini" @click.stop="goDetail(item)">去处理</button>
      </view>
    </view>

    <view style="height: 40rpx"></view>
  </view>
</template>

<script setup>
import { ref, computed } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { listMyFollow, myFollowSummary } from '@/api/mes/pro/follow'

const activeTab = ref('PENDING')
const list = ref([])
const loading = ref(false)
const summary = ref({})

// 顶部 tab 按后端返回的状态计数动态生成：逾期为 0 时不展示逾期 tab
const tabs = computed(() => {
  const s = summary.value || {}
  const arr = [{ value: 'PENDING', label: `待执行(${s.pendingCount || 0})` }]
  if ((s.overdueCount || 0) > 0) {
    arr.push({ value: 'OVERDUE', label: `逾期(${s.overdueCount})` })
  }
  arr.push({ value: 'DONE', label: `已完成(${s.doneCount || 0})` })
  arr.push({ value: 'ALL', label: `全部(${s.totalCount || 0})` })
  return arr
})

const summaryText = computed(() => {
  const s = summary.value || {}
  if (!s.totalCount) return ''
  return `共 ${s.totalCount} 项 · 待执行 ${s.pendingCount || 0} 项 · 逾期 ${s.overdueCount || 0} 项`
})

const STATUS_TEXT = { PENDING: '待执行', DOING: '执行中', DONE: '已完成', OVERDUE: '已逾期', SKIPPED: '已跳过', CANCELED: '已取消' }

function statusText(status) {
  return STATUS_TEXT[status] || status || '-'
}

function statusClass(status) {
  if (status === 'DONE') return 'status-done'
  if (status === 'OVERDUE') return 'status-overdue'
  if (status === 'DOING') return 'status-doing'
  return 'status-pending'
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').substring(0, 16)
}

function loadSummary() {
  myFollowSummary().then((res) => {
    summary.value = res.data || {}
    // 逾期任务处理完后该 tab 会动态消失，自动回到待执行
    if (activeTab.value === 'OVERDUE' && !summary.value.overdueCount) {
      activeTab.value = 'PENDING'
    }
  }).catch(() => {})
}

function loadList() {
  loading.value = true
  listMyFollow({ pageNum: 1, pageSize: 200 }).then((res) => {
    let rows = res.rows || []
    if (activeTab.value === 'PENDING') {
      rows = rows.filter(it => ['PENDING', 'DOING'].includes(it.status))
    } else if (activeTab.value === 'OVERDUE') {
      rows = rows.filter(it => it.status === 'OVERDUE')
    } else if (activeTab.value === 'DONE') {
      rows = rows.filter(it => it.status === 'DONE')
    }
    list.value = rows
  }).finally(() => {
    loading.value = false
    uni.stopPullDownRefresh()
  })
}

function refresh() {
  loadSummary()
  loadList()
}

function switchTab(value) {
  activeTab.value = value
  loadList()
}

function goDetail(item) {
  uni.navigateTo({ url: `/pages/mes/pro/follow-detail?followId=${item.followId}` })
}

onShow(() => refresh())
onPullDownRefresh(() => refresh())
</script>

<style lang="scss" scoped>
.follow-page {
  min-height: 100vh;
  background: #f4f6f9;
  padding: 20rpx;
  box-sizing: border-box;
}
.tabs {
  display: flex;
  background: #fff;
  border-radius: 16rpx;
  padding: 8rpx;
  margin-bottom: 16rpx;
}
.tab-item {
  flex: 1;
  text-align: center;
  padding: 16rpx 0;
  font-size: 28rpx;
  color: #606266;
  border-radius: 12rpx;
}
.tab-item.active {
  background: #409eff;
  color: #fff;
  font-weight: 600;
}
.summary {
  padding: 0 8rpx 12rpx;
}
.summary-text {
  font-size: 24rpx;
  color: #909399;
}
.card {
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  border-left: 8rpx solid #409eff;
}
.card.overdue {
  border-left-color: #f56c6c;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 12rpx;
}
.card-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #303133;
  flex: 1;
  margin-right: 16rpx;
}
.status {
  font-size: 22rpx;
  padding: 4rpx 12rpx;
  border-radius: 8rpx;
  flex-shrink: 0;
}
.status-pending { background: #fdf6ec; color: #e6a23c; }
.status-doing { background: #ecf5ff; color: #409eff; }
.status-done { background: #f0f9eb; color: #67c23a; }
.status-overdue { background: #fef0f0; color: #f56c6c; }
.card-line {
  display: flex;
  font-size: 26rpx;
  color: #606266;
  margin-top: 6rpx;
}
.label {
  width: 80rpx;
  color: #909399;
  flex-shrink: 0;
}
.value {
  flex: 1;
}
.text-danger {
  color: #f56c6c;
  font-weight: 600;
}
.card-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 16rpx;
}
.requirement {
  font-size: 22rpx;
  color: #909399;
  flex: 1;
  margin-right: 16rpx;
}
.go-btn {
  background: #409eff;
  color: #fff;
  font-size: 24rpx;
  border-radius: 30rpx;
  padding: 0 24rpx;
  line-height: 52rpx;
}
.empty-box {
  text-align: center;
  padding: 120rpx 0;
  color: #909399;
  font-size: 26rpx;
}
</style>
