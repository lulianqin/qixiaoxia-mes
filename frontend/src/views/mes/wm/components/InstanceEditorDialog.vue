<template>
  <el-dialog :model-value="modelValue" :title="`逐件录入 · ${itemName || ''}`" width="780px" append-to-body
             @update:model-value="(v: boolean) => emit('update:modelValue', v)" @open="reset">
    <el-alert type="info" :closable="false" class="mb8" :title="tip" />
    <el-table :data="rows" size="small" border max-height="380">
      <el-table-column label="实例编号 / 供应商卷号" min-width="220">
        <template #default="scope">
          <el-input v-model="scope.row.instanceCode" size="small" placeholder="可留空，保存时自动生成" />
        </template>
      </el-table-column>
      <el-table-column :label="`本件数量(${unitName || ''})`" width="180" align="center">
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
      <span class="inst-total">合计：<b>{{ total }}</b> {{ unitName || '' }}</span>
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
 * 采购入库、库存新增共用。父组件只负责把结果挂到自己的单据/库存上。
 */
const props = withDefaults(defineProps<{
  modelValue: boolean
  itemName?: string
  unitName?: string
  tip?: string
  rows?: any[]
  defaultQuantity?: number | null
}>(), {
  itemName: '',
  unitName: '',
  tip: '按实际逐件登记：一卷/一根一行，数量填该件实际重量或长度。',
  rows: () => [],
  defaultQuantity: null
})
const emit = defineEmits<{ 'update:modelValue': [boolean]; confirm: [any[]] }>()

const rows = ref<any[]>([])
const total = computed(() => Number(rows.value.reduce((s: number, r: any) => s + (Number(r.instanceQuantity) || 0), 0).toFixed(4)))

function reset() {
  rows.value = props.rows?.length
    ? props.rows.map((r: any) => ({ ...r }))
    : [newRow(props.defaultQuantity)]
}

function newRow(qty: number | null = null) {
  return { instanceCode: '', instanceQuantity: qty }
}

function addRow() {
  rows.value.push(newRow())
}

function confirm() {
  const valid = rows.value.filter((r: any) => Number(r.instanceQuantity) > 0)
  if (!valid.length) {
    ElMessage.warning('请至少录入一件有效数量')
    return
  }
  emit('confirm', valid)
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
