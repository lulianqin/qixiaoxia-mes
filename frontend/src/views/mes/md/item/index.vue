<template>
  <div class="app-container">
    <el-row :gutter="10">
      <!-- 左侧分类树 -->
      <el-col :span="4" :xs="24">
        <div class="head-container">
          <el-input v-model="filterText" placeholder="输入分类名称过滤" clearable style="margin-bottom: 10px" />
          <el-tree ref="treeRef" :data="treeData" :props="{ children: 'children', label: 'label' }"
            :filter-node-method="filterNode" node-key="id" highlight-current
            @node-click="handleNodeClick" default-expand-all />
        </div>
      </el-col>
      <!-- 右侧表格 -->
      <el-col :span="20" :xs="24">
        <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
          <el-form-item label="物料编码" prop="itemCode">
            <el-input v-model="queryParams.itemCode" placeholder="请输入物料编码" clearable style="width: 240px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="物料名称" prop="itemName">
            <el-input v-model="queryParams.itemName" placeholder="请输入物料名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="规格型号" prop="specification">
            <el-input v-model="queryParams.specification" placeholder="请输入规格" clearable style="width: 180px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="产品类型" prop="parentIdFilter">
            <el-select v-model="queryParams.parentIdFilter" placeholder="全部" clearable style="width: 120px" @change="handleQuery">
              <el-option label="SPU（标准）" value="spu" />
              <el-option label="变体" value="variant" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5"><el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mes:md:item:add']">新增</el-button></el-col>
          <el-col :span="1.5"><el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate()" v-hasPermi="['mes:md:item:edit']">修改</el-button></el-col>
          <!-- 删除按钮已移除：用启停用(enableFlag)替代物理删除 -->
          <el-col :span="1.5"><el-button type="warning" plain icon="Download" @click="handleExport" v-hasPermi="['mes:md:item:export']">导出</el-button></el-col>
          <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
        </el-row>

        <el-table v-loading="loading" :data="itemList" @selection-change="handleSelectionChange"
                  :key="treeMode ? 'tree' : 'flat'" row-key="itemId"
                  :tree-props="{ children: 'children' }" :lazy="treeMode" :load="loadVariants">
          <el-table-column type="selection" width="50" align="center" />
          <el-table-column label="主图" align="center" width="70">
            <template #default="scope">
              <el-image v-if="scope.row.imageUrl" :src="scope.row.imageUrl" :preview-src-list="[scope.row.imageUrl]"
                        fit="cover" class="item-thumb" preview-teleported />
              <span v-else class="item-thumb-empty">-</span>
            </template>
          </el-table-column>
          <el-table-column label="物料编码" align="center" prop="itemCode" width="150" class-name="code-cell">
            <template #default="scope">
              <span class="item-code-text">{{ scope.row.itemCode }}</span>
              <el-tag v-if="scope.row.parentId > 0" type="warning" size="small" class="variant-tag" effect="plain">变体</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="物料名称" align="center" prop="itemName" min-width="120" :show-overflow-tooltip="true" />
          <el-table-column label="规格数" align="center" width="80">
            <template #default="scope">
              <el-tag v-if="scope.row.parentId === 0" size="small" type="info">{{ scope.row.variantCount || 0 }}</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="规格型号" align="center" prop="specification" width="150" :show-overflow-tooltip="true" />
          <el-table-column label="产品尺寸" align="center" prop="productSize" width="140" :show-overflow-tooltip="true">
            <template #default="scope">{{ scope.row.productSize || '-' }}</template>
          </el-table-column>
          <el-table-column label="装箱规格" align="center" prop="packageSpec" width="120" :show-overflow-tooltip="true">
            <template #default="scope">{{ scope.row.packageSpec || '-' }}</template>
          </el-table-column>
          <el-table-column label="扩展属性" align="center" min-width="220" class-name="attr-cell">
            <template #default="scope">{{ attrText(scope.row.extAttrs) }}</template>
          </el-table-column>
          <el-table-column label="分类" align="center" prop="itemTypeName" width="100" :show-overflow-tooltip="true">
            <template #default="scope">{{ scope.row.itemTypeName || '未分类' }}</template>
          </el-table-column>
          <el-table-column label="主单位" align="center" prop="unitName" width="80" :show-overflow-tooltip="true" />
          <el-table-column label="启用" align="center" width="70">
        <template #default="scope">
          <el-switch v-model="scope.row.enableFlag" active-value="1" inactive-value="0" @change="handleEnableChange(scope.row)" />
        </template>
      </el-table-column>
      <el-table-column fixed="right" label="操作" align="center" width="260" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-button v-if="scope.row.parentId === 0" link type="primary" size="small" @click="handleAddSku(scope.row)" v-hasPermi="['mes:md:item:add']">新建SKU</el-button>
              <el-button v-if="scope.row.parentId === 0" link type="primary" size="small" @click="handleBatchSku(scope.row)" v-hasPermi="['mes:md:item:add']">批量生成</el-button>
              <el-button link type="primary" size="small" @click="handleUpdate(scope.row)" v-hasPermi="['mes:md:item:edit']">修改</el-button>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
      </el-col>
    </el-row>

    <!-- 添加/修改物料对话框 -->
    <el-dialog :title="title" v-model="open" width="960px" append-to-body>
      <el-tabs v-model="activeTab">
        <!-- 基本信息 tab -->
        <el-tab-pane label="基本信息" name="basic">
          <el-form ref="formRef" :model="form" :rules="rules" label-width="120px" size="default">
            <el-row>
              <el-col :span="16">
                <el-form-item label="物料编码" prop="itemCode">
                  <el-input v-model="form.itemCode" placeholder="请输入物料编码" :disabled="optType === 'edit' || optType === 'view'" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label-width="70" v-if="optType === 'add'">
                  <el-switch v-model="autoGenFlag" active-color="#13ce66" @change="handleAutoGenChange" /><span style="margin-left:6px;font-size:12px;color:#13ce66">自动生成</span>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="24">
                <el-form-item label="物料名称" prop="itemName">
                  <el-input v-model="form.itemName" placeholder="请输入物料名称" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="24">
                <el-form-item label="物料主图">
                  <image-upload v-model="form.imageUrl" :limit="1" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="12">
                <el-form-item label="分类" prop="itemTypeId">
                  <el-tree-select v-model="form.itemTypeId" :data="itemTypeTree" check-strictly node-key="id"
                    :props="{ value: 'id', label: 'label', children: 'children' }"
                    placeholder="请选择分类" clearable style="width: 100%" @change="syncItemTypeName" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="规格型号">
                  <el-input v-model="form.specification" placeholder="请输入规格型号" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="12">
                <el-form-item label="主单位" prop="unitOfMeasure">
                  <el-select v-model="form.unitOfMeasure" placeholder="请选择主单位" style="width: 100%" @change="onUnitChange">
                    <el-option v-for="u in unitOptions" :key="u.unitCode" :label="u.unitName + ' (' + u.unitCode + ')'" :value="u.unitCode" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="辅助单位">
                  <el-select v-model="form.unit2" placeholder="请选择辅助单位" style="width: 100%" clearable @change="onUnit2Change">
                    <el-option v-for="u in unitOptions" :key="u.unitCode" :label="u.unitName + ' (' + u.unitCode + ')'" :value="u.unitCode" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row v-if="form.unit2">
              <el-col :span="12">
                <el-form-item label="换算率">
                  <el-input-number v-model="form.conversionRate" :precision="4" :step="1" :min="0" style="width: 100%" placeholder="1本=多少辅" @change="unitTouched = true" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row v-if="unitDefaultHint">
              <el-col :span="24"><div class="field-hint">{{ unitDefaultHint }}</div></el-col>
            </el-row>
            <el-row>
              <el-col :span="12">
                <el-form-item label="产品尺寸">
                  <el-input v-model="form.productSize" placeholder="如254*127*330mm" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="装箱规格">
                  <el-input v-model="form.packageSpec" placeholder="如250个/箱" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="印刷要求" prop="printingReq">
              <el-input v-model="form.printingReq" type="textarea" placeholder="印刷要求描述" />
            </el-form-item>
            <el-row v-if="form.parentId && form.parentId > 0">
              <el-col :span="24">
                <el-form-item label="父产品">
                  <el-input :model-value="parentItemDisplay" disabled>
                    <template #prepend>变体</template>
                  </el-input>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="12"><el-form-item label="启用批次管理"><el-switch v-model="form.batchFlag" active-value="1" inactive-value="0" /></el-form-item></el-col>
              <el-col :span="12">
                <el-form-item label="实物件管理">
                  <el-select v-model="form.instanceFlag" style="width:100%" @change="instTouched = true">
                    <el-option label="只记总量（不建实物件）" value="0" />
                    <el-option label="强制逐件（必须录卷/件）" value="1" />
                    <el-option label="自动单实例（不录则生成 1 件）" value="2" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="24">
                <div class="field-hint">「启用批次管理」标识该物料按批次管理；「实物件管理」决定是否按卷/件登记实物，两者互不影响。分类的实例模式只是新建默认值。</div>
              </el-col>
            </el-row>
            <el-row>
              <el-col :span="12"><el-form-item label="安全库存"><el-switch v-model="form.safeStockFlag" active-value="1" inactive-value="0" /></el-form-item></el-col>
              <el-col :span="12">
                <el-form-item label="是否启用">
                  <el-radio-group v-model="form.enableFlag">
                    <el-radio value="1">是</el-radio>
                    <el-radio value="0">否</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
            </el-row>
            <!-- 高价值物资暂无业务消费，先隐藏（保留字段默认值，启用后改开关即可恢复） -->
            <el-row v-if="HIGH_VALUE_ENABLED">
              <el-col :span="12"><el-form-item label="高价值物资"><el-switch v-model="form.highValue" active-value="1" inactive-value="0" /></el-form-item></el-col>
            </el-row>
            <el-row v-if="form.safeStockFlag === '1'">
              <el-col :span="8"><el-form-item label="最低库存"><el-input-number v-model="form.minStock" :precision="4" style="width:100%" /></el-form-item></el-col>
              <el-col :span="8"><el-form-item label="最高库存"><el-input-number v-model="form.maxStock" :precision="4" style="width:100%" /></el-form-item></el-col>
              <el-col :span="8"><el-form-item label="预警库存"><el-input-number v-model="form.alertStock" :precision="4" style="width:100%" /></el-form-item></el-col>
            </el-row>
            <el-row>
              <el-col :span="12"><el-form-item label="默认采购价"><el-input-number v-model="form.defaultPurchasePrice" :min="0" :precision="4" style="width:100%" placeholder="元/主单位，采购向导兜底价" /></el-form-item></el-col>
              <el-col :span="12"><el-form-item label="默认税率(%)"><el-input-number v-model="form.defaultTaxRate" :min="0" :max="100" :precision="2" style="width:100%" /></el-form-item></el-col>
            </el-row>
            <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- 扩展属性 tab（分类驱动，动态渲染；物料档案只维护产品属性） -->
        <el-tab-pane label="扩展属性" name="extAttr">
          <ExtAttrForm ref="extAttrFormRef" :schema="effAttrSchema" v-model="form.extAttrs" scope="PRODUCT" />
        </el-tab-pane>

        <!-- BOM组成 tab (编辑时显示) -->
        <el-tab-pane label="BOM组成" name="bom" v-if="form.itemId != null">
          <ItemBom ref="itemBomRef" :itemId="form.itemId" />
        </el-tab-pane>
      </el-tabs>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 基于 SPU 新建 SKU：复用后端 specVariant（同规格查重、自动生成编码/名称、继承父级属性） -->
    <el-dialog title="基于SPU新建SKU" v-model="skuOpen" width="680px" append-to-body destroy-on-close>
      <el-form ref="skuFormRef" :model="skuForm" :rules="skuRules" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="父产品(SPU)">
              <el-input :model-value="`${skuForm.parentCode || ''} ${skuForm.parentName || ''}`" disabled />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item v-if="!skuIdentityAttrs.length" label="规格型号" prop="specification">
              <el-input v-model="skuForm.specification" placeholder="请输入规格型号" />
            </el-form-item>
            <el-form-item v-else label="规格预览">
              <el-input :model-value="skuSpecPreview" disabled placeholder="按规格维度自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="产品尺寸">
              <el-input v-model="skuForm.productSize" placeholder="如254*127*330mm" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="装箱规格">
              <el-input v-model="skuForm.packageSpec" placeholder="如250个/箱" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="印刷要求">
              <el-input v-model="skuForm.printingReq" placeholder="可空" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="扩展属性" class="sku-ext-attr-item">
          <ExtAttrForm ref="skuExtAttrFormRef" :key="skuForm.parentId || 0" :schema="skuAttrSchema"
                       v-model="skuForm.extAttrs" scope="PRODUCT" :columns="2" />
        </el-form-item>
        <el-alert type="info" :closable="false" show-icon
                  title="编码/名称自动生成，分类和单位继承父产品；勾选「SKU规格」的属性决定 SKU 唯一性，供应商/分切厂/用途请在库存表维护。" />
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="skuSaving" @click="submitSku">确 定</el-button>
          <el-button @click="skuOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 批量生成 SKU：每个身份维度选多个值，只生成所选组合 -->
    <el-dialog title="批量生成 SKU" v-model="batchOpen" width="720px" append-to-body destroy-on-close>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
                :title="`父产品：${batchParent?.itemCode || ''} ${batchParent?.itemName || ''}；只生成所选值组合，不做全量笛卡尔。`" />
      <el-form label-width="120px">
        <el-form-item v-for="attr in batchIdentityAttrs" :key="attr.attrCode"
                      :label="attr.attrName + (attr.attrUnit ? `(${attr.attrUnit})` : '')">
          <el-select v-if="parseOptions(attr.optionsJson).length"
                     v-model="batchValues[attr.attrCode!]" multiple filterable allow-create
                     placeholder="选择或输入多个值" style="width:100%">
            <el-option v-for="opt in parseOptions(attr.optionsJson)" :key="opt" :label="opt" :value="opt" />
          </el-select>
          <el-input v-else v-model="batchTextValues[attr.attrCode!]" type="textarea" :rows="3"
                    placeholder="每行一个值" />
        </el-form-item>
      </el-form>
      <el-alert v-if="batchIdentityAttrs.length" type="warning" :closable="false" show-icon
                :title="`将生成 ${batchComboCount} 个组合${batchComboCount > 500 ? '（超过单次 500 上限，请减少选择）' : ''}`" />
      <el-empty v-if="!batchIdentityAttrs.length"
                description="该分类未配置 SKU 规格身份维度，请先在分类扩展属性里勾选「SKU规格」" />
      <el-table v-if="batchResult" :data="batchResult.items" size="small" border style="margin-top:12px" max-height="260">
        <el-table-column label="结果" width="70" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.success ? 'success' : 'danger'" size="small">
              {{ scope.row.success ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="规格" prop="specification" min-width="160" />
        <el-table-column label="物料编码" prop="itemCode" width="150" />
        <el-table-column label="说明" prop="message" min-width="180" />
      </el-table>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="batchSaving" :disabled="!batchComboCount || batchComboCount > 500"
                     @click="generateBatch">生 成</el-button>
          <el-button @click="batchOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts" name="Item">
import { ref, reactive, toRefs, computed, watch, nextTick } from 'vue'
import { getCurrentInstance } from 'vue'
import { genSerialCode } from '@/api/mes/sys/autocoderule'
import type { MdItem, ItemQueryParams } from '@/types/api/mes/md/item'
import type { MdItemTypeAttr } from '@/types/api/mes/md/attr'
import type { TreeSelect } from '@/types/api/common'
import { listItem, getItem, delItem, addItem, updateItem, specVariantItem, specVariantBatch } from '@/api/mes/md/item'
import type { SpecVariantBatchResult } from '@/api/mes/md/item'
import { treeselect, getItemtype, getEffUnitDefaults } from '@/api/mes/md/itemtype'
import { getBatchConfigByItemId } from '@/api/mes/md/batchconfig'
import { getEffAttrSchema, listAttrDef } from '@/api/mes/md/attr'
import { listAllUnitmeasure } from '@/api/mes/md/unitmeasure'
import ItemBom from './components/ItemBom.vue'
import ExtAttrForm from '@/components/ExtAttrForm/index.vue'

interface SkuForm {
  parentId?: number
  parentCode?: string
  parentName?: string
  specification: string
  productSize: string
  packageSpec: string
  printingReq: string
  extAttrs?: Record<string, any>
}

const { proxy } = getCurrentInstance() as any
const { sys_yes_no } = useDict('sys_yes_no')

const itemList = ref<MdItem[]>([])
const open = ref<boolean>(false)
const loading = ref<boolean>(true)
const showSearch = ref<boolean>(true)
const ids = ref<number[]>([])
const single = ref<boolean>(true)
const multiple = ref<boolean>(true)
const total = ref<number>(0)
const title = ref<string>('')
const autoGenFlag = ref(false)
const optType = ref<string | undefined>(undefined)
const activeTab = ref<string>('basic')
const treeData = ref<TreeSelect[]>([])
const itemTypeTree = ref<TreeSelect[]>([])
const unitOptions = ref<any[]>([])
const filterText = ref<string>('')
const treeRef = ref<any>(null)
const itemBomRef = ref<any>(null)
// 高价值物资暂无业务消费，先隐藏（字段默认值保留，后续启用只需打开开关）
const HIGH_VALUE_ENABLED = false
const effAttrSchema = ref<MdItemTypeAttr[]>([])
const skuAttrSchema = ref<MdItemTypeAttr[]>([])

/** 新增态：用户手改过单位/实例模式后，切换分类不再用分类默认值覆盖 */
const unitTouched = ref(false)
const instTouched = ref(false)
const unitDefaultSource = ref('')
let defaultReqSeq = 0
const unitDefaultHint = computed(() => {
  if (optType.value !== 'add' || !unitDefaultSource.value) return ''
  return `已按分类「${unitDefaultSource.value}」（含上级分类继承）带出默认单位，可直接修改；修改分类默认值不影响已有物料。`
})
const attrMap = ref<Record<string, { attrName: string; attrUnit?: string }>>({})
const extAttrFormRef = ref<any>(null)
const skuExtAttrFormRef = ref<any>(null)
const skuOpen = ref(false)
const skuSaving = ref(false)
const skuFormRef = ref<any>(null)
const skuForm = ref<SkuForm>({ specification: '', productSize: '', packageSpec: '', printingReq: '', extAttrs: {} })

/** SKU 身份维度：只有这些属性参与 SKU 唯一性，供应商/分切厂/用途不在此 */
const skuIdentityAttrs = computed(() => skuAttrSchema.value.filter(a => a.skuDimension === '1' && a.attrCode))
/** 按身份维度自动拼装的规格展示串 */
const skuSpecPreview = computed(() => {
  const attrs = skuForm.value.extAttrs || {}
  return skuIdentityAttrs.value
    .map(a => {
      const v = attrs[a.attrCode!]
      if (v === null || v === undefined || v === '') return ''
      const text = String(v)
      return a.attrUnit && !text.endsWith(a.attrUnit) ? text + a.attrUnit : text
    })
    .filter(Boolean)
    .join('/')
})
const skuRules = computed(() => skuIdentityAttrs.value.length
  ? {}
  : { specification: [{ required: true, message: '请输入规格型号', trigger: 'blur' }] })

// 批量生成 SKU
const batchOpen = ref(false)
const batchSaving = ref(false)
const batchParent = ref<MdItem | null>(null)
const batchSchema = ref<MdItemTypeAttr[]>([])
const batchValues = ref<Record<string, string[]>>({})
const batchTextValues = ref<Record<string, string>>({})
const batchResult = ref<SpecVariantBatchResult | null>(null)
const batchIdentityAttrs = computed(() =>
  batchSchema.value.filter(a => a.skuDimension === '1' && a.attrCode && (!a.attrScope || a.attrScope === 'PRODUCT')))

const data = reactive({
  form: {
    enableFlag: '1', batchFlag: '1', safeStockFlag: '0',
    highValue: '0', conversionRate: 1.0, parentId: 0
  } as MdItem,
  queryParams: { pageNum: 1, pageSize: 10, parentIdFilter: 'spu' } as ItemQueryParams,
  rules: {
    itemCode: [{ required: true, message: '物料编码不能为空', trigger: 'blur' }],
    itemName: [{ required: true, message: '物料名称不能为空', trigger: 'blur' }],
    unitOfMeasure: [{ required: true, message: '主单位不能为空', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const parentItemDisplay = computed(() => {
  if (!form.value.parentId || form.value.parentId === 0) return ''
  return `${form.value.parentItemCode || '(父产品#' + form.value.parentId + ')'} — ${form.value.parentItemName || ''}`
})

watch(filterText, (val) => { treeRef.value?.filter(val) })

function filterNode(value: string, data: any) {
  if (!value) return true
  return data.label?.indexOf(value) !== -1
}

/** 左侧树「未分类」虚拟节点ID（非真实分类，仅用于筛选 item_type_id 为空/0 的物料） */
const UNCATEGORIZED_TREE_ID = -1

function loadTree() {
  treeData.value = []
  itemTypeTree.value = []
  unitOptions.value = []
  return Promise.all([
    treeselect().then(r => {
      const types = r.data || []
      treeData.value = [{ id: UNCATEGORIZED_TREE_ID, label: '未分类', disabled: false, children: [] } as TreeSelect, ...types]
      itemTypeTree.value = types
    }),
    listAllUnitmeasure().then(r => { unitOptions.value = r.data || [] })
  ])
}

/** 补全分类名称（el-tree-select 只回填 id，需手动补 name） */
function syncItemTypeName() {
  if (form.value.itemTypeId) {
    const findNode = (nodes: any[], id: number): any => {
      for (const n of nodes) {
        if (n.id === id) return n
        if (n.children) { const f = findNode(n.children, id); if (f) return f }
      }
      return null
    }
    const node = findNode(itemTypeTree.value, form.value.itemTypeId)
    if (node) {
      form.value.itemTypeName = node.label
      // 同时根据分类名称推断 itemTypeCode（取节点 label 匹配？不，等后端 resolveItemTypeId 兜底）
    }
    // 拉取该分类的有效属性 schema（含继承），供扩展属性 tab 动态渲染
    loadEffAttrSchema(form.value.itemTypeId)
    // 带出分类默认单位（含父链继承）与建档默认实例模式
    applyTypeDefaults(form.value.itemTypeId, node?.label)
  }
}

/** 选分类时带出默认单位/实例模式；仅新增态生效，用户手改过单位后不再覆盖 */
function applyTypeDefaults(typeId: number, typeName?: string) {
  if (optType.value !== 'add') return
  const seq = ++defaultReqSeq
  getEffUnitDefaults(typeId).then(res => {
    if (seq !== defaultReqSeq) return // 快速连续切换分类，丢弃过期响应
    const d = res.data || {}
    if (d.instanceFlag && !instTouched.value) form.value.instanceFlag = d.instanceFlag
    if (unitTouched.value) return
    let hit = false
    if (d.defaultUnitOfMeasure) {
      form.value.unitOfMeasure = d.defaultUnitOfMeasure
      form.value.unitName = d.defaultUnitName || d.defaultUnitOfMeasure
      hit = true
    }
    if (d.defaultUnit2) {
      form.value.unit2 = d.defaultUnit2
      form.value.unit2Name = d.defaultUnit2Name || d.defaultUnit2
      hit = true
    } else {
      form.value.unit2 = undefined
      form.value.unit2Name = undefined
    }
    if (d.defaultConversionRate != null) {
      form.value.conversionRate = Number(d.defaultConversionRate)
      hit = true
    }
    unitDefaultSource.value = hit ? (typeName || '当前分类') : ''
  }).catch(() => { unitDefaultSource.value = '' })
}

/** 获取分类有效属性 schema（含继承） */
function fetchEffAttrSchema(typeId?: number): Promise<MdItemTypeAttr[]> {
  if (!typeId) return Promise.resolve([])
  return getEffAttrSchema(typeId).then(res => (res.data || []) as MdItemTypeAttr[]).catch(() => [])
}

/** 加载物料档案分类的属性 schema */
function loadEffAttrSchema(typeId: number) {
  fetchEffAttrSchema(typeId).then(list => { effAttrSchema.value = list })
}

/** 加载 SKU 弹窗属性 schema（按父 SPU 分类，仅产品属性；避免必填校验混入生产属性） */
function loadSkuAttrSchema(typeId?: number) {
  fetchEffAttrSchema(typeId).then(list => {
    skuAttrSchema.value = list.filter(a => !a.attrScope || a.attrScope === 'PRODUCT')
  })
}

/** 扩展属性列：中文名+单位:值，属性名取属性字典 */
function attrText(attrs?: Record<string, any>) {
  if (!attrs) return '-'
  const parts = Object.keys(attrs)
    .filter(k => attrs[k] !== null && attrs[k] !== undefined && attrs[k] !== '')
    .map(k => {
      const def = attrMap.value[k]
      return `${def?.attrName || k}:${attrs[k]}${def?.attrUnit || ''}`
    })
  return parts.length ? parts.join(' / ') : '-'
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

function handleNodeClick(data: any) {
  if (data.disabled) return // 禁用的分类不触发查询
  if (data.id === UNCATEGORIZED_TREE_ID) {
    queryParams.value.itemTypeId = undefined
    queryParams.value.uncategorized = true
  } else {
    queryParams.value.itemTypeId = data.id
    queryParams.value.uncategorized = undefined
  }
  handleQuery()
}

function onUnitChange(code: string) {
  unitTouched.value = true
  const found = unitOptions.value.find((u: any) => u.unitCode === code)
  if (found) form.value.unitName = found.unitName
}
function onUnit2Change(code: string) {
  unitTouched.value = true
  const found = unitOptions.value.find((u: any) => u.unitCode === code)
  if (found) form.value.unit2Name = found.unitName
}

/** 搜索关键词存在时跨 SPU/SKU 平铺查询，避免只过滤到父级导致搜不到变体 */
function hasKeyword() {
  return !!(queryParams.value.itemCode || queryParams.value.itemName || queryParams.value.specification)
}
/** 仅「SPU」浏览模式且无关键词时启用树形懒加载 */
const treeMode = computed(() => queryParams.value.parentIdFilter === 'spu' && !hasKeyword())

function getList() {
  loading.value = true
  const params: any = { ...queryParams.value }
  if (hasKeyword() && params.parentIdFilter === 'spu') delete params.parentIdFilter
  listItem(params).then(r => {
    itemList.value = (r.rows || []).map((x: any) => ({ ...x, hasChildren: Number(x.variantCount) > 0 }))
    total.value = r.total
    loading.value = false
  })
}

/** 树形懒加载：展开 SPU 时查其子规格 */
function loadVariants(row: any, _treeNode: any, resolve: (rows: any[]) => void) {
  listItem({ parentId: row.itemId, pageNum: 1, pageSize: 500 } as any)
    .then(r => resolve((r.rows || []).map((x: any) => ({ ...x, hasChildren: false }))))
    .catch(() => resolve([]))
}

function cancel() { open.value = false; reset() }

function handleAutoGenChange(flag: boolean) {
  if (flag) {
    const product = form.value.itemTypeId
      ? getItemtype(form.value.itemTypeId).then(t => t.data?.itemOrProduct)
      : Promise.resolve(null)
    product.then(p => {
      const ruleCode = p ? `ITEM_${p}_CODE` : 'ITEM_CODE'
      genSerialCode(ruleCode).then((r: any) => { form.value.itemCode = r.data })
    })
  } else {
    form.value.itemCode = ''
  }
}
function reset() {
  optType.value = undefined
  autoGenFlag.value = false
  form.value = { enableFlag: '1', batchFlag: '1', safeStockFlag: '0', highValue: '0', conversionRate: 1.0, parentId: 0,
    instanceFlag: '0', extAttrs: {} } as MdItem
  effAttrSchema.value = []
  unitTouched.value = false
  instTouched.value = false
  unitDefaultSource.value = ''
  defaultReqSeq++
  activeTab.value = 'basic'
  proxy?.resetForm('formRef')
}

function handleQuery() { queryParams.value.pageNum = 1; getList() }
function resetQuery() {
  proxy.resetForm('queryRef')
  queryParams.value.itemTypeId = undefined
  queryParams.value.uncategorized = undefined
  handleQuery()
}
function handleSelectionChange(s: MdItem[]) { ids.value = s.map(i => i.itemId!); single.value = s.length !== 1; multiple.value = !s.length }

function handleAdd() {
  reset()
  optType.value = 'add'
  loadTree().then(() => {
    // 继承左侧栏选中分类
    if (queryParams.value.itemTypeId) {
      form.value.itemTypeId = queryParams.value.itemTypeId
      syncItemTypeName()
    }
    open.value = true; title.value = '添加物料'
  })
}

function handleUpdate(row?: MdItem) {
  reset()
  optType.value = 'edit'
  const itemId = row?.itemId || ids.value[0]
  // 先加载下拉数据，再加载表单数据，确保 select/tree-select 能正确回显
  loadTree().then(() => {
    getItem(itemId).then(r => {
      form.value = { ...r.data }
      if (!form.value.extAttrs) form.value.extAttrs = {}
      // 编辑时按物料分类拉取有效属性 schema（含继承）
      if (form.value.itemTypeId) loadEffAttrSchema(form.value.itemTypeId)
      open.value = true; title.value = '修改物料'
      nextTick(() => {
        if (itemBomRef.value) itemBomRef.value.load()
        // 基本信息展示当前实例模式：运行时判据在物料级批次配置，不在物料主表
        getBatchConfigByItemId(itemId)
          .then(r => { form.value.instanceFlag = r.data?.instanceFlag || '0' })
          .catch(() => { form.value.instanceFlag = '0' })
      })
    })
  })
}

/** SPU 行「新建SKU」：收集规格维度与扩展属性，扩展属性默认继承父产品、可修改 */
function handleAddSku(row: MdItem) {
  skuForm.value = {
    parentId: row.itemId,
    parentCode: row.itemCode,
    parentName: row.itemName,
    specification: '',
    productSize: '',
    packageSpec: '',
    printingReq: '',
    extAttrs: { ...(row.extAttrs || {}) }
  }
  loadSkuAttrSchema(row.itemTypeId)
  skuOpen.value = true
}

/** 解析属性下拉选项 JSON */
function parseOptions(optionsJson?: string): string[] {
  if (!optionsJson) return []
  try {
    const arr = JSON.parse(optionsJson)
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

/** 批量生成：取某维度已选值（下拉取多选，文本取每行一个） */
function batchAttrValues(attr: MdItemTypeAttr): string[] {
  const code = attr.attrCode!
  if (parseOptions(attr.optionsJson).length) return batchValues.value[code] || []
  return (batchTextValues.value[code] || '').split(/\r?\n|,/).map(v => v.trim()).filter(Boolean)
}

/** 批量组合数（任一维度为空则为 0） */
const batchComboCount = computed(() => {
  if (!batchIdentityAttrs.value.length) return 0
  return batchIdentityAttrs.value.reduce((total, attr) => total * batchAttrValues(attr).length, 1)
})

/** 打开批量生成：只加载该 SPU 分类的身份维度 */
function handleBatchSku(row: MdItem) {
  batchParent.value = row
  batchOpen.value = true
  batchResult.value = null
  batchValues.value = {}
  batchTextValues.value = {}
  batchSchema.value = []
  fetchEffAttrSchema(row.itemTypeId).then(list => {
    batchSchema.value = list.filter(a => a.skuDimension === '1' && a.attrCode
      && (!a.attrScope || a.attrScope === 'PRODUCT'))
    for (const attr of batchSchema.value) {
      const code = attr.attrCode!
      if (parseOptions(attr.optionsJson).length) batchValues.value[code] = []
      else batchTextValues.value[code] = ''
    }
  })
}

/** 笛卡尔积：仅对用户选中的值生成组合 */
function cartesian(lists: string[][]): string[][] {
  return lists.reduce<string[][]>((acc, list) => {
    const next: string[][] = []
    for (const prefix of acc) {
      for (const value of list) next.push([...prefix, value])
    }
    return next
  }, [[]])
}

/** 提交批量生成：只生成所选组合，单次最多 500 */
async function generateBatch() {
  if (!batchParent.value || !batchComboCount.value) return
  if (batchComboCount.value > 500) {
    proxy.$modal.msgWarning('单次最多生成 500 个组合，请减少选择')
    return
  }
  const attrs = batchIdentityAttrs.value
  const combos = cartesian(attrs.map(attr => batchAttrValues(attr)))
  const payload = combos.map(values => {
    const extAttrs: Record<string, string> = {}
    attrs.forEach((attr, index) => { extAttrs[attr.attrCode!] = values[index] })
    return {
      parentId: batchParent.value!.itemId,
      itemTypeId: batchParent.value!.itemTypeId,
      extAttrs
    } as Partial<MdItem>
  })
  batchSaving.value = true
  try {
    const res: any = await specVariantBatch(payload)
    batchResult.value = res.data || res
    proxy.$modal.msgSuccess(`生成完成：成功 ${batchResult.value?.success || 0}，失败 ${batchResult.value?.failed || 0}`)
    getList()
  } finally {
    batchSaving.value = false
  }
}

async function submitSku() {
  if (skuFormRef.value) {
    const valid = await new Promise<boolean>(resolve =>
      skuFormRef.value.validate((v: boolean) => resolve(v))
    )
    if (!valid) return
  }
  if (skuExtAttrFormRef.value) {
    try { await skuExtAttrFormRef.value.validate() }
    catch (e: any) { proxy.$modal.msgError(e.message || '扩展属性校验失败'); return }
  }
  const f = skuForm.value
  skuSaving.value = true
  try {
    const r: any = await specVariantItem({
      parentId: f.parentId,
      specification: skuIdentityAttrs.value.length ? skuSpecPreview.value : f.specification,
      productSize: f.productSize,
      packageSpec: f.packageSpec,
      printingReq: f.printingReq,
      extAttrs: f.extAttrs || {}
    } as any)
    const created = r?.data || r
    proxy.$modal.msgSuccess(created?.itemCode ? `已保存SKU：${created.itemCode}` : '保存成功')
    skuOpen.value = false
    getList()
  } catch { /* 错误提示由 request 拦截器统一处理 */ }
  finally { skuSaving.value = false }
}

async function submitForm() {
  const valid = await new Promise<boolean>(resolve =>
    proxy.$refs['formRef'].validate((v: boolean) => resolve(v))
  )
  if (!valid) return
  // 扩展属性必填校验（ExtAttrForm 内部按 schema.required 校验）
  if (extAttrFormRef.value) {
    try { await extAttrFormRef.value.validate() }
    catch (e: any) { proxy.$modal.msgError(e.message || '扩展属性校验失败'); return }
  }
  syncItemTypeName()
  if (form.value.itemId != undefined) {
    updateItem(form.value).then(() => { proxy.$modal.msgSuccess('修改成功'); open.value = false; getList() })
  } else {
    addItem(form.value).then(() => { proxy.$modal.msgSuccess('新增成功'); open.value = false; getList() })
  }
}

function handleEnableChange(row: any) {
  const newVal = row.enableFlag
  const text = newVal === '1' ? '启用' : '停用'
  proxy.$modal.confirm(`确认要${text}"${row.itemName}"吗？`).then(() => {
    updateItem({ itemId: row.itemId, enableFlag: newVal } as any).then(() => proxy.$modal.msgSuccess(`${text}成功`))
  }).catch(() => {
    row.enableFlag = newVal === '1' ? '0' : '1'
    getList()
  })
}

function handleDelete(row?: MdItem) {
  const itemIds = row?.itemId || ids.value
  proxy.$modal.confirm('是否确认删除物料编号为"' + itemIds + '"的数据项？').then(() => delItem(itemIds)).then(() => { getList(); proxy.$modal.msgSuccess('删除成功') }).catch(() => {})
}

function handleExport() {
  proxy.download('mes/md/item/export', { ...queryParams.value }, `item_${new Date().getTime()}.xlsx`)
}

loadTree()
loadAttrMap()
getList()
</script>

<style scoped>
.item-thumb { width: 40px; height: 40px; border-radius: 4px; }
.item-thumb-empty { color: #c0c4cc; }
/* 物料编码完整展示：不省略，超长自动换行 */
:deep(.code-cell .cell) {
  white-space: normal !important;
  word-break: break-all;
  overflow: hidden;
  text-overflow: clip;
}
/* 扩展属性完整展示：属性项多行换行，不被全局 ellipsis 截断 */
:deep(.attr-cell .cell) {
  white-space: normal !important;
  word-break: break-all;
  overflow: visible;
  text-overflow: clip;
  line-height: 1.5;
  padding-top: 6px;
  padding-bottom: 6px;
}
.item-code-text { word-break: break-all; }
.variant-tag { margin-left: 4px; }
:deep(.el-form-item__label) { padding-right: 16px !important; }
/* SKU 弹窗扩展属性：占满内容区，避免 label 与多行控件垂直居中错位 */
:deep(.sku-ext-attr-item .el-form-item__content) { display: block; line-height: normal; }
.field-hint { font-size: 12px; color: var(--el-text-color-secondary); line-height: 1.5; padding: 2px 0 8px; }
</style>
