<template>
  <div class="app-container">
    <!-- 搜索 -->
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="分类名称" prop="itemTypeName">
        <el-input v-model="queryParams.itemTypeName" placeholder="请输入分类名称" clearable style="width:200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="是否启用" prop="enableFlag">
        <el-select v-model="queryParams.enableFlag" placeholder="选择" clearable style="width:200px">
          <el-option label="是" value="1" /><el-option label="否" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="info" plain icon="Sort" @click="toggleExpandAll">展开/折叠</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- 树形表格 -->
    <el-table
      v-if="refreshTable"
      v-loading="loading"
      :data="itemTypeList"
      row-key="itemTypeId"
      :default-expand-all="isExpandAll"
      :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
    >
      <el-table-column prop="itemTypeName" label="分类" width="260" :show-overflow-tooltip="true" />
      <el-table-column prop="orderNum" label="排序" width="100" align="center" :show-overflow-tooltip="true" />
      <el-table-column prop="itemOrProduct" label="物料/产品" min-width="120" align="center" :show-overflow-tooltip="true">
        <template #default="scope">
          <dict-tag :options="mes_item_type" :value="scope.row.itemOrProduct" />
        </template>
      </el-table-column>
      <el-table-column label="实例模式" align="center" width="120">
        <template #default="scope">
          <el-tag size="small" :type="instTagType(scope.row.instanceFlag)">{{ instLabel(scope.row.instanceFlag) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="默认单位" min-width="160" align="center">
        <template #default="scope">
          <span>{{ unitDefaultsText(scope.row) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.createTime }}</span>
        </template>
      </el-table-column>
      <el-table-column label="启用" align="center" width="70">
        <template #default="scope">
          <el-switch v-model="scope.row.enableFlag" active-value="1" inactive-value="0" @change="handleEnableChange(scope.row)" />
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" align="center" width="320" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mes:md:itemtype:edit']">修改</el-button>
          <el-button v-if="scope.row.parentTypeId" link type="primary" icon="Plus" @click="handleAdd(scope.row)" v-hasPermi="['mes:md:itemtype:add']">新增</el-button>
          <el-button link type="primary" icon="Setting" @click="handleAttrBind(scope.row)" v-hasPermi="['mes:md:itemtype:attr']">扩展属性</el-button>
          <el-button v-if="scope.row.parentTypeId" link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mes:md:itemtype:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 对话框 -->
    <el-dialog :title="title" v-model="open" width="760px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item v-if="form.parentTypeId !== 0" label="父分类" prop="parentTypeId">
          <el-tree-select v-model="form.parentTypeId" :data="itemTypeTree" check-strictly
            :props="{ value: 'id', label: 'label', children: 'children' }"
            placeholder="请选择上级分类" disabled style="width:100%" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="分类编码" prop="itemTypeCode">
              <el-input v-model="form.itemTypeCode" placeholder="请输入分类编码" :disabled="optType === 'edit' || optType === 'view'" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分类名称" prop="itemTypeName">
              <el-input v-model="form.itemTypeName" placeholder="请输入分类名称" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="排序" prop="orderNum">
              <el-input-number v-model="form.orderNum" :min="0" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料/产品">
              <span style="color:#409eff;font-weight:500">{{ itemOrProductLabel }}</span>
              <span style="color:#999;font-size:12px;margin-left:8px">（继承自父分类）</span>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="启用状态">
              <el-radio-group v-model="form.enableFlag">
                <el-radio value="1">是</el-radio>
                <el-radio value="0">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="实例模式">
              <el-select v-model="form.instanceFlag" style="width:100%">
                <el-option label="不建实例" value="0" />
                <el-option label="强制逐件" value="1" />
                <el-option label="自动单实例" value="2" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-if="optType === 'edit'">
          <el-col :span="24">
            <el-form-item label="批量更新">
              <el-checkbox v-model="form.updateItemsInstance">
                同时把该分类（含子分类）下已有物料的实物件管理改为「{{ instLabel(form.instanceFlag) }}」
              </el-checkbox>
            </el-form-item>
          </el-col>
        </el-row>
        <div class="inst-hint">默认单位与实例模式默认只在新建物料时带出；勾选「批量更新」后，实例模式会批量写入该分类及子分类下的已有物料。单位仍只影响新建物料，留空会继承父级直至顶级分类。</div>
        <el-divider content-position="left">建档默认单位</el-divider>
        <el-row>
          <el-col :span="12">
            <el-form-item label="默认主单位">
              <el-select v-model="form.defaultUnitOfMeasure" placeholder="留空则继承上级" clearable filterable
                         style="width:100%" @change="onDefaultUnitChange">
                <el-option v-for="u in unitOptions" :key="u.unitCode" :label="u.unitName + ' (' + u.unitCode + ')'" :value="u.unitCode" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认辅助单位">
              <el-select v-model="form.defaultUnit2" placeholder="留空则继承上级" clearable filterable
                         style="width:100%" @change="onDefaultUnit2Change">
                <el-option v-for="u in unitOptions" :key="u.unitCode" :label="u.unitName + ' (' + u.unitCode + ')'" :value="u.unitCode" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="默认换算率">
              <el-input-number v-model="form.defaultConversionRate" :precision="4" :min="0" :step="1"
                               :value-on-clear="CLEAR_RATE" controls-position="right" style="width:100%"
                               placeholder="1主单位=多少辅单位" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <div class="unit-tip">换算率留空同样继承上级；只在设置了辅助单位时生效。</div>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 扩展属性配置对话框 -->
    <el-dialog :title="'扩展属性配置 - ' + (attrBindRow?.itemTypeName || '')" v-model="attrBindOpen" width="1100px" append-to-body>
      <el-alert type="info" :closable="false" style="margin-bottom: 12px">
        为本分类勾选需要填写的扩展属性。父分类已绑定的属性子类会自动继承，通常只需在大类配置。
        「移除」只解除本类关联（属性仍留在全局字典）；「删除」会把属性从全局字典彻底删除。
      </el-alert>
      <el-table :data="attrBindList" v-loading="attrBindLoading" border size="small">
        <el-table-column label="属性编码" prop="attrCode" width="160"  :show-overflow-tooltip="true" />
        <el-table-column label="属性名称" prop="attrName" width="140"  :show-overflow-tooltip="true" />
        <el-table-column label="属性域" width="90" align="center">
          <template #default="scope">
            <el-tag size="small" :type="scopeTagType(scope.row.attrScope)">
              {{ scopeLabel(scope.row.attrScope) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="控件" width="100" align="center"  :show-overflow-tooltip="true">
          <template #default="scope">{{ widgetLabel(scope.row.widgetType || scope.row.attrType) }}</template>
        </el-table-column>
        <el-table-column label="必填" width="70" align="center">
          <template #default="scope">
            <el-checkbox v-model="scope.row.checked" true-value="1" false-value="0" :disabled="scope.row.inheritFromParent" />
          </template>
        </el-table-column>
        <el-table-column label="SKU规格" width="85" align="center">
          <template #default="scope">
            <el-checkbox v-model="scope.row.skuDimension" true-value="1" false-value="0"
                         :disabled="scope.row.inheritFromParent" />
          </template>
        </el-table-column>
        <el-table-column label="启用" width="70" align="center">
          <template #default="scope">
            <el-checkbox v-model="scope.row.enableFlag" true-value="1" false-value="0" :disabled="scope.row.inheritFromParent" />
          </template>
        </el-table-column>
        <el-table-column label="来源" width="90" align="center">
          <template #default="scope">
            <el-tag v-if="scope.row.inheritFromParent" type="warning" size="small">继承</el-tag>
            <el-tag v-else type="success" size="small">本类</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" align="center" class-name="attr-op-cell">
          <template #default="scope">
            <template v-if="!scope.row.inheritFromParent">
              <el-button v-if="isSelectWidget(scope.row)" link type="primary" size="small"
                         @click="openSpecOptions(scope.row)">选项</el-button>
              <el-button link type="primary" size="small" @click="removeAttrFromBind(scope.$index)">移除</el-button>
              <el-button link type="danger" size="small" @click="confirmDeleteAttr(scope.row)">删除</el-button>
            </template>
            <span v-else style="color:#bbb;font-size:12px" title="继承自父分类，请在父分类上操作">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top:12px">
        <span style="font-size:13px;color:#606266">添加已有属性：</span>
        <el-select v-model="addAttrId" placeholder="选择后自动加入列表（记得点保存）" size="small"
          style="width:420px" filterable @change="addAttrToBind">
          <el-option v-for="a in attrDefOptions" :key="a.attrId" :value="a.attrId"
            :label="`${a.attrName}(${a.attrCode})`">
            <div class="attr-opt">
              <span class="attr-opt-name">{{ a.attrName }}（{{ a.attrCode }}）</span>
              <el-tag size="small" :type="scopeTagType(a.attrScope)" class="ml6">
                {{ scopeLabelFull(a.attrScope) }}
              </el-tag>
            </div>
          </el-option>
        </el-select>
        <el-button type="success" plain size="small" style="margin-left:16px" @click="toggleNewAttrForm">{{ newAttrOpen ? '收起新建' : '+ 新建属性' }}</el-button>
        <el-button type="warning" plain size="small" style="margin-left:8px" @click="openAttrDict">属性字典管理</el-button>
      </div>

      <!-- 新建属性内联表单 -->
      <el-card v-if="newAttrOpen" shadow="never" style="margin-top:12px">
        <template #header><span style="font-weight:600">新建属性（提交后自动绑定到当前分类）</span></template>
        <el-form :model="newAttrForm" label-width="90px" size="small">
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="属性编码" required>
                <el-input v-model="newAttrForm.attrCode" placeholder="大写+下划线，如 PRESSURE" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="属性名称" required>
                <el-input v-model="newAttrForm.attrName" placeholder="如 抗压强度" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="属性域">
                <el-select v-model="newAttrForm.attrScope" style="width:100%">
                  <el-option label="产品属性" value="PRODUCT" />
                  <el-option label="生产/流转属性" value="PRODUCTION" />
                  <el-option label="单据属性（采购单/加工单）" value="DOC" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="控件类型">
                <el-select v-model="newAttrForm.widgetType" style="width:100%">
                  <el-option v-for="w in widgetOptions" :key="w.value" :label="w.label" :value="w.value" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="单位"><el-input v-model="newAttrForm.attrUnit" placeholder="如 MPa" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="必填"><el-switch v-model="newAttrForm.required" /></el-form-item>
            </el-col>
          </el-row>
          <el-form-item v-if="newAttrForm.widgetType === 'SELECT' || newAttrForm.widgetType === 'MULTI_SELECT'" label="下拉选项">
            <el-input v-model="newAttrForm.optionsInput" type="textarea" :rows="2" placeholder="逗号分隔，如 优,良,差" />
          </el-form-item>
          <div style="text-align:right">
            <el-button size="small" @click="toggleNewAttrForm">取消</el-button>
            <el-button type="primary" size="small" :loading="newAttrSubmitting" @click="submitNewAttr">创建并绑定</el-button>
          </div>
        </el-form>
      </el-card>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="saveAttrBindForm">保 存</el-button>
          <el-button @click="attrBindOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 规格选项维护：每行一个值，支持从 Excel 直接粘贴 -->
    <el-dialog :title="'规格选项 - ' + (specOptionRow?.attrName || '')" v-model="specOptionOpen"
               width="560px" append-to-body>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
                title="每行一个选项，支持从 Excel 直接粘贴。保存后只维护选项字典，不会生成任何物料；SKU 在实际使用该组合时才创建。" />
      <el-input v-model="specOptionText" type="textarea" :rows="16"
                placeholder="每行一个值，如：&#10;925&#10;1200&#10;1400" />
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="specOptionSaving" @click="saveSpecOptionForm">保 存</el-button>
          <el-button @click="specOptionOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 全局属性字典管理（彻底删除属性定义） -->
    <el-dialog title="属性字典管理" v-model="attrDictOpen" width="820px" append-to-body>
      <el-alert type="warning" :closable="false" style="margin-bottom: 12px">
        这里列出全部全局扩展属性。「删除」会把属性从字典中彻底移除，并同时解除所有分类、工序模板的绑定，不可恢复；
        历史单据里已填写的值仍保留在数据中，但不再展示。
      </el-alert>
      <el-input v-model="attrDictKeyword" placeholder="按编码/名称筛选" clearable size="small" style="width: 260px; margin-bottom: 10px" />
      <el-table :data="filteredAttrDictList" v-loading="attrDictLoading" border size="small" max-height="420">
        <el-table-column label="属性编码" prop="attrCode" width="150" :show-overflow-tooltip="true" />
        <el-table-column label="属性名称" prop="attrName" width="150" :show-overflow-tooltip="true" />
        <el-table-column label="属性域" width="90" align="center">
          <template #default="scope">
            <el-tag size="small" :type="scopeTagType(scope.row.attrScope)">{{ scopeLabel(scope.row.attrScope) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="控件" width="100" align="center" :show-overflow-tooltip="true">
          <template #default="scope">{{ widgetLabel(scope.row.widgetType || scope.row.attrType) }}</template>
        </el-table-column>
        <el-table-column label="单位" prop="attrUnit" width="80" align="center" />
        <el-table-column label="状态" width="80" align="center">
          <template #default="scope">
            <el-tag size="small" :type="scope.row.enableFlag === '1' ? 'success' : 'info'">
              {{ scope.row.enableFlag === '1' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="scope">
            <el-button link type="danger" size="small" @click="confirmDeleteAttr(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="attrDictOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts" name="Itemtype">
import { ref, reactive, toRefs, computed } from 'vue'
import { getCurrentInstance } from 'vue'
import type { MdItemType, ItemTypeQueryParams } from '@/types/api/mes/md/itemtype'
import type { TreeSelect } from '@/types/api/common'
import type { MdAttrDef, MdItemTypeAttr } from '@/types/api/mes/md/attr'
import { listItemtype, treeselect, listExcludeChild, getItemtype, delItemtype, addItemtype, updateItemtype } from '@/api/mes/md/itemtype'
import { listAllUnitmeasure } from '@/api/mes/md/unitmeasure'
import { listAttrDef, getAttrBind, saveAttrBind, getEffAttrSchema, createAttrAndBind, delAttrDef, getAttrUsage, listSpecOptions, saveSpecOptions } from '@/api/mes/md/attr'
import { handleTree } from '@/utils/ruoyi'

const { proxy } = getCurrentInstance() as any
const { sys_yes_no } = useDict('sys_yes_no')
const { mes_item_type } = useDict('mes_item_type')

const itemOrProductLabel = computed(() => {
  const found = mes_item_type.value?.find((d: any) => d.value === (form.value.itemOrProduct || ''))
  return found?.label || '—'
})

/** 实例模式：0-不建实例 1-强制逐件 2-自动单实例 */
const INST_OPTIONS = [
  { value: '0', label: '不建实例', type: 'info' },
  { value: '1', label: '强制逐件', type: 'warning' },
  { value: '2', label: '自动单实例', type: 'success' }
]
function instLabel(v?: string) {
  return INST_OPTIONS.find(o => o.value === (v || '0'))?.label || '不建实例'
}
function instTagType(v?: string) {
  return (INST_OPTIONS.find(o => o.value === (v || '0'))?.type || 'info') as any
}

/** 分类默认单位：留空表示继承上级，显示「继承上级 / 未设置」 */
function unitDefaultsText(row: MdItemType) {
  const main = row.defaultUnitName || row.defaultUnitOfMeasure
  const aux = row.defaultUnit2Name || row.defaultUnit2
  if (!main && !aux) return '继承上级 / 未设置'
  return [main, aux].filter(Boolean).join(' / ')
}

const unitOptions = ref<any[]>([])
/** el-input-number 清空后写 undefined，让后端把该列更新为 NULL（=恢复继承） */
const CLEAR_RATE: any = undefined

function loadUnitOptions() {
  if (unitOptions.value.length) return
  listAllUnitmeasure().then(r => { unitOptions.value = r.data || [] })
}

function onDefaultUnitChange(code?: string) {
  form.value.defaultUnitName = unitOptions.value.find(u => u.unitCode === code)?.unitName || ''
}
function onDefaultUnit2Change(code?: string) {
  form.value.defaultUnit2Name = unitOptions.value.find(u => u.unitCode === code)?.unitName || ''
}

const loading = ref(true)
const showSearch = ref(true)
const itemTypeList = ref<MdItemType[]>([])
const itemTypeTree = ref<TreeSelect[]>([])
const open = ref(false)
const title = ref('')
const isExpandAll = ref(true)
const refreshTable = ref(true)
const optType = ref<string | undefined>(undefined)

const data = reactive({
  form: {} as MdItemType,
  queryParams: { itemTypeName: undefined, enableFlag: undefined } as ItemTypeQueryParams,
  rules: {
    parentTypeId: [{ required: true, message: '父分类不能为空', trigger: 'blur' }],
    itemTypeCode: [{ required: true, message: '分类编码不能为空', trigger: 'blur' }],
    itemTypeName: [{ required: true, message: '分类名称不能为空', trigger: 'blur' }],
    orderNum: [{ required: true, message: '排序不能为空', trigger: 'blur' }]
  }
})
const { queryParams, form, rules } = toRefs(data)

/** 查询列表 — 转成树结构 */
function getList() {
  loading.value = true
  listItemtype(queryParams.value).then(response => {
    itemTypeList.value = handleTree(response.data || [], 'itemTypeId', 'parentTypeId')
    loading.value = false
  })
}

/** 展开/折叠 */
function toggleExpandAll() {
  refreshTable.value = false
  isExpandAll.value = !isExpandAll.value
  proxy.$nextTick(() => { refreshTable.value = true })
}

function cancel() { open.value = false; reset() }

function reset() {
  optType.value = undefined
  form.value = {
    itemTypeId: undefined, parentTypeId: undefined, itemTypeCode: '',
    itemTypeName: undefined, orderNum: 1, itemOrProduct: '', enableFlag: '1', instanceFlag: '0',
    defaultUnitOfMeasure: '', defaultUnitName: '', defaultUnit2: '', defaultUnit2Name: '',
    defaultConversionRate: undefined, updateItemsInstance: false
  }
  proxy.resetForm('formRef')
}
// enableFlag 默认值 '1' 已正确，MES 表统一使用 1/0

function handleQuery() { getList() }
function resetQuery() { proxy.resetForm('queryRef'); handleQuery() }

/** 新增 — 父行自动填入 parentTypeId，itemOrProduct 从父分类继承 */
function handleAdd(row?: MdItemType) {
  reset()
  loadUnitOptions()
  optType.value = 'add'
  if (row) {
    form.value.parentTypeId = row.itemTypeId
    form.value.itemOrProduct = row.itemOrProduct
  }
  open.value = true
  title.value = '添加分类'
  treeselect().then(r => { itemTypeTree.value = r.data || [] })
}

/** 修改 — 排除自身及子孙作为可选的父分类 */
function handleUpdate(row: MdItemType) {
  reset()
  loadUnitOptions()
  optType.value = 'edit'
  getItemtype(row.itemTypeId!).then(response => {
    form.value = { ...(response.data as MdItemType), updateItemsInstance: false }
    open.value = true
    title.value = '修改分类'
  })
  // 父分类选项排除自身及子孙（防止循环）
  listExcludeChild(row.itemTypeId!).then(response => {
    itemTypeTree.value = handleTree(response.data || [], 'itemTypeId', 'parentTypeId')
  })
}

function submitForm() {
  proxy.$refs['formRef'].validate((valid: boolean) => {
    if (valid) {
      // 默认单位 4 个字段始终以字符串提交（清空为 ''），后端据此成组覆盖并写 NULL，
      // 否则动态 SQL 会把「用户清空」当成「字段没传」而保留旧值。
      const payload: MdItemType = {
        ...form.value,
        defaultUnitOfMeasure: form.value.defaultUnitOfMeasure ?? '',
        defaultUnitName: form.value.defaultUnitName ?? '',
        defaultUnit2: form.value.defaultUnit2 ?? '',
        defaultUnit2Name: form.value.defaultUnit2Name ?? '',
        defaultConversionRate: (form.value.defaultConversionRate as any) ?? undefined
      }
      if (form.value.itemTypeId != undefined) {
        updateItemtype(payload).then(() => { proxy.$modal.msgSuccess('修改成功'); open.value = false; getList() })
      } else {
        addItemtype(payload).then(() => { proxy.$modal.msgSuccess('新增成功'); open.value = false; getList() })
      }
    }
  })
}

function handleEnableChange(row: any) {
  const newVal = row.enableFlag
  const text = newVal === '1' ? '启用' : '停用'
  proxy.$modal.confirm(`确认要${text}"${row.itemTypeName}"吗？`).then(() => {
    updateItemtype({ itemTypeId: row.itemTypeId, enableFlag: newVal } as any).then(() => proxy.$modal.msgSuccess(`${text}成功`))
  }).catch(() => {
    row.enableFlag = newVal === '1' ? '0' : '1'
    getList()
  })
}

function handleDelete(row: MdItemType) {
  proxy.$modal.confirm('是否确认删除名称为"' + row.itemTypeName + '"的分类？').then(() => delItemtype(row.itemTypeId!)).then(() => { getList(); proxy.$modal.msgSuccess('删除成功') }).catch(() => {})
}

// ==================== 扩展属性配置 ====================
const attrBindOpen = ref(false)
const attrBindRow = ref<MdItemType | null>(null)
const attrBindLoading = ref(false)
/** 绑定列表（合并本类绑定 + 继承属性，继承项标记 inheritFromParent 不可编辑） */
const attrBindList = ref<Array<MdItemTypeAttr & { checked?: string; inheritFromParent?: boolean }>>([])
const attrDefOptions = ref<MdAttrDef[]>([])
const addAttrId = ref<number | undefined>(undefined)
// 规格选项维护弹窗
const specOptionOpen = ref(false)
const specOptionSaving = ref(false)
const specOptionRow = ref<MdItemTypeAttr | null>(null)
const specOptionText = ref('')
// 全局属性字典管理弹窗
const attrDictOpen = ref(false)
const attrDictLoading = ref(false)
const attrDictList = ref<MdAttrDef[]>([])
const attrDictKeyword = ref('')
const filteredAttrDictList = computed(() => {
  const kw = attrDictKeyword.value.trim().toLowerCase()
  if (!kw) return attrDictList.value
  return attrDictList.value.filter(a =>
    (a.attrCode || '').toLowerCase().includes(kw) || (a.attrName || '').toLowerCase().includes(kw))
})
// 新建属性内联表单
const newAttrOpen = ref(false)
const newAttrSubmitting = ref(false)
const widgetOptions = [
  { label: '单行文本', value: 'TEXT' },
  { label: '多行文本', value: 'TEXTAREA' },
  { label: '数字', value: 'NUMBER' },
  { label: '日期', value: 'DATE' },
  { label: '单选', value: 'SELECT' },
  { label: '多选', value: 'MULTI_SELECT' },
  { label: '开关', value: 'BOOL' },
  { label: '图片', value: 'IMAGE' },
  { label: '附件', value: 'FILE' }
]
const newAttrForm = reactive<{
  attrCode: string; attrName: string; attrScope: 'PRODUCT' | 'PRODUCTION' | 'DOC';
  widgetType: string; attrUnit: string; required: boolean; optionsInput: string
}>({
  attrCode: '', attrName: '', attrScope: 'PRODUCT', widgetType: 'TEXT', attrUnit: '', required: false, optionsInput: ''
})

/** 属性域中文简称 / 全称 / 标签颜色 */
function scopeLabel(scope?: string): string {
  if (scope === 'PRODUCTION') return '生产'
  if (scope === 'DOC') return '单据'
  return '产品'
}

function scopeLabelFull(scope?: string): string {
  if (scope === 'PRODUCTION') return '生产属性'
  if (scope === 'DOC') return '单据属性'
  return '产品属性'
}

function scopeTagType(scope?: string): 'info' | 'warning' | 'success' {
  if (scope === 'PRODUCTION') return 'warning'
  if (scope === 'DOC') return 'success'
  return 'info'
}

function widgetLabel(type?: string): string {
  return widgetOptions.find(w => w.value === type)?.label || type || '-'
}

/** 控件类型 → 历史 attr_type（兼容旧接口按 attrType 渲染的地方） */
function toAttrType(widgetType: string): string {
  if (widgetType === 'NUMBER') return 'NUMBER'
  if (widgetType === 'DATE') return 'DATE'
  if (widgetType === 'BOOL') return 'BOOL'
  if (widgetType === 'SELECT' || widgetType === 'MULTI_SELECT') return 'SELECT'
  return 'TEXT'
}

function handleAttrBind(row: MdItemType) {
  attrBindRow.value = row
  attrBindOpen.value = true
  addAttrId.value = undefined
  attrBindList.value = []
  newAttrOpen.value = false
  loadAttrDict()
  reloadBind()
}

/** 是否下拉类属性（可维护规格选项） */
function isSelectWidget(row: MdItemTypeAttr) {
  return row.widgetType === 'SELECT' || row.widgetType === 'MULTI_SELECT' || row.attrType === 'SELECT'
}

/** 打开规格选项维护：每行一个值，支持从 Excel 直接粘贴 */
function openSpecOptions(row: MdItemTypeAttr) {
  if (!attrBindRow.value?.itemTypeId || !row.attrId) return
  specOptionRow.value = row
  specOptionOpen.value = true
  specOptionText.value = ''
  listSpecOptions(attrBindRow.value.itemTypeId, row.attrId).then(res => {
    specOptionText.value = (res.data || []).map(o => o.optionValue).join('\n')
  })
}

/** 保存规格选项：去空、去重；全为数字时按数值排序 */
function saveSpecOptionForm() {
  if (!attrBindRow.value?.itemTypeId || !specOptionRow.value?.attrId) return
  const values = specOptionText.value.split(/\r?\n|,/).map(v => v.trim()).filter(Boolean)
  const numeric = values.length > 0 && values.every(v => !Number.isNaN(Number(v)))
  const ordered = numeric ? [...values].sort((a, b) => Number(a) - Number(b)) : values
  specOptionSaving.value = true
  saveSpecOptions({
    itemTypeId: attrBindRow.value.itemTypeId,
    attrId: specOptionRow.value.attrId,
    options: ordered.map((v, i) => ({ optionValue: v, sortOrder: i, enableFlag: '1' }))
  }).then(() => {
    proxy.$modal.msgSuccess('规格选项已保存')
    specOptionOpen.value = false
  }).finally(() => {
    specOptionSaving.value = false
  })
}

/** 加载全局属性字典（"添加已有属性"下拉数据源） */
function loadAttrDict() {
  return listAttrDef({ enableFlag: '1' }).then(res => {
    attrDefOptions.value = (res as any).rows || []
  })
}

/** 重新加载本类绑定 + 继承项（删除属性后也要刷新） */
function reloadBind() {
  if (!attrBindRow.value) return
  attrBindLoading.value = true
  // 加载本类直接绑定 + 有效属性(含继承)，合并展示
  Promise.all([
    getAttrBind(attrBindRow.value.itemTypeId!),
    getEffAttrSchema(attrBindRow.value.itemTypeId!)
  ]).then(([bindRes, effRes]) => {
    const binds = bindRes.data || []
    const effs = effRes.data || []
    const bindCodes = new Set(binds.map(b => b.attrCode))
    const merged: Array<MdItemTypeAttr & { checked?: string; inheritFromParent?: boolean }> = []
    // 本类绑定项
    for (const b of binds) {
      merged.push({ ...b, checked: b.required || '0', skuDimension: b.skuDimension || '0', enableFlag: b.enableFlag || '1', inheritFromParent: false })
    }
    // 继承项（在 effSchema 但不在本类 binds 中的）
    for (const e of effs) {
      if (!bindCodes.has(e.attrCode) && e.inheritDepth && e.inheritDepth > 0) {
        merged.push({ ...e, checked: e.required || '0', skuDimension: e.skuDimension || '0', enableFlag: e.enableFlag || '1', inheritFromParent: true })
      }
    }
    attrBindList.value = merged
  }).finally(() => {
    attrBindLoading.value = false
  })
}

/** 从字典添加一个属性到本类绑定（立即落库，所见即所得） */
function addAttrToBind() {
  if (!addAttrId.value) return
  const def = attrDefOptions.value.find(a => a.attrId === addAttrId.value)
  if (!def) return
  if (attrBindList.value.some(b => b.attrId === def.attrId)) {
    proxy.$modal.msgWarning('该属性已在列表中')
    return
  }
  attrBindList.value.push({
    attrId: def.attrId!, attrCode: def.attrCode, attrName: def.attrName, attrType: def.attrType,
    attrScope: def.attrScope, widgetType: def.widgetType,
    attrUnit: def.attrUnit, optionsJson: def.optionsJson,
    checked: '0', skuDimension: '0', enableFlag: '1', inheritFromParent: false
  })
  addAttrId.value = undefined
}

/** 从列表移除一个本类属性（继承项不可移除；保存时生效） */
function removeAttrFromBind(index: number) {
  attrBindList.value.splice(index, 1)
}

/** 将当前列表全量保存到后端（统一落库，避免加属性后忘点保存丢失） */
function persistBinds(msg = '保存成功', showMsg = true) {
  if (!attrBindRow.value) return
  const binds = attrBindList.value
    .filter(b => !b.inheritFromParent && b.enableFlag === '1')
    .map(b => ({ attrId: b.attrId, required: b.checked || '0', skuDimension: b.skuDimension || '0', sortOrder: b.sortOrder || 0, enableFlag: b.enableFlag || '1' }))
  return saveAttrBind({ typeId: attrBindRow.value.itemTypeId!, binds }).then(() => {
    if (showMsg) proxy.$modal.msgSuccess(msg)
  })
}

function saveAttrBindForm() {
  persistBinds()?.then(() => { attrBindOpen.value = false })
}

// ==================== 全局属性字典管理 ====================

/** 打开属性字典管理弹窗（列表含停用项，便于清理） */
function openAttrDict() {
  attrDictOpen.value = true
  attrDictKeyword.value = ''
  loadAttrDictList()
}

function loadAttrDictList() {
  attrDictLoading.value = true
  listAttrDef({}).then(res => {
    attrDictList.value = (res as any).rows || []
  }).finally(() => {
    attrDictLoading.value = false
  })
}

/**
 * 彻底删除属性字典记录（不是解除绑定）。
 * 先查引用情况做影响面提示，确认后再删；后端会级联清理分类/工序绑定。
 */
function confirmDeleteAttr(row: { attrId?: number; attrName?: string }) {
  const attrId = row.attrId
  if (!attrId) return
  const name = row.attrName || ''
  getAttrUsage(attrId).then(res => {
    const usage = (res.data || {}) as { typeNames?: string[]; processNames?: string[]; itemCount?: number }
    const typeNames = usage.typeNames || []
    const processNames = usage.processNames || []
    const itemCount = usage.itemCount || 0
    const parts = [`确定要彻底删除属性「${name}」吗？删除后会从全局属性字典中移除，无法恢复。`]
    if (typeNames.length) parts.push(`当前被 ${typeNames.length} 个分类引用（${typeNames.join('、')}），将一并解除绑定。`)
    if (processNames.length) parts.push(`当前被 ${processNames.length} 个工序模板引用（${processNames.join('、')}），将一并解除绑定。`)
    if (itemCount > 0) parts.push(`已有 ${itemCount} 个物料填写过该属性，历史值会保留但不再展示。`)
    proxy.$modal.confirm(parts.join('')).then(() => delAttrDef(attrId)).then(() => {
      proxy.$modal.msgSuccess('已彻底删除')
      const inCurType = attrBindList.value.some(b => b.attrId === attrId && !b.inheritFromParent)
      // 同步本地三处数据
      attrBindList.value = attrBindList.value.filter(b => b.attrId !== attrId)
      attrDefOptions.value = attrDefOptions.value.filter(a => a.attrId !== attrId)
      attrDictList.value = attrDictList.value.filter(a => a.attrId !== attrId)
      // 后端已级联删除本类绑定，剩余项重新落库，保持与服务端一致
      if (inCurType && attrBindOpen.value) persistBinds('', false)
    }).catch(() => {})
  })
}

/** 展开/收起新建属性内联表单 */
function toggleNewAttrForm() {
  newAttrOpen.value = !newAttrOpen.value
  if (newAttrOpen.value) {
    newAttrForm.attrCode = ''
    newAttrForm.attrName = ''
    newAttrForm.attrScope = 'PRODUCT'
    newAttrForm.widgetType = 'TEXT'
    newAttrForm.attrUnit = ''
    newAttrForm.required = false
    newAttrForm.optionsInput = ''
  }
}

/** 提交新建属性：调 createAttrAndBind（隐式字典，attr_code 存在则复用） */
function submitNewAttr() {
  if (!attrBindRow.value) return
  const code = newAttrForm.attrCode.trim().toUpperCase()
  const name = newAttrForm.attrName.trim()
  if (!code) { proxy.$modal.msgWarning('属性编码不能为空'); return }
  if (!/^[A-Z][A-Z0-9_]*$/.test(code)) { proxy.$modal.msgWarning('属性编码须大写字母开头，仅含大写字母/数字/下划线'); return }
  if (!name) { proxy.$modal.msgWarning('属性名称不能为空'); return }
  // 同名校验：提示已有同名属性，避免重复
  const dup = attrDefOptions.value.find(a => a.attrCode === code)
  if (dup) { proxy.$modal.msgWarning(`属性编码 ${code} 已存在（${dup.attrName}），将复用该字典记录`); }

  // 单选/多选选项转 JSON 数组字符串
  let optionsJson: string | undefined
  if (newAttrForm.widgetType === 'SELECT' || newAttrForm.widgetType === 'MULTI_SELECT') {
    const opts = newAttrForm.optionsInput.split(/[,，]/).map(s => s.trim()).filter(Boolean)
    if (!opts.length) { proxy.$modal.msgWarning('单选/多选类型需填写选项'); return }
    optionsJson = JSON.stringify(opts)
  }

  newAttrSubmitting.value = true
  createAttrAndBind({
    typeId: attrBindRow.value.itemTypeId!,
    attrDef: {
      attrCode: code,
      attrName: name,
      attrType: toAttrType(newAttrForm.widgetType) as any,
      attrScope: newAttrForm.attrScope,
      widgetType: newAttrForm.widgetType as any,
      attrUnit: newAttrForm.attrUnit || undefined,
      optionsJson
    },
    required: newAttrForm.required
  }).then(r => {
    proxy.$modal.msgSuccess('属性已创建并绑定')
    // 追加到绑定列表
    attrBindList.value.push({
      ...(r.data as any), checked: (r.data as any)?.required || '0', enableFlag: '1', inheritFromParent: false
    })
    // 同步到字典下拉选项
    if (!attrDefOptions.value.some(a => a.attrCode === code)) {
      attrDefOptions.value.push({
        attrId: (r.data as any)?.attrId, attrCode: code, attrName: name,
        attrType: toAttrType(newAttrForm.widgetType) as any,
        attrScope: newAttrForm.attrScope, widgetType: newAttrForm.widgetType as any,
        attrUnit: newAttrForm.attrUnit, optionsJson
      })
    }
    toggleNewAttrForm()
  }).finally(() => { newAttrSubmitting.value = false })
}

getList()
</script>

<style scoped>
:deep(.el-form-item__label) { padding-right: 16px !important; }
/* 扩展属性操作列：3 个按钮一行，覆盖全局 .el-button--small 的 15px 内边距 */
:deep(.attr-op-cell .cell) { white-space: nowrap; }
:deep(.attr-op-cell .el-button--small) {
  padding: 0 6px !important;
  margin-left: 6px;
}
:deep(.attr-op-cell .el-button--small:first-child) { margin-left: 0; }
.attr-opt { display: flex; align-items: center; }
.attr-opt-name { flex: 0 0 auto; }
.ml6 { margin-left: 6px; }
.inst-hint { margin: -6px 0 12px 90px; font-size: 12px; color: var(--el-text-color-secondary); }
.unit-tip { padding: 6px 0 0 8px; font-size: 12px; color: var(--el-text-color-secondary); line-height: 1.5; }
</style>
