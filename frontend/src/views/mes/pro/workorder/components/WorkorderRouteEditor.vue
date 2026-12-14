<template>
  <div>
    <el-row :gutter="12" class="mb8">
      <el-col :span="8">
        <el-form-item label="产品名称" label-width="90px">
          <el-input v-model="config.productName" placeholder="默认取工单产品" :disabled="readonly" />
        </el-form-item>
      </el-col>
      <el-col :span="8">
        <el-form-item label="送货地址" label-width="90px">
          <el-input v-model="config.deliveryAddress" placeholder="送货地址" :disabled="readonly" />
        </el-form-item>
      </el-col>
      <el-col :span="8">
        <el-form-item label="下单日期" label-width="90px">
          <el-date-picker v-model="config.orderDate" type="date" value-format="YYYY-MM-DD"
            style="width:100%" :disabled="readonly" />
        </el-form-item>
      </el-col>
    </el-row>
    <el-row :gutter="12" class="mb8">
      <el-col :span="8">
        <el-form-item label="申购人" label-width="90px">
          <el-input v-model="config.purchaser" placeholder="默认当前操作人" :disabled="readonly" />
        </el-form-item>
      </el-col>
    </el-row>

    <el-row :gutter="10" class="mb8" v-if="!readonly">
      <el-col :span="1.5">
        <el-button type="success" plain icon="Plus" size="small" @click="openSelector">添加工序</el-button>
      </el-col>
      <el-col :span="18"><span class="tip">外协/采购＝厂商加工，不占厂内机台（免机台，须选供应商）；厂内工序才需机台。默认机台与负责人用于开工条件，保存后同步到该工单的工序任务</span></el-col>
    </el-row>

    <el-table :data="list" size="small" border show-summary :summary-method="summary">
      <el-table-column label="序号" width="55" align="center">
        <template #default="{ $index }">{{ $index + 1 }}</template>
      </el-table-column>
      <el-table-column label="工序" min-width="140">
        <template #default="{ row }">
          {{ row.processName }}
          <el-tag v-if="row.bizType === 'SLITTING'" type="success" size="small" class="ml4">分切</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="外协" width="70" align="center">
        <template #default="{ row }">
          <el-switch v-model="row.isOutsource" active-value="1" inactive-value="0" :disabled="readonly" size="small"
            @change="onOutsourceChange(row)" />
        </template>
      </el-table-column>
      <el-table-column label="机台要求" width="100" align="center">
        <template #default="{ row }">
          <el-select v-model="row.needWorkstation" size="small" :disabled="readonly" style="width:100%"
            @change="onNeedWorkstationChange(row)">
            <el-option label="需机台" value="1" />
            <el-option label="免机台" value="0" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="开单" width="110" align="center">
        <template #default="{ row }">
          <el-tooltip v-if="row.bizType === 'SLITTING'" content="分切工序在单据配置里生成「分切单」" placement="top">
            <el-tag type="success" size="small">分切单</el-tag>
          </el-tooltip>
          <el-select v-else v-model="row.docType" size="small" :disabled="readonly" style="width:100%"
            @change="onDocTypeChange(row)">
            <el-option label="加工" value="PROCESS" />
            <el-option label="采购" value="PURCHASE" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="供应商" width="180">
        <template #default="{ row }">
          <el-input v-model="row.vendorName" readonly
            :placeholder="row.isOutsource === '1' ? '请选择供应商（必填）' : '厂内工序无需供应商'" size="small">
            <template #append><el-button icon="Search" size="small" :disabled="readonly || row.isOutsource !== '1'" @click="pickVendor(row)" /></template>
          </el-input>
        </template>
      </el-table-column>
      <el-table-column label="默认机台" width="150">
        <template #default="{ row }">
          <el-select v-model="row.defaultWorkstationId" size="small" clearable filterable style="width:100%"
            :disabled="readonly || row.isOutsource === '1' || row.needWorkstation === '0'" placeholder="自动匹配"
            @change="onDefaultWorkstationChange(row)">
            <el-option v-for="ws in workstationOptions" :key="ws.workstationId"
              :label="ws.workstationName" :value="ws.workstationId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="默认负责人" width="150">
        <template #default="{ row }">
          <el-select v-model="row.defaultLeaderId" size="small" clearable filterable style="width:100%"
            :disabled="readonly" placeholder="未指定"
            @change="onDefaultLeaderChange(row)">
            <el-option v-for="u in leaderOptions" :key="u.userId"
              :label="u.nickName || u.userName" :value="u.userId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="送货日期" width="150">
        <template #default="{ row }">
          <el-date-picker v-model="row.expectedDate" type="date" value-format="YYYY-MM-DD" size="small"
            style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="数量" width="120">
        <template #default="{ row }">
          <el-input-number v-model="row.planQty" :min="0" :precision="4" controls-position="right"
            size="small" style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="单价" width="110">
        <template #default="{ row }">
          <el-input-number v-model="row.unitPrice" :min="0" :precision="4" controls-position="right"
            size="small" style="width:100%" :disabled="readonly" />
        </template>
      </el-table-column>
      <el-table-column label="金额" width="110" align="right">
        <template #default="{ row }">{{ money(row.planQty, row.unitPrice) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" v-if="!readonly">
        <template #default="{ $index }">
          <div class="row-ops">
            <el-button link type="primary" icon="Top" size="small" :disabled="$index === 0" @click="move($index, -1)" />
            <el-button link type="primary" icon="Bottom" size="small" :disabled="$index === list.length - 1" @click="move($index, 1)" />
            <el-button link type="danger" icon="Delete" size="small" @click="list.splice($index, 1)" />
          </div>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog title="添加工序" v-model="selectorOpen" width="600px" append-to-body>
      <el-table :data="available" highlight-current-row @row-dblclick="addRow">
        <el-table-column label="工序编码" prop="processCode" width="130" />
        <el-table-column label="工序名称" prop="processName" />
      </el-table>
      <template #footer><el-button @click="selectorOpen = false">关 闭</el-button></template>
    </el-dialog>

    <VendorSelect ref="vendorRef" @onSelected="onVendorSelected" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { listWorkstation } from '@/api/mes/md/workstation'
import { listUserOptions } from '@/api/system/user'
import VendorSelect from '@/components/vendorSelect/single.vue'

const props = defineProps<{
  modelValue: any[]
  processOptions: any[]
  config: any
  /** 工序未配负责人时的兜底：工单负责人（外协工序不带） */
  ownerLeader?: { id: number; name?: string | null; nick?: string | null } | null
  readonly?: boolean
}>()
const emit = defineEmits<{ (e: 'update:modelValue', v: any[]): void }>()

const list = computed(() => props.modelValue)
const selectorOpen = ref(false)
const vendorRef = ref()
let currentRow: any = null
const workstationOptions = ref<any[]>([])
const leaderOptions = ref<any[]>([])

onMounted(async () => {
  try {
    const [wsRes, userRes] = await Promise.all([
      listWorkstation({ pageSize: 999 } as any),
      listUserOptions({ status: '0', pageNum: 1, pageSize: 999 } as any)
    ])
    workstationOptions.value = (wsRes as any)?.rows || []
    leaderOptions.value = (userRes as any)?.rows || []
  } catch { /* 下拉加载失败不阻断开单，用户仍可保存其它字段 */ }
})

const available = computed(() => {
  const used = new Set((props.modelValue || []).map((p: any) => p.processId))
  return (props.processOptions || []).filter((p: any) => !used.has(p.processId))
})

function openSelector() { selectorOpen.value = true }

function addRow(row: any) {
  if (!row || !row.processId) return
  const outsource = row.isOutsource === '1' ? '1' : '0'
  // 未指定负责人时默认用工单负责人（外协工序也要内部负责人跟单）
  const leader = props.ownerLeader
  props.modelValue.push({
    processId: row.processId, processCode: row.processCode, processName: row.processName,
    bizType: row.bizType === 'SLITTING' ? 'SLITTING' : 'NORMAL',
    isOutsource: outsource,
    // 外协不占厂内机台 ⇒ 一律免机台；厂内工序按工序主数据的机台要求
    needWorkstation: outsource === '1' ? '0' : (row.needWorkstation || '1'),
    docType: 'PROCESS', orderNum: props.modelValue.length + 1,
    vendorId: row.vendorId || null, vendorCode: row.vendorCode || null, vendorName: row.vendorName || null,
    defaultWorkstationId: null, defaultWorkstationCode: null, defaultWorkstationName: null,
    defaultLeaderId: leader?.id || null, defaultLeaderName: leader?.name || null, defaultLeaderNick: leader?.nick || null,
    // 数量默认 0：只有用户在本版块显式填写工序数量后，按工序生成的采购/加工单才带该数量，
    // 不再默认带满工单计划量（未选物料前数量未知，由单据明细处填写）
    planQty: 0, unitPrice: 0, expectedDate: props.config?.orderDate || null
  })
  selectorOpen.value = false
}

function move(idx: number, dir: number) {
  const arr = props.modelValue
  const target = idx + dir
  if (target < 0 || target >= arr.length) return
  const [item] = arr.splice(idx, 1)
  arr.splice(target, 0, item)
  arr.forEach((p: any, i: number) => { p.orderNum = i + 1 })
}

function pickVendor(row: any) {
  if (props.readonly) return
  currentRow = row
  vendorRef.value?.open()
}

function onVendorSelected(row: any) {
  if (!row || !currentRow) return
  currentRow.vendorId = row.vendorId
  currentRow.vendorCode = row.vendorCode
  currentRow.vendorName = row.vendorName
}

// ────────────────── 外协 / 机台要求 / 开单 三者联动 ──────────────────
// 口径：厂内工序才需机台；外协（含采购外发）＝厂商加工，不占厂内机台 ⇒ 免机台 + 须选供应商。
// 反向不成立：免机台也可能是厂内无设备工序（如打包入袋），所以"免机台"不再关闭外协。

/** 清掉默认机台（免机台/外协时不允许带机台快照） */
function clearDefaultWorkstation(row: any) {
  row.defaultWorkstationId = null
  row.defaultWorkstationCode = null
  row.defaultWorkstationName = null
}

/** 开单=采购 ⇒ 必然外协；加工不推断执行方式（外协加工也走加工单） */
function onDocTypeChange(row: any) {
  if (row.docType === 'PURCHASE') {
    row.isOutsource = '1'
    row.needWorkstation = '0'
    clearDefaultWorkstation(row)
  }
}

// 打开外协：改为免机台并清掉默认机台（外协不占厂内机台）
function onOutsourceChange(row: any) {
  if (row.isOutsource === '1') {
    row.needWorkstation = '0'
    clearDefaultWorkstation(row)
    return
  }
  // 关闭外协：采购单必须外协，回落到加工单
  if (row.docType === 'PURCHASE') row.docType = 'PROCESS'
}

// 切到免机台：只清机台，不动外协；切到需机台：说明是厂内机台作业，关外协
function onNeedWorkstationChange(row: any) {
  if (row.needWorkstation === '0') {
    clearDefaultWorkstation(row)
    return
  }
  row.isOutsource = '0'
  if (row.docType === 'PURCHASE') row.docType = 'PROCESS'
}

function onDefaultWorkstationChange(row: any) {
  const ws = workstationOptions.value.find((w: any) => w.workstationId === row.defaultWorkstationId)
  row.defaultWorkstationCode = ws?.workstationCode || null
  row.defaultWorkstationName = ws?.workstationName || null
}

function onDefaultLeaderChange(row: any) {
  const user = leaderOptions.value.find((u: any) => u.userId === row.defaultLeaderId)
  row.defaultLeaderName = user?.userName || null
  row.defaultLeaderNick = user?.nickName || null
}

function money(q: any, p: any) {
  return (Number(q || 0) * Number(p || 0)).toFixed(2)
}

function summary({ columns }: any) {
  const rows = props.modelValue || []
  const total = rows.reduce((s: number, r: any) => s + Number(r.planQty || 0) * Number(r.unitPrice || 0), 0)
  const sums: string[] = []
  columns.forEach((_c: any, i: number) => {
    if (i === 0) sums[i] = '合计'
    else if (i === columns.length - 2) sums[i] = total.toFixed(2)
    else sums[i] = ''
  })
  return sums
}
</script>

<style scoped>
.tip { color: #909399; font-size: 12px; }
.ml4 { margin-left: 4px; }
.mb8 { margin-bottom: 8px; }
.row-ops { display: flex; flex-wrap: nowrap; align-items: center; justify-content: center; white-space: nowrap; }
.row-ops :deep(.el-button + .el-button) { margin-left: 0; }
:deep(.el-form-item) { margin-bottom: 8px; }
</style>
