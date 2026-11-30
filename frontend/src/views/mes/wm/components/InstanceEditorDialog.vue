<template>
  <el-dialog :model-value="modelValue" :title="dialogTitle" width="820px" append-to-body
             @update:model-value="(v: boolean) => emit('update:modelValue', v)" @open="reset">
    <el-alert type="info" :closable="false" class="mb8" :title="tipText" />
    <el-table :data="rows" size="small" border max-height="380" v-loading="loading">
      <el-table-column label="实例编号 / 供应商卷号" min-width="220">
        <template #default="scope">
          <el-input v-model="scope.row.instanceCode" size="small" placeholder="可留空，保存时自动生成" />
        </template>
      </el-table-column>
      <el-table-column v-if="isEdit" label="原始数量" width="120" align="right">
        <template #default="scope">
          <!-- 已入库的件：原始数量只增不减，仅展示；新增的件：允许填本次到货/入库数量 -->
          <el-input-number v-if="!scope.row.instanceId" v-model="scope.row.originalQuantity" :min="0" :precision="4"
                           size="small" controls-position="right" style="width:105px"
                           @change="(v: number | null) => syncQuantity(scope.row, v)" />
          <span v-else>{{ scope.row.originalQuantity ?? '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="quantityLabel" width="180" align="center">
        <template #default="scope">
          <el-input-number v-model="scope.row.instanceQuantity" :min="0" :precision="4" size="small"
                           controls-position="right" style="width:160px" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="70" align="center">
        <template #default="scope">
          <el-button link type="danger" icon="Delete" @click="rows.splice(scope.$index, 1)" />
        </template>
      </el-table-column>
    </el-table>
    <div class="inst-bar">
      <el-button plain icon="Plus" size="small" @click="addRow">添加一件</el-button>
      <span class="inst-total">{{ isEdit ? '剩余合计' : '合计' }}：<b>{{ total }}</b> {{ unitName || '' }}</span>
    </div>
    <template #footer>
      <el-button type="primary" @click="confirm">确 定</el-button>
      <el-button @click="emit('update:modelValue', false)">取 消</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'

/**
 * 逐实物实例录入（一卷纸 / 一根钢管 / 一桶油墨）：
 * 采购入库、库存新增、库存编辑共用。父组件只负责把结果挂到自己的单据/库存上。
 * mode=edit 时行内数量代表「剩余数量」（现有库存量），改 0 或删行即删除该件。
 */
const props = withDefaults(defineProps<{
  modelValue: boolean
  itemName?: string
  unitName?: string
  tip?: string
  rows?: any[]
  defaultQuantity?: number | null
  mode?: 'create' | 'edit'
  loading?: boolean
}>(), {
  itemName: '',
  unitName: '',
  tip: '',
  rows: () => [],
  defaultQuantity: null,
  mode: 'create',
  loading: false
})
const emit = defineEmits<{ 'update:modelValue': [boolean]; confirm: [any[]] }>()

const isEdit = computed(() => props.mode === 'edit')
const dialogTitle = computed(() => `${isEdit.value ? '管理实物件' : '逐件录入'} · ${props.itemName || ''}`)
const quantityLabel = computed(() => `${isEdit.value ? '剩余数量' : '本件数量'}(${props.unitName || ''})`)
const tipText = computed(() => props.tip || (isEdit.value
  ? '改各件的「剩余数量」即为该件现有库存量；改为 0 或删行＝删除这一件。「添加一件」时填原始数量即该件入库量，库存量按各件合计回写。'
  : '按实际逐件登记：一卷/一根一行，数量填该件实际重量或长度。'))

const rows = ref<any[]>([])
const total = computed(() => Number(rows.value.reduce((s: number, r: any) => s + (Number(r.instanceQuantity) || 0), 0).toFixed(4)))

function reset() {
  if (props.rows?.length) {
    rows.value = props.rows.map((r: any) => ({ ...r }))
    return
  }
  // 编辑态本就没有实物件时留空，避免凭空多出一行；新增态带一行当前总量方便拆件
  rows.value = isEdit.value ? [] : [newRow(props.defaultQuantity)]
}

function newRow(qty: number | null = null) {
  return { instanceCode: '', instanceQuantity: qty, originalQuantity: null }
}

/** 新增件的原始数量＝本次到货量，填了就把剩余数量同步成同一值（未动用过） */
function syncQuantity(row: any, v: number | null | undefined) {
  const qty = Number(v) || 0
  row.instanceQuantity = qty > 0 ? qty : row.instanceQuantity
}

function addRow() {
  rows.value.push(newRow())
}

function confirm() {
  const valid = rows.value.filter((r: any) => Number(r.instanceQuantity) > 0)
  if (!valid.length) {
    ElMessage.warning(isEdit.value
      ? '请至少保留一件；如需清零库存，请直接删除整条库存记录'
      : '请至少录入一件有效数量')
    return
  }
  // 编辑态把「改为 0 的已有件」也提交，后端据此移除对应实物；新增件原始/剩余取同一值
  const payload = isEdit.value
    ? rows.value
      .filter((r: any) => r.instanceId || Number(r.instanceQuantity) > 0)
      .map((r: any) => {
        if (r.instanceId) return r
        const qty = Number(r.instanceQuantity) || 0
        return { ...r, originalQuantity: qty, instanceQuantity: qty }
      })
    : valid
  emit('confirm', payload)
  emit('update:modelValue', false)
}
</script>

<style scoped>
.mb8 { margin-bottom: 8px; }
.inst-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}
.inst-total { font-size: 13px; color: var(--el-text-color-regular); }
</style>
