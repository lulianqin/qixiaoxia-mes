<template>
  <view class="container">
    <!-- 搜索区 -->
    <view class="search-box">
      <view class="search-row">
        <uni-easyinput
          v-model="query.itemCode"
          placeholder="物料编码/扫码"
          :inputBorder="false"
          class="search-input"
          @confirm="handleQuery"
        />
        <button class="scan-btn" size="mini" @click="handleScan">
          <uni-icons type="scan" size="20"></uni-icons>
        </button>
        <button class="search-btn cu-btn bg-blue sm" @click="handleQuery">查询</button>
      </view>
      <view class="search-row second-row">
        <uni-easyinput
          v-model="query.itemName"
          placeholder="物料名称"
          :inputBorder="false"
          class="search-input"
          @confirm="handleQuery"
        />
      </view>
      <view class="sku-add-row">
        <button class="cu-btn bg-green sm sku-add-btn" @click="openSkuCreate">按 SKU 新增</button>
      </view>
    </view>

    <!-- 物料列表 -->
    <view class="list">
      <view
        v-for="item in itemList"
        :key="item.itemId"
        class="item-card"
        @click="handleSelect(item)"
      >
        <view class="item-main">
          <text class="item-name">{{ item.itemName }}</text>
          <text class="item-code">{{ item.itemCode }}</text>
        </view>
        <view class="item-sub">
          <text class="item-spec">{{ item.specification || '无规格' }}</text>
          <text class="item-unit">{{ item.unitName || item.unitOfMeasure || '' }}</text>
        </view>
        <view class="item-tags">
          <text v-if="item.itemTypeName" class="tag">{{ item.itemTypeName }}</text>
          <text v-if="item.batchFlag === '1'" class="tag tag-batch">批次管理</text>
        </view>
      </view>

      <view v-if="!loading && itemList.length === 0" class="empty-tip">未找到物料</view>
      <view v-if="loading" class="load-tip">加载中...</view>
      <view v-if="!loading && itemList.length > 0 && !finished" class="load-more" @click="loadMore">加载更多</view>
      <view v-if="!loading && finished && itemList.length > 0" class="load-tip">没有更多了</view>
    </view>
  </view>
</template>

<script setup>
import { reactive, ref, getCurrentInstance } from 'vue'
import { onLoad, onReachBottom } from '@dcloudio/uni-app'
import { listItem } from '@/api/mes/md/item'

const { proxy } = getCurrentInstance()

const query = reactive({
  pageNum: 1,
  pageSize: 20,
  itemCode: '',
  itemName: '',
  enableFlag: '1'
})
const itemList = ref([])
const loading = ref(false)
const finished = ref(false)

onLoad(() => {
  getList()
})

onReachBottom(() => {
  loadMore()
})

function getList(append = false) {
  if (loading.value) return
  loading.value = true
  listItem(query).then(res => {
    const rows = res.rows || []
    itemList.value = append ? itemList.value.concat(rows) : rows
    finished.value = rows.length < query.pageSize
    loading.value = false
  }).catch(() => {
    loading.value = false
  })
}

function handleQuery() {
  query.pageNum = 1
  finished.value = false
  getList()
}

function loadMore() {
  if (finished.value || loading.value) return
  query.pageNum += 1
  getList(true)
}

function handleScan() {
  if (typeof uni.scanCode !== 'function') {
    proxy.$modal.msg('当前环境不支持扫码，请手动输入物料编码')
    return
  }
  uni.scanCode({
    onlyFromCamera: false,
    scanType: ['barCode', 'qrCode'],
    success: (res) => {
      query.itemCode = res.result || ''
      handleQuery()
    },
    fail: () => {}
  })
}

function handleSelect(item) {
  try {
    const ec = proxy && proxy.getOpenerEventChannel && proxy.getOpenerEventChannel()
    if (ec && ec.emit) ec.emit('itemSelected', item)
  } catch (e) {
    // eventChannel 不可用时忽略，直接返回
  }
  uni.navigateBack()
}

/** 没有现成物料时，按 SPU + 规格维度新增 SKU，再回传给当前页面 */
function openSkuCreate() {
  uni.navigateTo({
    url: '/pages/mes/pro/sku-create',
    events: {
      skuSelected: (item) => handleSelect(item)
    }
  })
}
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  background: #f5f6f8;
  padding-bottom: 24rpx;
}
.search-box {
  background: #fff;
  padding: 16rpx 24rpx;
  border-bottom: 1px solid #f0f0f0;
}
.search-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.second-row {
  margin-top: 12rpx;
}
.sku-add-row {
  margin-top: 12rpx;
  display: flex;
  justify-content: flex-end;
}
.sku-add-btn {
  height: 60rpx;
  line-height: 60rpx;
  padding: 0 24rpx;
  font-size: 24rpx;
}
.search-input {
  flex: 1;
  background: #f7f8fa;
  border-radius: 8rpx;
  min-height: 68rpx;
}
.scan-btn {
  width: 72rpx;
  height: 68rpx;
  line-height: 68rpx;
  padding: 0;
  background: #f7f8fa;
  border-radius: 8rpx;
}
.search-btn {
  height: 68rpx;
  line-height: 68rpx;
  padding: 0 28rpx;
}
.list {
  padding: 16rpx 24rpx;
}
.item-card {
  background: #fff;
  border-radius: 12rpx;
  padding: 20rpx 24rpx;
  margin-bottom: 16rpx;
  border: 1px solid #f0f0f0;
}
.item-main {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 16rpx;
}
.item-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #303133;
  flex: 1;
}
.item-code {
  font-size: 24rpx;
  color: #909399;
}
.item-sub {
  display: flex;
  justify-content: space-between;
  margin-top: 10rpx;
  font-size: 24rpx;
  color: #606266;
}
.item-spec {
  flex: 1;
}
.item-unit {
  color: #409eff;
  margin-left: 16rpx;
}
.item-tags {
  margin-top: 10rpx;
  display: flex;
  gap: 10rpx;
}
.tag {
  font-size: 20rpx;
  color: #606266;
  background: #f2f3f5;
  padding: 2rpx 10rpx;
  border-radius: 6rpx;
}
.tag-batch {
  color: #409eff;
  background: #ecf5ff;
}
.empty-tip,
.load-tip {
  text-align: center;
  color: #909399;
  font-size: 26rpx;
  padding: 40rpx 0;
}
.load-more {
  text-align: center;
  color: #409eff;
  font-size: 26rpx;
  padding: 24rpx 0;
}
</style>
