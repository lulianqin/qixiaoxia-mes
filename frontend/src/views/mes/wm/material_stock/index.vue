<template>
  <div class="app-container">
    <el-form :model="queryParams" ref="queryRef" size="small" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="物料编码" prop="itemCode">
        <el-input v-model="queryParams.itemCode" placeholder="请输入物料编码" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="物料名称" prop="itemName">
        <el-input v-model="queryParams.itemName" placeholder="请输入物料名称" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="批次号" prop="batchCode">
        <el-input v-model="queryParams.batchCode" placeholder="请输入批次号" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="客户PO号" prop="poNo">
        <el-input v-model="queryParams.poNo" placeholder="请输入客户PO号" clearable style="width:150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="系统订单号" prop="sourceOrderCode">
        <el-input v-model="queryParams.sourceOrderCode" placeholder="请输入系统订单号" clearable style="width:170px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="物料分类" prop="itemTypeId">
        <el-tree-select v-model="queryParams.itemTypeId" :data="itemTypeTree" check-strictly node-key="id"
                        :props="{ value: 'id', label: 'label', children: 'children' }"
                        placeholder="请选择分类" clearable style="width:160px" />
      </el-form-item>
      <el-form-item label="仓库" prop="warehouseId">
        <el-select v-model="queryParams.warehouseId" placeholder="请选择仓库" clearable filterable>
          <el-option v-for="w in warehouseOptions" :key="w.warehouseId" :label="w.warehouseName" :value="w.warehouseId" />
        </el-select>
      </el-form-item>
      <el-form-item label="用途" prop="usageDesc">
        <el-input v-model="queryParams.usageDesc" placeholder="订单/备货等" clearable style="width:120px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="质量状态" prop="qualityStatus">
        <el-select v-model="queryParams.qualityStatus" placeholder="请选择" clearable style="width:110px">
          <el-option label="正常" value="NORMAL" />
          <el-option label="冻结" value="HOLD" />
          <el-option label="不合格" value="REJECT" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" size="small" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" size="small" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" size="small" @click="handleAdd" v-hasPermi="['mes:wm:material_stock:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" size="small" :disabled="ids.length !== 1" @click="handleEdit" v-hasPermi="['mes:wm:material_stock:edit']">编辑</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" size="small" :disabled="ids.length === 0" @click="handleDelete" v-hasPermi="['mes:wm:material_stock:remove']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Upload" size="small" @click="importVisible = true" v-hasPermi="['mes:wm:material_stock:import']">导入</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Download" size="small" @click="handleExport" v-hasPermi="['mes:wm:material_stock:export']">导出</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="stockList" @selection-change="handleSelectionChange" stripe border>
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="物料分类" align="center" prop="itemTypeName" width="110">
        <template #default="scope">
          <el-tag size="small">{{ scope.row.itemTypeName || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="物料编码" align="center" prop="itemCode" width="130" :show-overflow-tooltip="true">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="openStockEdit(scope.row)">{{ scope.row.itemCode }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="物料名称" align="center" prop="itemName" :show-overflow-tooltip="true" min-width="150">
        <template #default="scope">
          <el-button link type="primary" size="small" class="item-name-link" @click="openStockEdit(scope.row)">
            {{ scope.row.itemName }}
          </el-button>
        </template>
      </el-table-column>
      <el-table-column label="规格型号" align="center" prop="specification" :show-overflow-tooltip="true" width="120" />
      <el-table-column label="装箱规格" align="center" prop="packageSpec" width="110">
        <template #default="scope">{{ scope.row.packageSpec || '-' }}</template>
      </el-table-column>
      <el-table-column label="库存数量" align="center" prop="quantityOnhand" width="100" sortable :show-overflow-tooltip="true" />
      <el-table-column label="可用库存" align="center" prop="quantityAvailable" width="100" sortable :show-overflow-tooltip="true" />
      <el-table-column label="锁定库存" align="center" prop="quantityLocked" width="110" sortable :show-overflow-tooltip="true">
        <template #default="scope">
          <el-button v-if="Number(scope.row.quantityLocked) > 0" link type="primary" size="small" @click="openLockDetail(scope.row)">
            {{ scope.row.quantityLocked }}
          </el-button>
          <span v-else>0</span>
        </template>
      </el-table-column>
      <el-table-column label="单位" align="center" prop="unitName" width="70" :show-overflow-tooltip="true" />
      <el-table-column :label="auxUnitLabel" align="center" width="110">
        <template #default="scope">
          <el-button v-if="Number(scope.row.quantityOnhand2) > 0" link type="primary" size="small" @click="openInstanceDetail(scope.row)">
            {{ scope.row.quantityOnhand2 }}<span v-if="scope.row.unit2Name"> {{ scope.row.unit2Name }}</span>
          </el-button>
          <span v-else>{{ scope.row.quantityOnhand2 ?? '-' }}{{ scope.row.unit2Name ? ' ' + scope.row.unit2Name : '' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="客户PO号" align="center" prop="poNo" width="110" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.poNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="系统订单号" align="center" prop="sourceOrderCode" width="130" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.sourceOrderCode || '-' }}</template>
      </el-table-column>
      <el-table-column label="物料属性" align="left" min-width="200" class-name="attr-cell">
        <template #default="scope">
          <span>{{ attrText(scope.row.itemExtAttrs, '\n') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="批次号" align="center" prop="batchCode" width="130">
        <template #default="scope">
          <el-button v-if="scope.row.batchCode" link type="primary" size="small" @click="handleBatchClick(scope.row)">
            {{ scope.row.batchCode }}
          </el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="仓库" align="center" prop="warehouseName" width="120" :show-overflow-tooltip="true" />
      <el-table-column label="库区" align="center" prop="locationName" width="100">
        <template #default="scope">{{ scope.row.locationName || '-' }}</template>
      </el-table-column>
      <el-table-column label="库位" align="center" prop="areaName" width="100">
        <template #default="scope">{{ scope.row.areaName || '-' }}</template>
      </el-table-column>
      <el-table-column label="供应商" align="center" prop="vendorName" width="120" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.vendorName || '-' }}</template>
      </el-table-column>
      <el-table-column label="用途" align="center" prop="usageDesc" width="100" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.usageDesc || '-' }}</template>
      </el-table-column>
      <el-table-column label="客户" align="center" prop="clientName" width="120" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.clientName || '-' }}</template>
      </el-table-column>
      <el-table-column label="质量状态" align="center" prop="qualityStatus" width="90">
        <template #default="scope">
          <el-tag :type="scope.row.qualityStatus === 'NORMAL' ? 'success' : scope.row.qualityStatus === 'HOLD' ? 'warning' : 'danger'" size="small">
            {{ scope.row.qualityStatus === 'NORMAL' ? '正常' : scope.row.qualityStatus === 'HOLD' ? '冻结' : '不合格' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" align="center" prop="updateTime" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.updateTime || '-' }}</span>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total>0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <StockEditDialog v-model="editVisible" :row="editRow" :warehouse-options="warehouseOptions" @success="getList" />
    <StockImportDialog v-model="importVisible" :warehouse-options="warehouseOptions" @success="getList" />

    <el-dialog v-model="lockVisible" title="锁定明细" width="900px" append-to-body>
      <el-table v-loading="lockLoading" :data="lockRows" border size="small">
        <el-table-column label="工单 / 出库单" min-width="170" :show-overflow-tooltip="true">
          <template #default="scope">
            {{ scope.row.workorderCode || scope.row.sourceDocCode || scope.row.workorderName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="领料单" prop="issueCode" width="150" :show-overflow-tooltip="true" />
        <el-table-column label="物料" prop="itemName" min-width="150" :show-overflow-tooltip="true" />
        <el-table-column label="需要" prop="demandQty" width="90" align="right" />
        <el-table-column label="已锁定" prop="reservedQty" width="90" align="right" />
        <el-table-column label="已消耗" prop="consumedQty" width="90" align="right" />
        <el-table-column label="需求日期" prop="demandDate" width="170" :show-overflow-tooltip="true" />
        <el-table-column label="状态" width="100">
          <template #default="scope">{{ statusText(scope.row.status) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!lockLoading && lockRows.length === 0" description="暂无锁定明细" :image-size="60" />
    </el-dialog>

    <!-- 实物实例下钻：一卷纸 / 一根钢管 / 一桶油墨 -->
    <el-dialog v-model="instVisible" :title="instTitle" width="1020px" append-to-body>
      <div class="inst-summary">
        <span>库存账：<b>{{ instStockQty }}</b> {{ instRow?.unitName || '' }}</span>
        <span>实例剩余合计：<b :class="{ 'inst-diff': hasInstDiff }">{{ instRemainSum }}</b> {{ instRow?.unitName || '' }}</span>
        <span v-if="instRow?.unit2Name">件数：<b>{{ instRows.length }}</b> {{ instRow.unit2Name }}</span>
        <span v-if="hasInstDiff" class="inst-diff">账实差异 {{ instDiffQty }}，请核查</span>
      </div>
      <div class="inst-toolbar">
        <el-button type="primary" plain size="small" icon="Edit" :disabled="!instRow?.materialStockId"
                   :loading="instSaving" @click="openInstEditor" v-hasPermi="['mes:wm:material_stock:edit']">
          管理实物件
        </el-button>
        <span class="inst-tip">可加件 / 改剩余数量 / 删件，库存量按各件剩余合计回写并记调整流水</span>
      </div>
      <el-table v-loading="instLoading" :data="instRows" border size="small" max-height="420">
        <el-table-column label="实例编号" prop="instanceCode" min-width="150" :show-overflow-tooltip="true" />
        <el-table-column label="供应商编号" prop="vendorInstanceNo" width="120" :show-overflow-tooltip="true">
          <template #default="scope">{{ scope.row.vendorInstanceNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="原始数量" prop="originalQuantity" width="100" align="right" />
        <el-table-column label="剩余数量" prop="remainingQuantity" width="100" align="right">
          <template #default="scope"><b>{{ scope.row.remainingQuantity }}</b></template>
        </el-table-column>
        <el-table-column label="单位" prop="quantityUom" width="70" align="center" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="scope">
            <el-tag size="small" :type="instStatusType(scope.row.status)">{{ instStatusText(scope.row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="实例属性" min-width="160">
          <template #default="scope">{{ attrText(scope.row.extAttrs) }}</template>
        </el-table-column>
        <el-table-column label="批次号" prop="batchCode" width="130" :show-overflow-tooltip="true" />
        <el-table-column label="仓库" prop="warehouseName" width="110" :show-overflow-tooltip="true" />
        <el-table-column label="最近工单" prop="lastWorkorderCode" width="130" :show-overflow-tooltip="true">
          <template #default="scope">{{ scope.row.lastWorkorderCode || '-' }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!instLoading && instRows.length === 0" description="该库存未按实物实例管理，或实物件已全部用完" :image-size="60" />
    </el-dialog>

    <InstanceEditorDialog v-model="instEditVisible" mode="edit" :item-name="instRow?.itemName || ''"
                          :unit-name="instRow?.unitName || ''" :rows="instEditRows" @confirm="saveInstances" />
  </div>
</template>

<script setup lang="ts" name="WmMaterialStock">
import { ref, reactive, toRefs, getCurrentInstance, onMounted, computed } from 'vue'
import type { WmMaterialStockQueryParams, WmMaterialStock } from '@/types/api/mes/wm/material_stock'
import type { WmWarehouse } from '@/types/api/mes/wm/warehouse'
import type { TreeSelect } from '@/types'
import { listWmMaterialStock, delWmMaterialStock, getWmMaterialStock, updateWmMaterialStock } from '@/api/mes/wm/material_stock'
import { listInstancesByStock } from '@/api/mes/wm/stock_instance'
import { listStockReservation } from '@/api/mes/wm/stockReservation'
import { listAllWmWarehouse } from '@/api/mes/wm/warehouse'
import { treeselect } from '@/api/mes/md/itemtype'
import { listAttrDef } from '@/api/mes/md/attr'
import StockEditDialog from './StockEditDialog.vue'
import StockImportDialog from './StockImportDialog.vue'
import InstanceEditorDialog from '../components/InstanceEditorDialog.vue'
import { useRouter, useRoute } from 'vue-router'

const { proxy } = getCurrentInstance() as any
const router = useRouter()
const route = useRoute()

const stockList = ref<WmMaterialStock[]>([])
const warehouseOptions = ref<WmWarehouse[]>([])
const itemTypeTree = ref<TreeSelect[]>([])
const attrMap = ref<Record<string, { attrName: string; attrUnit?: string }>>({})
const loading = ref(true)
const showSearch = ref(true)
const ids = ref<number[]>([])
const selectedRows = ref<WmMaterialStock[]>([])
const total = ref(0)
const editVisible = ref(false)
const editRow = ref<WmMaterialStock | null>(null)
const importVisible = ref(false)
const lockVisible = ref(false)
const lockLoading = ref(false)
const lockRows = ref<any[]>([])

function statusText(status?: string) {
  const map: Record<string, string> = {
    OPEN: '待预占',
    PARTIAL: '部分预占',
    RESERVED: '已预占',
    TRANSFERRED: '已转领料',
    CONSUMED: '已消耗',
    RELEASED: '已释放'
  }
  return status ? (map[status] || status) : '-'
}

function openLockDetail(row: WmMaterialStock) {  lockVisible.value = true
  lockLoading.value = true
  lockRows.value = []
  listStockReservation({ materialStockId: row.materialStockId, pageNum: 1, pageSize: 200 })
    .then((r: any) => { lockRows.value = r.rows || [] })
    .finally(() => { lockLoading.value = false })
}

// ==================== 实物实例下钻 ====================
const instVisible = ref(false)
const instLoading = ref(false)
const instRows = ref<any[]>([])
const instRow = ref<WmMaterialStock | null>(null)

/** 表头单位随物料辅助单位走：只有一种时显示「辅助数量(卷/根/桶)」 */
const auxUnitLabel = computed(() => {
  const names = Array.from(new Set(stockList.value.map((r: any) => r.unit2Name).filter(Boolean)))
  return names.length === 1 ? `辅助数量(${names[0]})` : '辅助数量'
})
const instTitle = computed(() => `${instRow.value?.itemName || ''}${instRow.value?.specification ? ' · ' + instRow.value.specification : ''} · 实物明细`)
const instStockQty = computed(() => Number(instRow.value?.quantityOnhand) || 0)
const instRemainSum = computed(() => Number(instRows.value.reduce((s, r) => s + (Number(r.remainingQuantity) || 0), 0).toFixed(4)))
const instDiffQty = computed(() => Number((instStockQty.value - instRemainSum.value).toFixed(4)))
const hasInstDiff = computed(() => Math.abs(instDiffQty.value) > 0.005)

const INST_STATUS: Record<string, { text: string; type: string }> = {
  IN_STOCK: { text: '在库', type: 'success' },
  PARTIAL: { text: '部分领用', type: 'warning' },
  CONSUMED: { text: '已用完', type: 'info' },
  RETURNED: { text: '已退回', type: 'info' },
  SCRAPPED: { text: '已报废', type: 'danger' },
  OUTSOURCED: { text: '外协中', type: 'warning' }
}
function instStatusText(s?: string) { return s ? (INST_STATUS[s]?.text || s) : '-' }
function instStatusType(s?: string) { return s ? (INST_STATUS[s]?.type || 'info') : 'info' }

function openInstanceDetail(row: WmMaterialStock) {
  instRow.value = row
  instVisible.value = true
  refreshInstanceDetail()
}

/** 拉取该库存桶下的在库件（下钻弹窗与管理实物件保存后共用） */
function refreshInstanceDetail() {
  const stockId = instRow.value?.materialStockId
  if (!stockId) { instRows.value = []; return Promise.resolve() }
  instLoading.value = true
  return listInstancesByStock(stockId)
    .then((r: any) => { instRows.value = r.data || [] })
    .catch(() => { instRows.value = [] })
    .finally(() => { instLoading.value = false })
}

// ==================== 实物件快捷管理（下钻弹窗内直接加件/改件/删件） ====================
const instEditVisible = ref(false)
const instSaving = ref(false)

/** 交给逐件编辑弹窗的行：数量取剩余量（前端字段名统一为 instanceQuantity） */
const instEditRows = computed(() => instRows.value.map((r: any) => ({
  instanceId: r.instanceId,
  instanceCode: r.instanceCode,
  instanceQuantity: Number(r.remainingQuantity) || 0,
  originalQuantity: Number(r.originalQuantity) || 0
})))

function openInstEditor() {
  if (!instRow.value?.materialStockId) return
  instEditVisible.value = true
}

/** 保存实物件：后端按「各件剩余合计」校正库存桶并记 ADJUST 流水 */
async function saveInstances(list: any[]) {
  const stockId = instRow.value?.materialStockId
  if (!stockId) return
  instSaving.value = true
  try {
    await updateWmMaterialStock({
      materialStockId: stockId,
      instances: list.map((r: any) => ({
        instanceId: r.instanceId,
        instanceCode: r.instanceCode || undefined,
        originalQuantity: Number(r.originalQuantity) || Number(r.instanceQuantity) || 0,
        remainingQuantity: Number(r.instanceQuantity) || 0
      }))
    } as any)
    proxy.$modal.msgSuccess('实物件已更新')
    // 库存账（数量/件数）由后端回写，重新取一次保证台账口径一致
    const fresh: any = await getWmMaterialStock(stockId)
    if (fresh?.data) instRow.value = { ...instRow.value, ...fresh.data }
    await refreshInstanceDetail()
    getList()
  } catch {
    // 错误提示由 request 拦截器统一处理
  } finally {
    instSaving.value = false
  }
}

const data = reactive({
  queryParams: { pageNum: 1, pageSize: 10 } as WmMaterialStockQueryParams
})
const { queryParams } = toRefs(data)

function getList() {
  loading.value = true
  listWmMaterialStock(queryParams.value).then(r => { stockList.value = r.rows; total.value = r.total; loading.value = false })
}
function loadWarehouseOptions() {
  listAllWmWarehouse().then((r: any) => {
    warehouseOptions.value = r?.data || r?.rows || []
  }).catch(() => {})
}
function handleQuery() { queryParams.value.pageNum = 1; getList() }
function resetQuery() { proxy.resetForm('queryRef'); handleQuery() }
function handleSelectionChange(s: any[]) { ids.value = s.map(i => i.materialStockId); selectedRows.value = s }
function handleAdd() { editRow.value = null; editVisible.value = true }
function handleEdit() {
  if (ids.value.length !== 1) return
  editRow.value = selectedRows.value[0]
  editVisible.value = true
}
/** 点物料编码/名称直接进该行库存的编辑（不必先勾选） */
function openStockEdit(row: WmMaterialStock) {
  editRow.value = row
  editVisible.value = true
}
function handleDelete() {
  proxy.$modal.confirm('确认删除选中的 ' + ids.value.length + ' 条库存记录？删除会写入库存流水。').then(() => {
    return delWmMaterialStock(ids.value)
  }).then(() => { getList(); proxy.$modal.msgSuccess('删除成功') }).catch(() => {})
}
/** 物料属性展示：中文名+单位:值（属性来自物料档案）；sep 控制分隔方式，表格列用换行逐条展示 */
function attrText(attrs?: Record<string, any>, sep = ' / ') {
  if (!attrs) return '-'
  const parts = Object.keys(attrs)
    .filter(k => attrs[k] !== null && attrs[k] !== undefined && attrs[k] !== '')
    .map(k => {
      const def = attrMap.value[k]
      const name = def?.attrName || k
      const unit = def?.attrUnit ? def.attrUnit : ''
      return `${name}:${attrs[k]}${unit}`
    })
  return parts.length ? parts.join(sep) : '-'
}
function loadAttrMap() {
  listAttrDef({ enableFlag: '1' } as any).then((res: any) => {
    const map: Record<string, { attrName: string; attrUnit?: string }> = {}
    for (const a of (res.rows || [])) {
      map[a.attrCode] = { attrName: a.attrName, attrUnit: a.attrUnit }
    }
    attrMap.value = map
  }).catch(() => {})
}
function handleExport() { proxy.download('/mes/wm/material_stock/export', { ...queryParams.value }, `stock_${Date.now()}.xlsx`) }
function handleBatchClick(row: WmMaterialStock) {
  if (row.batchId && row.batchId > 0) {
    router.push({ path: '/mes/wm/batch', query: { batchId: row.batchId } })
  }
}

/** 占用库存 = 现有量 - 可用量（已预占未出库的部分） */
function occupied(row: WmMaterialStock): number {
  const onhand = Number(row.quantityOnhand) || 0
  const avail = Number(row.quantityAvailable) || 0
  return Math.max(0, onhand - avail)
}

onMounted(() => {
  loadWarehouseOptions()
  loadAttrMap()
  treeselect().then(r => { itemTypeTree.value = r.data || [] }).catch(() => {})
  // 从「实物实例」页跳转过来：直接打开新增（逐件录入），并清掉 query 避免刷新重复弹窗
  if (route.query.add === '1') {
    handleAdd()
    router.replace({ path: route.path })
  }
})
getList()
</script>

<style lang="scss" scoped>
/* 物料属性列：允许换行，逐条完整展示（全局样式对普通单元格做了 nowrap 截断） */
:deep(.attr-cell .cell) {
  white-space: pre-wrap !important;
  word-break: break-word;
  overflow: visible;
  text-overflow: clip;
  line-height: 1.4;
  padding-top: 4px;
  padding-bottom: 4px;
}
.occu-pending {
  color: #e6a23c;
  font-weight: 600;
}
.inst-summary {
  display: flex;
  gap: 18px;
  align-items: center;
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
.inst-diff {
  color: var(--el-color-danger);
  font-weight: 600;
}
.inst-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.inst-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
/* 物料名称用链接按钮展示，保持单行省略不撑高行 */
.item-name-link {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
