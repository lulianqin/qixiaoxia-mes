<template>
  <view class="container">
    <view v-if="loading" class="loading-box">
      <uni-load-more status="loading" />
    </view>

    <template v-else-if="record">
      <!-- 基本信息 -->
      <uni-section title="外协单信息" type="line"></uni-section>
      <view class="info-card">
        <view class="info-row">
          <text class="label">单号</text>
          <text class="value bold">{{ record.orderCode }}</text>
        </view>
        <view class="info-row">
          <text class="label">状态</text>
          <uni-tag :type="statusTagType(record.status)" :text="statusText(record.status)" size="small" />
        </view>
        <view class="info-row">
          <text class="label">来源</text>
          <text class="value">{{ sourceText(record.sourceType) }}</text>
        </view>
        <view class="info-row">
          <text class="label">加工类型</text>
          <text class="value">{{ isInside ? '厂内加工' : '外协加工' }}</text>
        </view>
        <view class="info-row">
          <text class="label">外协厂商</text>
          <text class="value">{{ record.vendorName || '-' }}</text>
        </view>
        <view class="info-row">
          <text class="label">发料总量</text>
          <text class="value bold">{{ record.issueTotalQty }}{{ record.issueTotalQty ? '吨' : '' }}</text>
        </view>
        <view class="info-row" v-if="record.recptTotalQty > 0">
          <text class="label">收货总量</text>
          <text class="value">{{ record.recptTotalQty }}吨</text>
        </view>
        <view class="info-row" v-if="record.feedbackId">
          <text class="label">报工ID</text>
          <text class="value">{{ record.feedbackId }}</text>
        </view>
        <view class="info-row link-row" v-if="record.iqcId" @click="goInspect">
          <text class="label">来料检验</text>
          <view class="link-value">
            <text class="link-text">{{ record.iqcCode || '查看检验单' }}</text>
            <text class="link-arrow">›</text>
          </view>
        </view>
      </view>

      <!-- 发料明细 -->
      <uni-section title="发料明细" type="line"></uni-section>
      <view class="info-card">
        <view v-if="(record.issueLines || []).length === 0" class="detail-empty">
          <text class="detail-meta">{{ isDraftOutside ? '暂无发料明细，点下方「执行发料」可补录后发料' : '暂无发料明细' }}</text>
        </view>
        <view v-for="line in (record.issueLines || [])" :key="line.lineId" class="detail-row">
          <view class="detail-main">
            <text class="detail-code">{{ line.itemName }}</text>
            <text class="detail-meta">{{ line.quantity }}{{ line.unitName }} · {{ line.warehouseName }}</text>
          </view>
        </view>
      </view>

      <!-- 收货明细 -->
      <template v-if="(record.recptLines || []).length > 0">
        <uni-section title="收货明细" type="line"></uni-section>
        <view class="info-card">
          <view v-for="line in record.recptLines" :key="line.lineId" class="detail-row">
            <view class="detail-main">
              <text class="detail-code">{{ line.itemName }}</text>
              <text class="detail-meta">{{ line.quantity }}{{ line.unitName }} · {{ line.warehouseName }}</text>
            </view>
          </view>
        </view>
      </template>

      <!-- 草稿单：跳转发料页（外协可补录发料明细后发料；内部加工仅确认下发） -->
      <view v-if="record.status === 'DRAFT'" class="footer-bar">
        <button class="cu-btn bg-blue lg" style="flex:1" @click="goExecute">{{ isInside ? '确认下发' : '执行发料' }}</button>
      </view>
    </template>
  </view>
</template>

<script setup>
import { ref, computed, getCurrentInstance } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getOutsource } from '@/api/mes/wm/outsource'

const { proxy } = getCurrentInstance()
const record = ref(null)
const loading = ref(true)

/** 内部加工（INSIDE）：不发料/不收货，只确认下发 */
const isInside = computed(() => String(record.value?.supplierType || '').toUpperCase() === 'INSIDE')
/** 外协草稿单：可去发料页补录明细并发料 */
const isDraftOutside = computed(() => record.value?.status === 'DRAFT' && !isInside.value)

function goExecute() {
  if (!record.value) return
  proxy.$tab.navigateTo('/pages/mes/wm/outsource-execute?orderId=' + record.value.orderId)
}

const STATUS_MAP = {
  DRAFT: '草稿', ISSUED: '已发料', VENDOR_RCVD: '已签收', PROCESSING: '加工中',
  FINISHED: '已完成', SHIPPED: '已发货', RECEIVED: '已收货', CLOSED: '已关闭'
}
function statusText(s) { return STATUS_MAP[s] || s || '' }
function statusTagType(s) {
  const m = {
    DRAFT: 'default', ISSUED: 'warning', VENDOR_RCVD: 'warning', PROCESSING: 'primary',
    FINISHED: 'primary', SHIPPED: 'warning', RECEIVED: 'success', CLOSED: 'default'
  }
  return m[s] || 'default'
}
const SOURCE_MAP = { GENERIC: '通用', SLITTING: '分切', PRINTING: '印刷' }
function sourceText(s) { return SOURCE_MAP[s] || s || '-' }

onLoad((options) => {
  const orderId = options.orderId
  if (!orderId) { proxy.$modal.msgError('缺少外协单ID'); return }
  getOutsource(orderId).then(res => {
    record.value = res.data
    loading.value = false
  }).catch(() => { loading.value = false })
})

function goInspect() {
  if (!record.value || !record.value.iqcId) return
  proxy.$tab.navigateTo('/pages/mes/qc/inspect?type=IQC&id=' + record.value.iqcId)
}
</script>

<style lang="scss" scoped>
page { background-color: #f5f6f7; min-height: 100%; padding-bottom: 140rpx; }
.loading-box { display: flex; justify-content: center; padding: 80rpx 0; }
.info-card { background: #fff; margin: 16rpx 24rpx; border-radius: 16rpx; padding: 8rpx 24rpx; }
.info-row { display: flex; justify-content: space-between; align-items: center; padding: 20rpx 0; border-bottom: 1px solid #f5f5f5; }
.info-row:last-child { border-bottom: none; }
.label { color: #999; font-size: 26rpx; }
.value { font-size: 28rpx; color: #333; }
.bold { font-weight: 600; }
.link-row { cursor: pointer; }
.link-value { display: flex; align-items: center; gap: 8rpx; }
.link-text { font-size: 28rpx; color: #409eff; }
.link-arrow { font-size: 32rpx; color: #c0c4cc; }
.detail-row { display: flex; justify-content: space-between; align-items: center; padding: 20rpx 0; border-bottom: 1px solid #f5f5f5; }
.detail-row:last-child { border-bottom: none; }
.detail-main { display: flex; flex-direction: column; gap: 4rpx; }
.detail-empty { padding: 24rpx 0; text-align: center; }
.footer-bar { position: fixed; left: 0; right: 0; bottom: 0; display: flex; padding: 16rpx 24rpx calc(16rpx + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #eee; }
.cu-btn.lg { font-size: 30rpx; height: 88rpx; line-height: 88rpx; border-radius: 12rpx; border: none; }
.bg-blue { background: #007aff; color: #fff; }
.detail-code { font-size: 28rpx; font-weight: 600; color: #333; }
.detail-meta { font-size: 24rpx; color: #999; }
</style>
