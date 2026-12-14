<template>
  <el-dialog :model-value="modelValue" title="发料明细" width="1100px" append-to-body
    @update:model-value="(v: any) => emit('update:modelValue', v)" @open="init">
    <el-alert type="warning" :closable="false" show-icon style="margin-bottom:12px"
      :title="`加工单 ${order?.orderCode || ''} 暂无发料明细：已按工单 工序BOM / 产品BOM 带出默认明细（无BOM时带出产品本身），可修改物料、数量、仓库后再${autoExecute ? '执行发料' : '保存'}。`" />
    <el-table :data="rows" size="small" border max-height="360">
      <el-table-column label="物料" min-width="200">
        <template #default="{ row }">
          <el-input v-model="row.itemName" placeholder="点击右侧选择" readonly size="small">
            <template #append>
              <el-button icon="Search" size="small" @click="pickItem(row)" />
            </template>
          </el-input>
        </template>
      </el-table-column>
      <el-table-column label="数量" width="140">
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="0" :precision="4" :controls="false"
            size="small" style="width:100%" placeholder="支持10万级数量" />
        </template>
      </el-table-column>
      <el-table-column label="单位" width="80" align="center">
        <template #default="{ row }">{{ row.unitName || row.unitOfMeasure || '-' }}</template>
      </el-table-column>
      <el-table-column label="仓库" min-width="160">
        <template #default="{ row }">
          <el-input v-model="row.warehouseName" placeholder="点击右侧选择" readonly size="small">
            <template #append>
              <el-button icon="Search" size="small" @click="pickWarehouse(row)" />
            </template>
          </el-input>
        </template>
      </el-table-column>
      <el-table-column label="批次" width="130" align="center">
        <template #default="{ row }">{{ row.batchCode || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="60" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" size="small" icon="Delete" @click="rows.splice($index, 1)" />
        </template>
      </el-table-column>
    </el-table>
    <div class="line-actions">
      <el-button type="primary" plain icon="Plus" size="small" @click="addBlankLine">添加物料</el-button>
      <el-button plain icon="Box" size="small" :disabled="!product.productId" @click="addProductLine">发产品本身</el-button>
    </div>

    <ItemSelect ref="itemSelectRef" @onSelected="onItemSelected" />
    <WarehouseSelect ref="whSelectRef" @onSelected="onWarehouseSelected" />
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取 消</el-button>
      <el-button type="primary" :loading="saving" @click="confirm">{{ autoExecute ? '保存并发料' : '保存' }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import ItemSelect from '@/components/itemSelect/single.vue'
import WarehouseSelect from '@/components/warehouseSelect/single.vue'
import { getIssueDefaults, saveIssueLines } from '@/api/mes/wm/outsource'

const props = defineProps<{ modelValue: boolean; order?: any; autoExecute?: boolean }>()
const emit = defineEmits(['update:modelValue', 'saved'])

const rows = ref<any[]>([])
const product = reactive<any>({})
const saving = ref(false)
const itemSelectRef = ref()
const whSelectRef = ref()
const currentRow = ref<any>(null)

function reset() {
  rows.value = []
  Object.keys(product).forEach(k => delete product[k])
  currentRow.value = null
}

/** 打开弹窗：已有发料明细优先回显；没有则按工单BOM带出默认明细 */
async function init() {
  reset()
  const order = props.order || {}
  if (!order.orderId) return
  let defaults: any = {}
  try {
    const r: any = await getIssueDefaults(order.orderId)
    defaults = r.data || {}
  } catch (e) {
    defaults = {}
  }
  Object.assign(product, defaults)
  const exists = order.issueLines || []
  rows.value = (exists.length ? exists : defaults.lines || []).map((l: any) => ({ ...l }))
}

function pickItem(row: any) {
  currentRow.value = row
  itemSelectRef.value?.open()
}

function pickWarehouse(row: any) {
  currentRow.value = row
  whSelectRef.value?.open()
}

function onItemSelected(item: any) {
  if (!item || !currentRow.value) return
  currentRow.value.itemId = item.itemId
  currentRow.value.itemCode = item.itemCode
  currentRow.value.itemName = item.itemName
  currentRow.value.unitOfMeasure = item.unitOfMeasure || currentRow.value.unitOfMeasure || null
  currentRow.value.unitName = item.unitName || currentRow.value.unitName || null
}

function onWarehouseSelected(row: any) {
  if (!row || !currentRow.value) return
  currentRow.value.warehouseId = row.warehouseId
  currentRow.value.warehouseCode = row.warehouseCode
  currentRow.value.warehouseName = row.warehouseName
}

function addBlankLine() {
  rows.value.push({
    itemId: null, itemCode: '', itemName: '', quantity: 0,
    unitOfMeasure: null, unitName: null, batchId: null, batchCode: null,
    warehouseId: null, warehouseCode: '', warehouseName: ''
  })
}

/** 发产品本身：产品在生产中未入库也可直接发料（后端执行发料时补记虚拟入库） */
function addProductLine() {
  if (!product.productId) return
  if (rows.value.some((l: any) => l.itemId === product.productId)) {
    ElMessage.warning('发料明细已包含产品本身')
    return
  }
  rows.value.push({
    itemId: product.productId, itemCode: product.productCode, itemName: product.productName,
    specification: product.productSpecification, quantity: Number(product.productQuantity || 0),
    unitOfMeasure: product.productUnitOfMeasure, unitName: product.productUnitName,
    batchId: null, batchCode: null, warehouseId: null, warehouseCode: '', warehouseName: ''
  })
}

async function confirm() {
  const order = props.order || {}
  if (!order.orderId) return
  if (!rows.value.length) { ElMessage.warning('请至少添加一条发料明细'); return }
  if (rows.value.some((l: any) => !l.itemId || Number(l.quantity) <= 0)) {
    ElMessage.warning('请完善发料明细：物料不能为空、数量必须大于0')
    return
  }
  if (rows.value.some((l: any) => l.warehouseId == null)) {
    ElMessage.warning('请为每条发料明细选择仓库（无库存的可选任意仓库，由系统补记出入库）')
    return
  }
  saving.value = true
  try {
    const payload = rows.value.map((l: any) => ({
      itemId: l.itemId, itemCode: l.itemCode, itemName: l.itemName,
      specification: l.specification, quantity: l.quantity,
      unitOfMeasure: l.unitOfMeasure, unitName: l.unitName,
      batchId: l.batchId, batchCode: l.batchCode,
      warehouseId: l.warehouseId, warehouseCode: l.warehouseCode, warehouseName: l.warehouseName,
      instanceId: l.instanceId, instanceCode: l.instanceCode
    }))
    await saveIssueLines(order.orderId, payload)
    ElMessage.success('发料明细已保存')
    emit('saved')
    emit('update:modelValue', false)
  } catch (e) {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.line-actions { display: flex; gap: 8px; margin-top: 8px; flex-wrap: wrap; }
</style>
