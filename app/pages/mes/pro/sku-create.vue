<template>
  <view class="container">
    <uni-section title="按规格选择/新增 SKU" type="line"></uni-section>

    <view class="form-card">
      <view class="form-row">
        <text class="label">产品大类 <text class="required">*</text></text>
        <view class="picker-value" @click="openSpuPicker">
          <text :class="spu ? 'value' : 'placeholder'">{{ spu ? spu.label : '点击搜索选择 SPU' }}</text>
          <uni-icons type="right" size="16" color="#999"></uni-icons>
        </view>
      </view>

      <template v-if="identityAttrs.length">
        <view v-for="attr in identityAttrs" :key="attr.attrCode" class="form-row attr-row">
          <text class="label">
            {{ attr.attrName }}<text v-if="attr.required === '1'" class="required">*</text>
            <text v-if="attr.attrUnit" class="unit">({{ attr.attrUnit }})</text>
          </text>
          <view class="attr-inputs">
            <picker
              v-if="optionsOf(attr).length"
              mode="selector"
              :range="optionsOf(attr)"
              @change="onOptionPick(attr, $event)"
            >
              <view class="picker-value small">
                <text :class="values[attr.attrCode] ? 'value' : 'placeholder'">
                  {{ values[attr.attrCode] || '选择已有值' }}
                </text>
                <uni-icons type="down" size="12" color="#999"></uni-icons>
              </view>
            </picker>
            <uni-easyinput
              v-model="newValues[attr.attrCode]"
              placeholder="或直接输入新值"
              :inputBorder="true"
              class="new-input"
            />
          </view>
        </view>

        <view class="form-row">
          <text class="label">规格预览</text>
          <text class="preview">{{ preview || '填写后自动生成' }}</text>
        </view>

        <view class="form-row">
          <text class="label">选项维护</text>
          <view class="switch-row">
            <switch :checked="saveOptions" color="#409eff" @change="onSaveOptionsChange" />
            <text class="hint">新输入的值保存到规格字典</text>
          </view>
        </view>
      </template>

      <view v-else-if="spu" class="empty-hint">
        <text class="text-grey">该分类未配置 SKU 规格维度，请使用现有物料或按名称新增</text>
      </view>
      <view v-else class="empty-hint">
        <text class="text-grey">请选择产品大类</text>
      </view>
    </view>

    <view class="footer-submit">
      <button class="cu-btn bg-blue lg" :disabled="!canSubmit || saving" @click="confirm">
        {{ saving ? '处理中...' : '确 定' }}
      </button>
    </view>

    <!-- 产品大类选择（SPU 较多，支持搜索；仅父级产品，不含 SKU 变体） -->
    <uni-popup ref="spuPopup" type="bottom" :is-mask-click="true">
      <view class="popup-content">
        <view class="popup-header">
          <text class="popup-title">选择产品大类（SPU）</text>
          <text class="popup-close" @click="spuPopup.close()">关闭</text>
        </view>
        <view class="popup-search">
          <input class="search-input" v-model="spuKeyword" placeholder="输入编码/名称搜索" confirm-type="search" />
          <button class="cu-btn sm" @click="spuKeyword = spuKeyword.trim()">搜索</button>
        </view>
        <view class="popup-tip"><text class="hint">共 {{ spuTotal }} 个 SPU（仅父级产品，不含 SKU 变体{{ spuTotal > 100 ? '；最多展示前100条' : '' }}）</text></view>
        <scroll-view scroll-y class="popup-scroll">
          <view v-if="filteredSpus.length === 0" class="empty-hint"><text class="text-grey">未匹配到产品，请换个关键词</text></view>
          <view v-for="it in filteredSpus" :key="it.itemId" class="popup-item" @click="pickSpu(it)">
            <view class="spu-main">
              <text class="spu-name">{{ it.itemName }}</text>
              <text class="spu-meta">{{ it.itemCode }}{{ it.itemTypeName ? ' · ' + it.itemTypeName : '' }}</text>
            </view>
            <uni-icons type="right" size="16" color="#ccc"></uni-icons>
          </view>
        </scroll-view>
      </view>
    </uni-popup>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { listItem, specVariantItem } from '@/api/mes/md/item'
import { getEffAttrSchema, listSpecOptions, saveSpecOptions } from '@/api/mes/md/attr'

const { proxy } = getCurrentInstance()

const spuOptions = ref([])
const spu = ref(null)
const spuPopup = ref()
const spuKeyword = ref('')
const schema = ref([])
const values = reactive({})
const newValues = reactive({})
const saveOptions = ref(true)
const saving = ref(false)

const identityAttrs = computed(() =>
  (schema.value || []).filter(a => a.skuDimension === '1' && a.attrCode
    && (a.attrScope || 'PRODUCT') === 'PRODUCT'))

const preview = computed(() => identityAttrs.value
  .map(a => {
    const v = valueOf(a)
    if (!v) return ''
    return a.attrUnit && !String(v).endsWith(a.attrUnit) ? `${v}${a.attrUnit}` : String(v)
  })
  .filter(Boolean)
  .join('/'))

const canSubmit = computed(() => !!spu.value && identityAttrs.value.length > 0
  && identityAttrs.value.every(a => a.required !== '1' || !!valueOf(a)))

/** 产品大类搜索匹配：编码/名称模糊匹配 */
const matchedSpus = computed(() => {
  const kw = spuKeyword.value.trim().toLowerCase()
  if (!kw) return spuOptions.value
  return spuOptions.value.filter(it =>
    String(it.itemCode || '').toLowerCase().includes(kw)
    || String(it.itemName || '').toLowerCase().includes(kw))
})
/** 匹配总数（用于提示，不受展示条数限制） */
const spuTotal = computed(() => matchedSpus.value.length)
/** 实际展示：最多 100 条，避免一次渲染过多 */
const filteredSpus = computed(() => matchedSpus.value.slice(0, 100))

onLoad(() => loadSpus())

function openSpuPicker() {
  spuKeyword.value = ''
  spuPopup.value.open()
}

function pickSpu(it) {
  spuPopup.value.close()
  selectSpu(it)
}

function loadSpus() {
  // parentIdFilter=spu 后端只返回 parent_id=0 的父级产品（不含 SKU 变体）
  listItem({ parentIdFilter: 'spu', pageNum: 1, pageSize: 1000, enableFlag: '1' }).then(res => {
    spuOptions.value = (res.rows || []).map(it => ({
      ...it,
      label: `${it.itemCode || ''} ${it.itemName || ''}`.trim()
    }))
  }).catch(() => {})
}

function selectSpu(selected) {
  if (!selected) return
  spu.value = selected
  schema.value = []
  Object.keys(values).forEach(k => delete values[k])
  Object.keys(newValues).forEach(k => delete newValues[k])
  if (!selected.itemTypeId) return
  getEffAttrSchema(selected.itemTypeId).then(res => {
    schema.value = res.data || []
    const defaults = selected.extAttrs || {}
    identityAttrs.value.forEach(a => {
      values[a.attrCode] = defaults[a.attrCode] || ''
    })
  }).catch(() => {})
}

function optionsOf(attr) {
  if (!attr.optionsJson) return []
  try {
    const arr = JSON.parse(attr.optionsJson)
    return Array.isArray(arr) ? arr : []
  } catch (e) {
    return []
  }
}

function onOptionPick(attr, e) {
  const opts = optionsOf(attr)
  const val = opts[Number(e.detail.value)]
  if (val == null) return
  values[attr.attrCode] = val
  newValues[attr.attrCode] = ''
}

function valueOf(attr) {
  const manual = (newValues[attr.attrCode] || '').trim()
  return manual || values[attr.attrCode] || ''
}

function onSaveOptionsChange(e) {
  saveOptions.value = !!e.detail.value
}

async function saveNewOptions(item) {
  for (const attr of identityAttrs.value) {
    const value = valueOf(attr)
    if (!value) continue
    const existingOptions = optionsOf(attr)
    if (existingOptions.includes(value)) continue
    const typeId = attr.itemTypeId || spu.value?.itemTypeId || item.itemTypeId
    if (!typeId || !attr.attrId) continue
    try {
      const res = await listSpecOptions(typeId, attr.attrId)
      const list = (res.data || []).map(o => o.optionValue)
      if (!list.includes(value)) list.push(value)
      await saveSpecOptions({
        itemTypeId: typeId,
        attrId: attr.attrId,
        options: list.map((v, i) => ({ optionValue: v, sortOrder: i, enableFlag: '1' }))
      })
    } catch (e) {
      // 选项保存失败不影响 SKU 创建
    }
  }
}

async function confirm() {
  if (!canSubmit.value || saving.value) return
  const missing = identityAttrs.value.find(a => a.required === '1' && !valueOf(a))
  if (missing) {
    proxy.$modal.msgWarning(`请填写${missing.attrName}`)
    return
  }
  saving.value = true
  uni.showLoading({ title: '处理中', mask: true })
  try {
    const extAttrs = {}
    identityAttrs.value.forEach(a => { extAttrs[a.attrCode] = valueOf(a) })
    const res = await specVariantItem({ parentId: spu.value.itemId, extAttrs })
    const item = res.data || res
    if (saveOptions.value) await saveNewOptions(item)
    proxy.$modal.msgSuccess(`已关联 SKU：${item.itemCode}`)
    emitSelected(item)
  } catch (e) {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
    uni.hideLoading()
  }
}

function emitSelected(item) {
  try {
    const ec = proxy && proxy.getOpenerEventChannel && proxy.getOpenerEventChannel()
    if (ec && ec.emit) ec.emit('skuSelected', item)
  } catch (e) {
    // eventChannel 不可用时忽略
  }
  uni.navigateBack()
}
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  background: #f5f6f8;
  padding-bottom: 160rpx;
}
.form-card {
  background: #fff;
  margin: 16rpx 24rpx;
  border-radius: 12rpx;
  padding: 8rpx 24rpx;
}
.form-row {
  display: flex;
  align-items: center;
  min-height: 88rpx;
  border-bottom: 1px solid #f2f3f5;
}
.form-row:last-child {
  border-bottom: none;
}
.label {
  width: 190rpx;
  font-size: 28rpx;
  color: #606266;
  flex-shrink: 0;
}
.required {
  color: #f56c6c;
  margin-left: 4rpx;
}
.unit {
  color: #909399;
  font-size: 24rpx;
  margin-left: 4rpx;
}
.picker-value {
  flex: 1;
  display: flex;
  justify-content: space-between;
  align-items: center;
  min-height: 80rpx;
  font-size: 28rpx;
}
.picker-value.small {
  min-height: 72rpx;
  background: #f7f8fa;
  border-radius: 8rpx;
  padding: 0 16rpx;
  margin-bottom: 8rpx;
}
.value {
  color: #303133;
}
.placeholder {
  color: #c0c4cc;
}
.attr-row {
  align-items: flex-start;
  padding: 12rpx 0;
}
.attr-inputs {
  flex: 1;
  display: flex;
  flex-direction: column;
}
.new-input {
  min-height: 72rpx;
}
.preview {
  flex: 1;
  color: #409eff;
  font-size: 28rpx;
  word-break: break-all;
}
.switch-row {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.hint {
  font-size: 24rpx;
  color: #909399;
}
.empty-hint {
  padding: 40rpx 0;
  text-align: center;
}
.footer-submit {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 16rpx 24rpx calc(16rpx + env(safe-area-inset-bottom));
  background: #fff;
  box-shadow: 0 -4rpx 12rpx rgba(0, 0, 0, 0.04);
}
.footer-submit .cu-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
}
/* 产品大类选择弹窗 */
.popup-content {
  background: #fff;
  border-radius: 24rpx 24rpx 0 0;
  max-height: 80vh;
  display: flex;
  flex-direction: column;
}
.popup-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 24rpx;
  border-bottom: 1px solid #f0f0f0;
}
.popup-title {
  font-size: 30rpx;
  font-weight: 600;
}
.popup-close {
  color: #999;
  font-size: 28rpx;
}
.popup-search {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 16rpx 24rpx;
}
.search-input {
  flex: 1;
  height: 64rpx;
  line-height: 64rpx;
  padding: 0 20rpx;
  box-sizing: border-box;
  font-size: 28rpx;
  background: #f5f6f7;
  border-radius: 8rpx;
}
.popup-tip {
  padding: 0 24rpx 8rpx;
}
.popup-scroll {
  max-height: 56vh;
}
.popup-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 24rpx;
  border-bottom: 1px solid #f5f5f5;
}
.spu-main {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.spu-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #333;
}
.spu-meta {
  font-size: 24rpx;
  color: #999;
}
.cu-btn.sm {
  font-size: 26rpx;
  height: 64rpx;
  line-height: 64rpx;
  padding: 0 20rpx;
  border-radius: 12rpx;
  border: none;
}
.bg-blue {
  background: #007aff;
  color: #fff;
}
</style>
