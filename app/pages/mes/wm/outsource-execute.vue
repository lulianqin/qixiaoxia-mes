<template>
  <view class="container">
    <!-- 直达模式：从外协发料页"执行草稿"进入，显示单头信息 -->
    <template v-if="directMode && selectedOrder">
      <uni-section title="执行草稿发料" type="line"></uni-section>
      <view class="form-card">
        <view class="draft-head">
          <text class="code">{{ selectedOrder.orderCode }}</text>
          <uni-tag :text="statusLabel(selectedOrder.status)" :type="statusTag(selectedOrder.status)" size="small" />
        </view>
        <view class="info-line"><text class="meta">工序：{{ selectedOrder.processName || '-' }}</text></view>
        <view class="info-line"><text class="meta">厂商：{{ selectedOrder.vendorName || '-' }}</text></view>
      </view>
    </template>

    <!-- 扫工单码：扫码为主 + 输入兜底 -->
    <template v-else>
    <uni-section title="扫码查草稿外协单" type="line"></uni-section>
    <view class="form-card">
      <view class="scan-row">
        <button class="cu-btn bg-blue sm" @click="scanWorkorder">扫码</button>
        <input class="card-input" v-model="workorderCode" placeholder="扫或输入工单号" confirm-type="search" @confirm="searchDrafts" />
        <button class="cu-btn sm" @click="searchDrafts">搜索</button>
      </view>
    </view>

    <!-- 草稿外协单列表 -->
    <template v-if="searched">
      <uni-section :title="'草稿外协单（' + draftList.length + '）'" type="line"></uni-section>
      <view class="form-card">
        <view v-if="draftList.length === 0" class="empty-hint"><text class="text-grey">该工单暂无草稿外协发料单（可能已执行或无外协工序）</text></view>
        <view v-for="d in draftList" :key="d.orderId" :class="['draft-item', selectedOrderId === d.orderId ? 'selected' : '']" @click="selectDraft(d)">
          <view class="draft-head">
            <text class="code">{{ d.orderCode }}</text>
            <uni-tag :text="statusLabel(d.status)" :type="statusTag(d.status)" size="small" />
          </view>
          <view class="info-line"><text class="meta">工序：{{ d.processName || '-' }}</text></view>
          <view class="info-line"><text class="meta">厂商：{{ d.vendorName || '-' }}</text></view>
          <view class="info-line"><text class="meta">总量：{{ d.issueTotalQty }}</text></view>
        </view>
      </view>
    </template>
    </template>

    <!-- 选中草稿单的发料行编辑 -->
    <template v-if="selectedOrder">
      <template v-if="!isInside">
        <uni-section :title="'发料明细 - ' + (selectedOrder.processName || '')" type="line"></uni-section>
        <view class="form-card">
          <view v-if="issueLines.length === 0" class="empty-hint">
            <text class="text-grey">暂无发料行{{ isDraft ? '，可点击下方「添加物料」补录，或点「带出默认明细」按工单BOM自动生成' : '' }}</text>
          </view>
          <view v-for="(line, idx) in issueLines" :key="idx" class="line-item">
            <view class="line-head">
              <view class="line-head-main">
                <text class="line-name">{{ line.itemName }}</text>
                <text class="line-spec">{{ line.itemCode }}{{ line.specification ? ' · ' + line.specification : '' }}</text>
              </view>
              <text v-if="isDraft" class="line-del" @click="removeLine(idx)">删除</text>
            </view>
            <view class="line-body">
              <view class="line-row" @click="openWarehousePicker(idx)">
                <text class="line-label">仓库</text>
                <view class="picker-value">
                  <text :class="line.warehouseName ? 'value' : 'placeholder'">{{ line.warehouseName || '请选择' }}</text>
                  <uni-icons v-if="isDraft" type="right" size="14" color="#999"></uni-icons>
                </view>
              </view>
              <view class="line-row" v-if="line.instanceCode">
                <text class="line-label">母卷</text>
                <text class="value">{{ line.instanceCode }}</text>
              </view>
              <view class="line-row" v-if="line.batchCode || line.warehouseName">
                <text class="line-label">批次</text>
                <text class="value">{{ line.batchCode || '-' }}</text>
              </view>
              <view class="line-row">
                <text class="line-label">数量</text>
                <input class="qty-input" type="digit" v-model="line.quantity" :disabled="!isDraft" />
                <text class="unit">{{ line.unitName }}</text>
              </view>
            </view>
          </view>
          <view v-if="isDraft" class="line-actions">
            <button class="cu-btn sm" @click="openItemPicker">＋ 添加物料</button>
            <button class="cu-btn sm" @click="loadDefaults()">带出默认明细</button>
            <button v-if="product.productId" class="cu-btn sm" @click="addProductLine">发产品本身</button>
          </view>
        </view>
      </template>

      <!-- 内部加工：不发料、不收货，仅确认下发 -->
      <template v-else>
        <uni-section title="内部加工" type="line"></uni-section>
        <view class="form-card">
          <view class="empty-hint"><text class="text-grey">内部加工物料不出厂，请走生产领料；此处仅确认下发，加工进度在工单报工</text></view>
        </view>
      </template>
    </template>

    <!-- 仓库选择弹窗 -->
    <uni-popup ref="warehousePopup" type="bottom" :is-mask-click="true">
      <view class="popup-content">
        <view class="popup-header"><text class="popup-title">选择仓库（可用批次）</text><text class="popup-close" @click="warehousePopup.close()">关闭</text></view>
        <scroll-view scroll-y class="popup-scroll">
          <view v-if="batchOptions.length === 0" class="empty-hint"><text class="text-grey">暂无可选仓库/库存</text></view>
          <view v-for="b in batchOptions" :key="(b.warehouseId || '') + '-' + (b.batchId || '')" class="popup-item" @click="pickWarehouse(b)">
            <view><text class="line-name">{{ b.warehouseName }}</text><text class="line-spec">{{ b.quantityAvailable != null ? ('可用 ' + b.quantityAvailable + ' · 批次 ' + (b.batchCode || '-')) : '无批次（未入库直发，后端自动补记）' }}</text></view>
            <uni-icons type="right" size="16" color="#ccc"></uni-icons>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 物料选择弹窗 -->
    <uni-popup ref="itemPopup" type="bottom" :is-mask-click="true">
      <view class="popup-content">
        <view class="popup-header">
          <text class="popup-title">选择物料</text>
          <view class="popup-header-actions">
            <text class="popup-sku-add" @click="openSkuCreate">按 SKU 新增</text>
            <text class="popup-close" @click="itemPopup.close()">关闭</text>
          </view>
        </view>
        <view class="popup-search">
          <input class="card-input" v-model="itemKeyword" placeholder="输入物料名称/编码搜索" confirm-type="search" @confirm="searchItems" />
          <button class="cu-btn sm" @click="searchItems">搜索</button>
        </view>
        <scroll-view scroll-y class="popup-scroll">
          <view v-if="itemOptions.length === 0" class="empty-hint"><text class="text-grey">暂无物料，请搜索</text></view>
          <view v-for="it in itemOptions" :key="it.itemId" class="popup-item" @click="pickItem(it)">
            <view><text class="line-name">{{ it.itemName }}</text><text class="line-spec">{{ it.itemCode }}{{ it.specification ? ' · ' + it.specification : '' }}</text></view>
            <uni-icons type="right" size="16" color="#ccc"></uni-icons>
          </view>
        </scroll-view>
      </view>
    </uni-popup>

    <!-- 底部操作（非草稿单只读，不显示操作栏） -->
    <view class="footer-bar" v-if="selectedOrder && isDraft">
      <template v-if="isInside">
        <button class="cu-btn bg-blue lg" style="flex:1" :disabled="submitting" @click="execute">
          {{ submitting ? '提交中...' : '确认下发' }}
        </button>
      </template>
      <template v-else>
        <button class="cu-btn lg" style="flex:1;margin-right:16rpx" :disabled="!canExecute || submitting" @click="saveLines">保存发料行</button>
        <button class="cu-btn bg-blue lg" style="flex:1" :disabled="!canExecute || submitting" @click="execute">
          {{ submitting ? '执行中...' : '执行发料' }}
        </button>
      </template>
    </view>
  </view>
</template>

<script setup>
import { ref, reactive, computed, getCurrentInstance } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { listOutsource, getOutsource, updateIssueLines, executeOutsource, getIssueDefaults } from '@/api/mes/wm/outsource'
import { availableBatches } from '@/api/mes/wm/issue'
import { listItem } from '@/api/mes/md/item'
import { listAllWarehouse } from '@/api/mes/wm/warehouse'

const { proxy } = getCurrentInstance()
const warehousePopup = ref()
const itemPopup = ref()
const workorderCode = ref('')
const searched = ref(false)
const directMode = ref(false)
const draftList = ref([])
const selectedOrderId = ref(null)
const selectedOrder = ref(null)
const issueLines = ref([])
const batchOptions = ref([])
const activeLineIdx = ref(null)
const submitting = ref(false)
const itemKeyword = ref('')
const itemOptions = ref([])
// 默认明细带出的产品信息（供「发产品本身」使用）
const product = reactive({ productId: null, productCode: '', productName: '', productSpecification: '', productQuantity: null, productUnitOfMeasure: null, productUnitName: null })

const STATUS_LABEL = { DRAFT: '草稿', ISSUED: '已发料', VENDOR_RCVD: '已签收', PROCESSING: '加工中', FINISHED: '已完成', SHIPPED: '已发货', RECEIVED: '已收货', CLOSED: '已关闭' }
const STATUS_TAG = { DRAFT: 'default', ISSUED: 'warning', VENDOR_RCVD: 'warning', PROCESSING: 'primary', FINISHED: 'primary', SHIPPED: 'warning', RECEIVED: 'success', CLOSED: 'default' }
function statusLabel(s) { return STATUS_LABEL[s] || s || '' }
function statusTag(s) { return STATUS_TAG[s] || 'default' }

// 从外协列表跳转时带 workorderCode 参数，自动查询；
// 从外协发料页"执行草稿"带 orderId 时，直接加载该草稿单
onLoad((options) => {
  if (options && options.orderId) {
    loadOrderById(options.orderId)
  } else if (options && options.workorderCode) {
    workorderCode.value = options.workorderCode
    searchDrafts()
  }
})

// 将后端发料行映射为可编辑表单行（两处复用，消除重复）
function mapIssueLines(rawLines) {
  return (rawLines || []).map(l => ({
    itemId: l.itemId, itemCode: l.itemCode, itemName: l.itemName, specification: l.specification || '',
    quantity: l.quantity, unitOfMeasure: l.unitOfMeasure || 'TON', unitName: l.unitName || '吨',
    warehouseId: l.warehouseId, warehouseCode: l.warehouseCode || '', warehouseName: l.warehouseName || '',
    batchId: l.batchId || 0, batchCode: l.batchCode || '',
    // 母卷实例必须回传，否则草稿行整体替换会丢掉实例绑定（分切单发料强制要求）
    instanceId: l.instanceId || null, instanceCode: l.instanceCode || null
  }))
}

// 提交前把表单行的 quantity（digit 输入框产出字符串）转为数字
function toNumericLines(lines) {
  return (lines || []).map(l => ({ ...l, quantity: Number(l.quantity) }))
}

// 直达：按 orderId 直接加载草稿单发料明细（不经过工单搜索）
async function loadOrderById(orderId) {
  directMode.value = true
  proxy.$modal.loading('加载发料明细...')
  selectedOrderId.value = Number(orderId)
  try {
    const res = await getOutsource(orderId)
    if (res.data.status !== 'DRAFT') {
      proxy.$modal.msgWarning('该外协单不是草稿状态，无法执行发料')
      selectedOrder.value = res.data
      issueLines.value = mapIssueLines(res.data.issueLines)
      return
    }
    selectedOrder.value = res.data
    searched.value = true
    issueLines.value = mapIssueLines(res.data.issueLines)
    await ensureDefaultLines()
  } catch (e) {
    proxy.$modal.msgError('加载发料明细失败')
    selectedOrder.value = null
  } finally { proxy.$modal.closeLoading() }
}

/** 草稿单进入时只补产品信息（供「发产品本身」按钮用），不再自动带出默认发料行 */
async function ensureDefaultLines() {
  if (!isDraft.value || isInside.value) return
  await loadDefaults(true)
}

/**
 * 带出默认发料明细（手动「带出默认明细」按钮）。
 * @param {boolean} silent 静默模式：仅补产品信息，不改动发料行、不弹提示
 */
async function loadDefaults(silent = false) {
  if (!selectedOrderId.value || !isDraft.value || isInside.value) return
  try {
    const res = await getIssueDefaults(selectedOrderId.value)
    const d = res.data || {}
    Object.assign(product, {
      productId: d.productId, productCode: d.productCode, productName: d.productName,
      productSpecification: d.productSpecification, productQuantity: d.productQuantity,
      productUnitOfMeasure: d.productUnitOfMeasure, productUnitName: d.productUnitName
    })
    // 静默模式只用于取产品信息：不自动填充发料行
    if (silent) return
    const lines = mapIssueLines(d.lines)
    if (lines.length === 0) { proxy.$modal.msg('工单暂无BOM，请点击「添加物料」手动补录'); return }
    await prefillWarehouseForLines(lines)
    issueLines.value = lines
    proxy.$modal.msgSuccess('已带出默认发料明细')
  } catch (e) {
    if (!silent) proxy.$modal.msgError('带出默认明细失败')
  }
}

/**
 * 新加/带出的发料行自动预填仓库：优先 FIFO 可用批次，无批次时取第一个仓库（未入库直发由后端虚拟入库）。
 * 否则 warehouseId 为空会导致「执行发料」按钮保持禁用。
 */
async function prefillWarehouseForLines(lines) {
  for (const line of lines || []) {
    if (!line.itemId || line.warehouseId != null) continue
    try {
      const res = await availableBatches(line.itemId)
      const avail = (res.data || []).find(b => b.quantityAvailable > 0)
      if (avail) {
        line.warehouseId = avail.warehouseId; line.warehouseCode = avail.warehouseCode
        line.warehouseName = avail.warehouseName; line.batchId = avail.batchId || 0; line.batchCode = avail.batchCode || ''
        continue
      }
      const whRes = await listAllWarehouse()
      const wh = (whRes.data || [])[0]
      if (wh) {
        line.warehouseId = wh.warehouseId; line.warehouseCode = wh.warehouseCode
        line.warehouseName = wh.warehouseName; line.batchId = 0; line.batchCode = ''
      }
    } catch (e) {}
  }
}

const canExecute = computed(() => issueLines.value.length > 0
  && issueLines.value.every(l => l.warehouseId != null && Number(l.quantity) > 0))
// 非草稿单（直达模式加载到已执行的单）只读，禁止编辑/执行
const isDraft = computed(() => selectedOrder.value?.status === 'DRAFT')
// 内部加工（INSIDE）：不发料/不收货，只确认下发
const isInside = computed(() => String(selectedOrder.value?.supplierType || '').toUpperCase() === 'INSIDE')

function scanWorkorder() {
  // #ifdef APP-PLUS || H5
  uni.scanCode({
    onlyFromCamera: false, scanType: ['barCode', 'qrCode'],
    success: (res) => { workorderCode.value = res.result; searchDrafts() },
    fail: () => {}
  })
  // #endif
  // #ifdef MP-WEIXIN
  uni.scanCode({ success: (res) => { workorderCode.value = res.result; searchDrafts() } })
  // #endif
}

async function searchDrafts() {
  if (!workorderCode.value.trim()) { proxy.$modal.msgError('请输入工单号'); return }
  proxy.$modal.loading('查询草稿外协单...')
  selectedOrderId.value = null
  selectedOrder.value = null
  issueLines.value = []
  try {
    const res = await listOutsource({ workorderCode: workorderCode.value.trim(), status: 'DRAFT', pageSize: 100 })
    draftList.value = res.rows || []
    searched.value = true
    if (draftList.value.length === 0) {
      proxy.$modal.msg('该工单无草稿外协发料单')
    } else if (draftList.value.length === 1) {
      // 只有一张草稿单，自动选中
      await selectDraft(draftList.value[0])
    }
  } catch (e) {
    proxy.$modal.msgError('查询失败')
  } finally { proxy.$modal.closeLoading() }
}

async function selectDraft(d) {
  proxy.$modal.loading('加载发料明细...')
  selectedOrderId.value = d.orderId
  try {
    const res = await getOutsource(d.orderId)
    if (res.data.status !== 'DRAFT') {
      proxy.$modal.msgWarning('该外协单已执行，仅可查看')
    }
    selectedOrder.value = res.data
    issueLines.value = mapIssueLines(res.data.issueLines)
    await ensureDefaultLines()
  } catch (e) {
    proxy.$modal.msgError('加载发料明细失败')
    selectedOrder.value = null
  } finally { proxy.$modal.closeLoading() }
}

async function openWarehousePicker(idx) {
  if (!isDraft.value) return
  activeLineIdx.value = idx
  try {
    const res = await availableBatches(issueLines.value[idx].itemId)
    batchOptions.value = res.data || []
  } catch (e) { batchOptions.value = [] }
  // 无可用批次（产品本身/在制品未入库直发）时退化为纯仓库选择，批次留空由后端虚拟入库处理
  if (batchOptions.value.length === 0) {
    try {
      const res = await listAllWarehouse()
      batchOptions.value = (res.data || []).map(w => ({
        warehouseId: w.warehouseId, warehouseCode: w.warehouseCode, warehouseName: w.warehouseName,
        batchId: 0, batchCode: '', quantityAvailable: null
      }))
    } catch (e2) { batchOptions.value = [] }
  }
  warehousePopup.value.open()
}

function pickWarehouse(b) {
  const line = issueLines.value[activeLineIdx.value]
  line.warehouseId = b.warehouseId; line.warehouseCode = b.warehouseCode
  line.warehouseName = b.warehouseName; line.batchId = b.batchId || 0; line.batchCode = b.batchCode || ''
  warehousePopup.value.close()
}

// ── 发料明细增删（无发料行的草稿单在App上也能补录）────────────
function openItemPicker() {
  searchItems()
  itemPopup.value.open()
}

async function searchItems() {
  try {
    const res = await listItem({ pageNum: 1, pageSize: 20, itemName: itemKeyword.value || undefined, enableFlag: '1' })
    itemOptions.value = res.rows || []
  } catch (e) { itemOptions.value = [] }
}

async function pickItem(it) {
  const line = {
    itemId: it.itemId, itemCode: it.itemCode, itemName: it.itemName,
    specification: it.specification || '',
    quantity: 0,
    unitOfMeasure: it.unitOfMeasure || 'TON', unitName: it.unitName || '吨',
    batchId: 0, batchCode: '', warehouseId: null, warehouseCode: '', warehouseName: '',
    instanceId: null, instanceCode: null
  }
  await prefillWarehouseForLines([line])
  issueLines.value.push(line)
  itemPopup.value.close()
}

/** 按 SPU + 规格维度新增 SKU 后回填到发料明细 */
function openSkuCreate() {
  uni.navigateTo({
    url: '/pages/mes/pro/sku-create',
    events: { skuSelected: (item) => pickItem(item) }
  })
}

/** 发产品本身：产品/在制品未入库直发，由后端虚拟入库补记 */
async function addProductLine() {
  if (!product.productId) { proxy.$modal.msg('未取到产品信息，请先点「带出默认明细」'); return }
  if (issueLines.value.some(l => l.itemId === product.productId)) { proxy.$modal.msg('发料明细已包含产品本身'); return }
  const line = {
    itemId: product.productId, itemCode: product.productCode || '', itemName: product.productName || '产品本身',
    specification: product.productSpecification || '',
    quantity: Number(product.productQuantity || 0),
    unitOfMeasure: product.productUnitOfMeasure || 'PCS', unitName: product.productUnitName || '个',
    batchId: 0, batchCode: '', warehouseId: null, warehouseCode: '', warehouseName: '',
    instanceId: null, instanceCode: null
  }
  await prefillWarehouseForLines([line])
  issueLines.value.push(line)
}

function removeLine(idx) {
  issueLines.value.splice(idx, 1)
}

async function saveLines() {
  if (isInside.value) return
  if (!canExecute.value) { proxy.$modal.msg('请补全每行仓库和数量'); return }
  submitting.value = true
  try {
    // <input type="digit"> 的 v-model 产出字符串，提交前显式转数字
    await updateIssueLines(selectedOrderId.value, toNumericLines(issueLines.value))
    proxy.$modal.msgSuccess('发料行已保存')
  } catch (e) {} finally { submitting.value = false }
}

async function execute() {
  const inside = isInside.value
  if (!inside && !canExecute.value) { proxy.$modal.msg('请补全每行仓库和数量（无发料行请先添加物料）'); return }
  const confirm = await new Promise(resolve => {
    uni.showModal({
      title: inside ? '确认下发' : '确认执行发料',
      content: inside ? '内部加工仅确认下发，不扣库存、不发料，确认？' : '将扣减库存并将单据置为「已发料」，确认？',
      success: r => resolve(r.confirm)
    })
  })
  if (!confirm) return
  submitting.value = true
  try {
    // 外协单先保存发料行（确保修改生效），再执行扣料；内部加工仅下发，无发料行
    if (!inside) {
      await updateIssueLines(selectedOrderId.value, toNumericLines(issueLines.value))
    }
    await executeOutsource(selectedOrderId.value)
    proxy.$modal.msgSuccess(inside ? '已确认下发' : '发料成功')
    // 从列表移除已执行的单，自动选下一张或返回搜索
    draftList.value = draftList.value.filter(d => d.orderId !== selectedOrderId.value)
    selectedOrder.value = null
    selectedOrderId.value = null
    issueLines.value = []
    if (draftList.value.length === 1) {
      await selectDraft(draftList.value[0])
    } else if (draftList.value.length === 0) {
      setTimeout(() => proxy.$tab.navigateBack(), 1500)
    }
  } catch (e) {} finally { submitting.value = false }
}
</script>

<style lang="scss" scoped>
page { background-color: #f5f6f7; min-height: 100%; padding-bottom: 160rpx; }
.container { padding: 0 0 160rpx; }
.form-card { background: #fff; margin: 16rpx 24rpx; border-radius: 16rpx; padding: 16rpx 24rpx; }
.scan-row { display: flex; align-items: center; gap: 16rpx; padding: 16rpx 0; }
.card-input { flex: 1; background: #f5f6f7; border-radius: 8rpx; padding: 12rpx 20rpx; font-size: 28rpx; }
.empty-hint { padding: 40rpx 0; text-align: center; }
.text-grey { color: #999; font-size: 26rpx; }
.draft-item { padding: 20rpx 0; border-bottom: 1px solid #f5f5f5; }
.draft-item:last-child { border-bottom: none; }
.draft-item.selected { background: #f0f7ff; border-radius: 8rpx; }
.draft-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8rpx; }
.code { font-size: 30rpx; font-weight: 600; color: #333; }
.info-line { display: flex; margin-top: 4rpx; }
.meta { font-size: 26rpx; color: #666; }
.line-item { padding: 20rpx 0; border-bottom: 1px solid #f5f5f5; }
.line-item:last-child { border-bottom: none; }
.line-head { display: flex; flex-direction: row; justify-content: space-between; align-items: flex-start; gap: 12rpx; margin-bottom: 12rpx; }
.line-head-main { display: flex; flex-direction: column; gap: 4rpx; flex: 1; }
.line-del { color: #dd524d; font-size: 26rpx; }
.line-actions { display: flex; flex-wrap: wrap; gap: 16rpx; margin-top: 20rpx; }
.popup-search { display: flex; align-items: center; gap: 16rpx; padding: 16rpx 24rpx; }
.popup-search .card-input {
  flex: 1;
  height: 64rpx;
  line-height: 64rpx;
  padding: 0 20rpx;
  box-sizing: border-box;
  font-size: 28rpx;
}
.popup-header-actions { display: flex; align-items: center; gap: 20rpx; }
.popup-sku-add { font-size: 26rpx; color: #007aff; }
.line-name { font-size: 28rpx; font-weight: 600; color: #333; }
.line-spec { font-size: 24rpx; color: #999; }
.line-body { display: flex; flex-direction: column; gap: 8rpx; padding-left: 16rpx; }
.line-row { display: flex; align-items: center; gap: 16rpx; }
.line-label { color: #666; font-size: 26rpx; width: 80rpx; }
.value { color: #333; font-size: 28rpx; }
.placeholder { color: #ccc; font-size: 28rpx; }
.picker-value { display: flex; align-items: center; gap: 8rpx; flex: 1; justify-content: flex-end; }
.qty-input { flex: 1; font-size: 28rpx; text-align: right; }
.unit { font-size: 24rpx; color: #999; }
.popup-content { background: #fff; border-radius: 24rpx 24rpx 0 0; max-height: 80vh; display: flex; flex-direction: column; }
.popup-header { display: flex; justify-content: space-between; align-items: center; padding: 24rpx; border-bottom: 1px solid #f0f0f0; }
.popup-title { font-size: 30rpx; font-weight: 600; }
.popup-close { color: #999; font-size: 28rpx; }
.popup-scroll { max-height: 60vh; }
.popup-item { display: flex; justify-content: space-between; align-items: center; padding: 24rpx; border-bottom: 1px solid #f5f5f5; }
.footer-bar { position: fixed; left: 0; right: 0; bottom: 0; display: flex; padding: 16rpx 24rpx calc(16rpx + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #eee; }
.cu-btn { border-radius: 12rpx; border: none; }
.cu-btn.sm { font-size: 26rpx; height: 64rpx; line-height: 64rpx; padding: 0 20rpx; }
.cu-btn.lg { font-size: 30rpx; height: 88rpx; line-height: 88rpx; }
.bg-blue { background: #007aff; color: #fff; }
.cu-btn[disabled] { opacity: 0.5; }
</style>
