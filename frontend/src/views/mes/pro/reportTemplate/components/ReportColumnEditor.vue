<template>
  <div class="column-editor">
    <div style="margin-bottom: 8px">
      <el-button type="primary" size="small" icon="Plus" @click="handleAdd">新增列</el-button>
      <span class="tip">内置字段直接选择；扩展属性列填写报工参数模板中的参数名称（如：收袋工/件数/工时），新增参数会自动追加到报表</span>
    </div>
    <el-table :data="columns" border size="small" max-height="380">
      <el-table-column label="类型" width="130" align="center">
        <template #default="scope">
          <el-select v-model="scope.row.columnType" size="small" style="width: 100%" @change="onTypeChange(scope.row)">
            <el-option label="内置字段" value="FIELD" />
            <el-option label="扩展属性" value="EXT" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="字段/参数" min-width="180">
        <template #default="scope">
          <el-select v-if="scope.row.columnType === 'FIELD'" v-model="scope.row.columnKey" size="small" filterable style="width: 100%" @change="onFieldChange(scope.row)">
            <el-option v-for="f in fieldOptions" :key="f.key" :label="f.label + ' (' + f.key + ')'" :value="f.key" />
          </el-select>
          <el-input v-else v-model="scope.row.extParamName" size="small" placeholder="参数名称，如：收袋工" />
        </template>
      </el-table-column>
      <el-table-column label="列标题" width="130">
        <template #default="scope">
          <el-input v-model="scope.row.columnLabel" size="small" placeholder="显示名称" />
        </template>
      </el-table-column>
      <el-table-column label="汇总" width="110" align="center">
        <template #default="scope">
          <el-select v-model="scope.row.summaryType" size="small" style="width: 100%">
            <el-option label="不汇总" value="NONE" />
            <el-option label="求和" value="SUM" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="对齐" width="90" align="center">
        <template #default="scope">
          <el-select v-model="scope.row.align" size="small" style="width: 100%">
            <el-option label="居中" value="center" />
            <el-option label="左" value="left" />
            <el-option label="右" value="right" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="宽度" width="100" align="center">
        <template #default="scope">
          <el-input-number v-model="scope.row.width" :min="60" :max="600" :controls="false" size="small" style="width: 100%" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" class-name="small-padding fixed-width">
        <template #default="scope">
          <div class="col-ops-inner">
            <el-button link type="primary" size="small" :disabled="scope.$index === 0" @click="move(scope.$index, -1)">上移</el-button>
            <el-button link type="primary" size="small" :disabled="scope.$index === columns.length - 1" @click="move(scope.$index, 1)">下移</el-button>
            <el-button link type="danger" size="small" @click="remove(scope.$index)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="columns.length === 0" description="暂未配置列，请点击「新增列」" :image-size="60" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ reportType?: string }>()
const columns = defineModel<any[]>({ required: true })

const FIELD_OPTIONS: Record<string, { key: string; label: string }[]> = {
  PRINT_DAILY: [
    { key: 'statDate', label: '日期' },
    { key: 'shiftName', label: '班次' },
    { key: 'teamMembers', label: '班组人员' },
    { key: 'workstationName', label: '机台号' },
    { key: 'orderCode', label: '订单号' },
    { key: 'orderName', label: '订单名称' },
    { key: 'productSize', label: '订单尺寸' },
    { key: 'paperGram', label: '克重' },
    { key: 'paperType', label: '纸张' },
    { key: 'paperWidth', label: '门幅' },
    { key: 'cutLength', label: '切段长度' },
    { key: 'quantityInput', label: '上机数量kg' },
    { key: 'quantityReturn', label: '退料数量kg' },
    { key: 'theoreticalMeters', label: '应有下机米数' },
    { key: 'actualMeters', label: '实际下机米数' },
    { key: 'personalTotal', label: '个人合计' },
    { key: 'theoreticalBags', label: '应有纸袋数' },
    { key: 'lossRate', label: '损耗%' },
    { key: 'lossKg', label: '损耗kg' },
    { key: 'remark', label: '备注' },
  ],
  BAG_DAILY: [
    { key: 'statDate', label: '日期' },
    { key: 'shiftName', label: '班次' },
    { key: 'teamMembers', label: '机组人员' },
    { key: 'bagReceiver', label: '收袋工' },
    { key: 'workstationName', label: '机台号' },
    { key: 'orderCode', label: '订单号' },
    { key: 'orderName', label: '产品名称' },
    { key: 'productSize', label: '产品规格' },
    { key: 'orderQty', label: '订单数量' },
    { key: 'paperGram', label: '克重' },
    { key: 'paperWidth', label: '长' },
    { key: 'cutLength', label: '宽' },
    { key: 'quantityInput', label: '上机重量kg' },
    { key: 'inputMeters', label: '上机米数' },
    { key: 'theoreticalQty', label: '理论数量' },
    { key: 'actualQty', label: '下机数量' },
    { key: 'dayTotal', label: '一天合计' },
    { key: 'overQty', label: '超产' },
    { key: 'remark', label: '备注' },
  ],
  ORDER_SUMMARY: [
    { key: 'orderCode', label: '订单号' },
    { key: 'orderName', label: '订单名称' },
    { key: 'orderQty', label: '订单数量' },
    { key: 'printMeters', label: '印刷下机米数' },
    { key: 'printInputTons', label: '卷筒上机重量(吨)' },
    { key: 'theoreticalBags', label: '印刷下机应有纸袋数量' },
    { key: 'bagLossRate', label: '制袋损耗比例%' },
    { key: 'expectedQty', label: '预计下机数量' },
    { key: 'actualBagQty', label: '制袋实际下机数量' },
    { key: 'overLossQty', label: '超损纸袋个数' },
    { key: 'actualInboundQty', label: '实际入库数量' },
    { key: 'completeFlag', label: '是否完结' },
    { key: 'inboundDiff', label: '入库数制袋数差额' },
    { key: 'flowSheet', label: '流转单' },
  ],
}

const fieldOptions = computed(() => FIELD_OPTIONS[props.reportType || 'PRINT_DAILY'] || FIELD_OPTIONS.PRINT_DAILY)

function handleAdd() {
  const first = fieldOptions.value[0]
  columns.value.push({
    columnKey: first.key,
    columnLabel: first.label,
    columnType: 'FIELD',
    extParamName: null,
    summaryType: 'NONE',
    align: 'center',
    width: 120,
  })
}

function remove(index: number) {
  columns.value.splice(index, 1)
}

function move(index: number, offset: number) {
  const target = index + offset
  if (target < 0 || target >= columns.value.length) return
  const item = columns.value.splice(index, 1)[0]
  columns.value.splice(target, 0, item)
}

function onTypeChange(row: any) {
  if (row.columnType === 'EXT') {
    row.columnKey = ''
    row.summaryType = 'NONE'
  } else {
    row.extParamName = null
    const first = fieldOptions.value[0]
    if (!row.columnKey) {
      row.columnKey = first.key
      row.columnLabel = first.label
    }
  }
}

function onFieldChange(row: any) {
  const field = fieldOptions.value.find((f) => f.key === row.columnKey)
  if (field) row.columnLabel = field.label
}
</script>

<style scoped>
.column-editor .tip {
  color: #909399;
  font-size: 12px;
  margin-left: 8px;
}
/* 覆盖全局 .el-button--small 的 0 15px !important，操作列按钮强制一行 */
.col-ops-inner {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
}
.col-ops-inner :deep(.el-button) {
  padding: 0 2px !important;
  height: 22px;
  min-height: 22px;
  margin: 0 1px;
  font-size: 12px;
}
.col-ops-inner :deep(.el-button + .el-button) {
  margin-left: 1px;
}
</style>
