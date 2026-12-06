<template>
  <view class="detail-page">
    <view v-if="loadError" class="empty-box"><text>{{ loadError }}</text></view>

    <template v-else-if="detail.followId">
      <!-- 单据头 -->
      <view class="card">
        <view class="head-row">
          <text class="title">{{ detail.title }}</text>
          <text class="status" :class="statusClass(detail.status)">{{ statusText(detail.status) }}</text>
        </view>
        <view class="line"><text class="label">跟单编号</text><text class="value">{{ detail.followCode }}</text></view>
        <view class="line"><text class="label">工单</text><text class="value">{{ detail.workorderCode || '-' }}<text v-if="detail.workorderName"> · {{ detail.workorderName }}</text></text></view>
        <view class="line" v-if="detail.processName"><text class="label">工序</text><text class="value">{{ detail.processName }}</text></view>
        <view class="line"><text class="label">截止时间</text><text class="value" :class="{ 'text-danger': detail.status === 'OVERDUE' }">{{ formatTime(detail.dueTime) }}</text></view>
        <view class="line" v-if="detail.requirement"><text class="label">执行要求</text><text class="value">{{ detail.requirement }}</text></view>
      </view>

      <!-- 执行表单 -->
      <view v-if="editable" class="card">
        <view class="section-title">本次跟进</view>
        <view v-if="detail.needQty === 'Y'" class="form-item">
          <text class="form-label">进度数量 <text class="required">*</text></text>
          <input v-model="form.progressQty" type="digit" class="input" placeholder="请输入当前完成数量" />
        </view>
        <view class="form-item">
          <text class="form-label">跟进说明</text>
          <textarea v-model="form.description" class="textarea" maxlength="500" placeholder="如：首件已确认，生产正常" />
        </view>
        <view class="form-item">
          <text class="form-label">现场照片 <text v-if="detail.needPhoto === 'Y'" class="required">*</text></text>
          <view class="image-list">
            <view v-for="(url, idx) in imageList" :key="url" class="image-item">
              <image :src="url" mode="aspectFill" class="image" @click="preview(idx)" />
              <text class="image-del" @click="removeImage(idx)">×</text>
            </view>
            <view v-if="imageList.length < 9" class="image-add" @click="takePhoto">
              <text class="add-icon">+</text>
              <text class="add-text">{{ uploading ? '上传中' : '拍照' }}</text>
            </view>
          </view>
        </view>
        <view v-if="detail.taskId" class="exception-link" @click="goException">
          <text>发现异常？去报异常单 ›</text>
        </view>
      </view>

      <!-- 跟进记录 -->
      <view class="card" v-if="detail.records && detail.records.length">
        <view class="section-title">跟进记录（{{ detail.records.length }}）</view>
        <view v-for="r in detail.records" :key="r.recordId" class="record-item">
          <view class="record-head">
            <text class="record-user">{{ r.reporterName || '-' }}</text>
            <text class="record-time">{{ formatTime(r.reportTime) }}</text>
          </view>
          <view v-if="r.progressQty !== null && r.progressQty !== undefined" class="record-line">进度数量：{{ r.progressQty }}</view>
          <view v-if="r.description" class="record-line">{{ r.description }}</view>
          <view v-if="r.images" class="record-images">
            <image v-for="(u, i) in splitImages(r.images)" :key="i" :src="u" mode="aspectFill" class="record-image" @click="previewUrl(r.images, i)" />
          </view>
        </view>
      </view>

      <view style="height: 160rpx"></view>

      <!-- 底部操作 -->
      <view v-if="editable" class="footer-bar">
        <button v-if="!detail.doneTime && detail.status !== 'DOING'" class="btn-ghost" @click="onStart">开始</button>
        <button class="btn-primary" :disabled="submitting || uploading" @click="onSubmit">
          {{ uploading ? '图片上传中…' : (submitting ? '提交中…' : '提交跟进') }}
        </button>
      </view>
    </template>
  </view>
</template>

<script setup>
import { ref, computed, getCurrentInstance } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { chooseImageAsync } from '@/utils/chooseImage'
import { getFollow, startFollow, submitFollow, uploadFollowImage } from '@/api/mes/pro/follow'

const { proxy } = getCurrentInstance()
const followId = ref(null)
const detail = ref({})
const loadError = ref('')
const submitting = ref(false)
const uploading = ref(false)
const form = ref({ progressQty: '', description: '', images: '' })

const STATUS_TEXT = { PENDING: '待执行', DOING: '执行中', DONE: '已完成', OVERDUE: '已逾期', SKIPPED: '已跳过', CANCELED: '已取消' }
const statusText = (s) => STATUS_TEXT[s] || s || '-'
const statusClass = (s) => s === 'DONE' ? 'status-done' : s === 'OVERDUE' ? 'status-overdue' : s === 'DOING' ? 'status-doing' : 'status-pending'

const editable = computed(() => detail.value.followId && !['DONE', 'SKIPPED', 'CANCELED'].includes(detail.value.status))
const imageList = computed(() => form.value.images ? form.value.images.split(',').filter(Boolean) : [])

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').substring(0, 16)
}

function splitImages(str) {
  return String(str || '').split(',').filter(Boolean)
}

function load() {
  getFollow(followId.value).then((res) => {
    detail.value = res.data || {}
    form.value.images = ''
    form.value.progressQty = ''
    form.value.description = ''
  }).catch(() => { loadError.value = '跟单任务加载失败' })
}

async function takePhoto() {
  if (uploading.value) return
  const remain = 9 - imageList.value.length
  if (remain <= 0) return
  let picked
  try {
    picked = await chooseImageAsync({ count: remain, sizeType: ['compressed'] })
  } catch (e) {
    return
  }
  uploading.value = true
  try {
    for (const path of picked.tempFilePaths) {
      try {
        const r = await uploadFollowImage(path)
        if (r && r.url) {
          form.value.images = form.value.images ? form.value.images + ',' + r.url : r.url
        }
      } catch (e) {
        uni.showToast({ title: '图片上传失败', icon: 'none' })
      }
    }
  } finally {
    uploading.value = false
  }
}

function removeImage(idx) {
  const urls = imageList.value.filter((_, i) => i !== idx)
  form.value.images = urls.join(',')
}

function preview(idx) {
  uni.previewImage({ urls: imageList.value, current: idx })
}

function previewUrl(str, idx) {
  const urls = splitImages(str)
  uni.previewImage({ urls, current: idx })
}

function onStart() {
  startFollow(followId.value).then(() => {
    uni.showToast({ title: '已开始', icon: 'success' })
    load()
  }).catch(() => {})
}

function onSubmit() {
  if (detail.value.needQty === 'Y' && !String(form.value.progressQty).trim()) {
    uni.showToast({ title: '请填写进度数量', icon: 'none' }); return
  }
  if (detail.value.needPhoto === 'Y' && !form.value.images) {
    uni.showToast({ title: '请上传现场照片', icon: 'none' }); return
  }
  if (submitting.value) return
  submitting.value = true
  submitFollow({
    followId: followId.value,
    progressQty: form.value.progressQty === '' ? null : Number(form.value.progressQty),
    description: form.value.description,
    images: form.value.images
  }).then(() => {
    uni.showToast({ title: '提交成功', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 600)
  }).finally(() => { submitting.value = false })
}

function goException() {
  uni.navigateTo({ url: `/pages/mes/pro/exception-create?taskId=${detail.value.taskId}` })
}

onLoad((options) => {
  const id = Number(options?.followId)
  if (!options?.followId || !Number.isInteger(id) || id <= 0) {
    loadError.value = '缺少跟单任务标识'
    return
  }
  followId.value = id
  load()
})
</script>

<style lang="scss" scoped>
.detail-page {
  min-height: 100vh;
  background: #f4f6f9;
  padding: 20rpx;
  box-sizing: border-box;
}
.card {
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
}
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 12rpx;
}
.title {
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
.line {
  display: flex;
  font-size: 26rpx;
  color: #606266;
  margin-top: 8rpx;
}
.label {
  width: 130rpx;
  color: #909399;
  flex-shrink: 0;
}
.value { flex: 1; }
.text-danger { color: #f56c6c; font-weight: 600; }
.section-title {
  font-size: 28rpx;
  font-weight: 600;
  color: #303133;
  margin-bottom: 16rpx;
}
.form-item { margin-bottom: 20rpx; }
.form-label {
  display: block;
  font-size: 26rpx;
  color: #606266;
  margin-bottom: 10rpx;
}
.required { color: #f56c6c; }
.input, .textarea {
  width: 100%;
  background: #f5f7fa;
  border-radius: 12rpx;
  padding: 16rpx;
  font-size: 28rpx;
  box-sizing: border-box;
}
.textarea { height: 140rpx; }
.image-list { display: flex; flex-wrap: wrap; }
.image-item, .image-add {
  width: 150rpx;
  height: 150rpx;
  margin: 0 16rpx 16rpx 0;
  border-radius: 12rpx;
  position: relative;
  overflow: hidden;
}
.image { width: 100%; height: 100%; }
.image-del {
  position: absolute;
  top: 0;
  right: 0;
  width: 40rpx;
  height: 40rpx;
  line-height: 36rpx;
  text-align: center;
  background: rgba(0, 0, 0, 0.5);
  color: #fff;
  font-size: 28rpx;
  border-bottom-left-radius: 12rpx;
}
.image-add {
  border: 2rpx dashed #c0c4cc;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.add-icon { font-size: 48rpx; color: #909399; line-height: 1; }
.add-text { font-size: 22rpx; color: #909399; margin-top: 6rpx; }
.exception-link {
  font-size: 26rpx;
  color: #e6a23c;
  padding-top: 8rpx;
}
.record-item {
  border-top: 1rpx solid #ebeef5;
  padding: 16rpx 0;
}
.record-head {
  display: flex;
  justify-content: space-between;
  font-size: 24rpx;
  color: #909399;
  margin-bottom: 8rpx;
}
.record-user { color: #303133; font-weight: 600; }
.record-line { font-size: 26rpx; color: #606266; margin-top: 4rpx; }
.record-images { display: flex; flex-wrap: wrap; margin-top: 8rpx; }
.record-image { width: 130rpx; height: 130rpx; border-radius: 8rpx; margin: 0 12rpx 12rpx 0; }
.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  gap: 20rpx;
  padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom));
  background: #fff;
  box-shadow: 0 -2rpx 12rpx rgba(0, 0, 0, 0.05);
}
.btn-primary {
  flex: 1;
  background: #409eff;
  color: #fff;
  border-radius: 44rpx;
  font-size: 30rpx;
  line-height: 88rpx;
}
.btn-ghost {
  width: 200rpx;
  background: #ecf5ff;
  color: #409eff;
  border-radius: 44rpx;
  font-size: 30rpx;
  line-height: 88rpx;
  margin: 0;
}
.empty-box {
  text-align: center;
  padding: 120rpx 0;
  color: #909399;
  font-size: 26rpx;
}
</style>
