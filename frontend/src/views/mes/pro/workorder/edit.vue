<template>
  <div class="app-container wo-edit">
    <div class="page-head">
      <div class="head-left">
        <el-button icon="ArrowLeft" @click="goBack">返回</el-button>
        <span class="page-title">{{ pageTitle }}</span>
        <el-tag v-if="form.workorderCode" size="small" type="success">{{ form.workorderCode }}</el-tag>
      </div>
      <div class="head-right" v-if="!pageReadonly">
        <el-button @click="goBack">取 消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保 存</el-button>
      </div>
    </div>

    <el-alert v-if="mode !== 'view' && status !== 'PREPARE'" type="info" :closable="false" show-icon
      style="margin-bottom:12px"
      title="工单已开工，本页只读；如需调整单据，请到采购单/加工单页面操作" />

    <el-tabs v-model="activeTab">
      <el-tab-pane label="主工单" name="base">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" :disabled="pageReadonly">
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="工单编码" prop="workorderCode">
                <el-input v-model="form.workorderCode" placeholder="请输入" :disabled="mode === 'edit' || mode === 'view'">
                  <template #append v-if="mode === 'add' || mode === 'copy'">
                    <el-switch v-model="autoGen" size="small" @change="onAutoGen" />
                  </template>
                </el-input>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="工单名称" prop="workorderName">
                <el-input v-model="form.workorderName" placeholder="请输入" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="工单类型">
                <el-radio-group v-model="form.workorderType">
                  <el-radio value="SELF">自制</el-radio>
                  <el-radio value="OUTSOURCE">外协</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="产品" prop="productId">
                <el-input :model-value="productLabel" readonly placeholder="请选择产品">
                  <template #append><el-button icon="Search" @click="itemRef?.open()" :disabled="pageReadonly" /></template>
                </el-input>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="工艺路线" prop="routeProductId">
                <el-select v-model="routeProductId" placeholder="请选择" style="width:100%" filterable @change="onRouteChange">
                  <el-option v-for="r in routeOptions" :key="r.routeId"
                    :label="r._routeName" :value="r.routeId" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="负责人" prop="ownerId">
                <el-select v-model="form.ownerId" filterable remote clearable :remote-method="searchOwners"
                  :loading="ownerLoading" placeholder="请选择" style="width:100%" @change="onOwnerChange">
                  <el-option v-for="u in ownerOptions" :key="u.userId" :label="u.nickName || u.userName" :value="u.userId" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="计划数量" prop="quantity">
                <el-input-number v-model="form.quantity" :min="1" readonly style="width:100%" />
                <div class="tip-block">计划数量取自销售订单，此处只读；如需调整请联系业务修改订单</div>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="需求日期" prop="requestDate">
                <el-date-picker v-model="form.requestDate" type="date" value-format="YYYY-MM-DD HH:mm:ss" style="width:100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="客户订单号">
                <el-input v-model="form.clientOrderCode" placeholder="客户PO号" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="8">
              <el-form-item label="产品尺寸">
                <el-input v-model="form.productSize" placeholder="如254*127*330mm" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="订单类型">
                <el-select v-model="form.orderType" style="width:100%">
                  <el-option v-for="d in orderTypeOptions" :key="d.dictValue" :label="d.dictLabel" :value="d.dictValue" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="来源销售订单">
                <el-input v-if="mode !== 'copy'" v-model="form.sourceCode" readonly placeholder="自动带入" />
                <el-input v-else :model-value="sourceOrderLabel" readonly placeholder="点击选择销售订单行"
                  style="cursor:pointer" @click="openOrderPicker">
                  <template #append>
                    <el-button icon="Search" @click.stop="openOrderPicker" />
                    <el-button v-if="form.sourceCode || form.salesOrderLineId" icon="Close" @click.stop="clearOrderLink" />
                  </template>
                </el-input>
              </el-form-item>
            </el-col>
          </el-row>
          <template v-if="productionAttrs.length">
            <el-divider content-position="left">
              生产属性
              <el-button v-if="!pageReadonly" type="primary" size="small" icon="MagicStick"
                :loading="aiExtractLoading" style="margin-left:8px" @click="aiExtractAttrs(false)">AI 智能提取</el-button>
            </el-divider>
            <ExtAttrForm :schema="productionSchema" v-model="form.lineAttrs" :readonly="pageReadonly" scope="PRODUCTION" :columns="3" sortable />
          </template>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="印刷要求">
                <el-input v-model="form.printingReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="如1色满版黑印刷" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="工艺要求">
                <el-input v-model="form.craftReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="如覆膜、烫金、压纹" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="包装要求">
                <el-input v-model="form.packageReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="如250个/箱,贴唛头" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="发货要求">
                <el-input v-model="form.shippingReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="分批发货、指定物流" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="工艺流程">
                <el-input v-model="form.processFlow" type="textarea" :autosize="{ minRows: 2 }" readonly
                  placeholder="按工序自动生成" />
                <div class="tip-block">由工艺路线的工序节点自动生成，只读；切换工艺路线或增删工序时自动刷新</div>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :autosize="{ minRows: 2 }" /></el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="24">
              <el-form-item label="产品图片">
                <image-upload v-model="form.productImage" :limit="1" :disabled="pageReadonly" class="img-100" />
                <span class="tip">导出采购单/加工单时作为单据底部图片</span>
              </el-form-item>
            </el-col>
          </el-row>

          <template v-if="productAttrs.length">
            <el-divider content-position="left">产品属性</el-divider>
            <ExtAttrForm ref="extAttrRef" :schema="attrSchema" v-model="form.lineAttrs" :readonly="pageReadonly" scope="PRODUCT" :columns="3" sortable />
          </template>
        </el-form>

        <el-divider content-position="left">工艺路线与工序（开单配置）</el-divider>
        <WorkorderRouteEditor v-model="routeProcesses" :process-options="processOptions"
          :config="routeConfig" :owner-leader="ownerLeaderDefault"
          :readonly="pageReadonly" />
      </el-tab-pane>

      <el-tab-pane name="docs">
        <template #label>
          单据配置
          <el-badge v-if="docCount" :value="docCount" class="doc-badge" />
        </template>

        <!-- 订单与生产摘要条：吸附在单据配置页顶部，开单时不必来回切回主工单对照 -->
        <div class="doc-summary">
          <div class="doc-summary-head" @click="summaryOpen = !summaryOpen">
            <span class="ds-title">订单与生产摘要</span>
            <span class="ds-brief">{{ summaryBrief }}</span>
            <el-button link type="primary" size="small" :icon="summaryOpen ? 'ArrowUp' : 'ArrowDown'">
              {{ summaryOpen ? '收起' : '展开' }}
            </el-button>
          </div>
          <div v-show="summaryOpen" class="doc-summary-body">
            <el-descriptions :column="4" size="small" border>
              <el-descriptions-item label="产品名称" :span="2">{{ form.productName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="产品尺寸">{{ form.productSize || '-' }}</el-descriptions-item>
              <el-descriptions-item label="数量">{{ qtyLabel }}</el-descriptions-item>
              <el-descriptions-item label="订单类型">{{ orderTypeLabel }}</el-descriptions-item>
              <el-descriptions-item label="客户订单号">{{ form.clientOrderCode || '-' }}</el-descriptions-item>
              <el-descriptions-item label="需求日期">{{ (form.requestDate || '').slice(0, 10) || '-' }}</el-descriptions-item>
              <el-descriptions-item label="工单负责人">{{ form.ownerName || '-' }}</el-descriptions-item>
              <el-descriptions-item v-if="productionAttrItems.length" label="生产属性" :span="4">
                <div class="attr-inline">
                  <span v-for="it in productionAttrItems" :key="it.key" class="attr-inline-item">
                    <span class="attr-inline-label">{{ it.label }}</span>{{ it.value }}
                  </span>
                </div>
              </el-descriptions-item>
              <el-descriptions-item label="印刷要求" :span="2">{{ form.printingReq || '-' }}</el-descriptions-item>
              <el-descriptions-item label="工艺要求" :span="2">{{ form.craftReq || '-' }}</el-descriptions-item>
              <el-descriptions-item label="包装要求" :span="2">{{ form.packageReq || '-' }}</el-descriptions-item>
              <el-descriptions-item label="发货要求" :span="4">{{ form.shippingReq || '-' }}</el-descriptions-item>
            </el-descriptions>
          </div>
        </div>

        <div class="doc-toolbar" v-if="!pageReadonly">
          <el-button type="primary" icon="MagicStick" @click="openDocSync">按工序配置同步单据</el-button>
          <span class="tip">按工序的开单类型自动补采购单/加工单，「分切」工序自动补分切单；已移除工序的草稿明细可一并删除，供应商变更仅提示</span>
        </div>
        <WorkorderDocPanel v-model:purchase-docs="purchaseDocs" v-model:process-docs="processDocs"
          :process-options="routeProcesses" :product-size="form.productSize" :printing-req="form.printingReq"
          :shipping-req="form.shippingReq"
          :production-attrs="productionSchema" :line-attrs="form.lineAttrs"
          :context="docContext" :readonly="pageReadonly" />
      </el-tab-pane>
    </el-tabs>

    <ItemSelect ref="itemRef" @onSelected="onProductSelected" />

    <DocSyncDialog v-model="docSyncOpen" :plan="docSyncPlan" @confirm="confirmDocSync" />

    <el-dialog title="选择销售订单明细行" v-model="orderPickerOpen" width="860px" append-to-body>
      <el-alert title="默认展示当前来源订单及同产品明细行；可转数量为 0 的行不可选择" type="info" :closable="false" show-icon style="margin-bottom:12px" />
      <el-form inline>
        <el-form-item label="销售订单">
          <el-select v-model="pickerOrderId" filterable remote clearable :remote-method="searchOrders" :loading="orderLoading"
            placeholder="输入订单号搜索" style="width:360px" @change="onPickerOrderChange">
            <el-option v-for="o in orderOptions" :key="o.orderId" :label="o.orderCode + ' — ' + (o.clientName || o.orderName || '')" :value="o.orderId" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-table :data="pickerLines" size="small" border highlight-current-row @row-click="pickOrderLine" style="cursor:pointer">
        <el-table-column label="产品" prop="productName" min-width="160" :show-overflow-tooltip="true" />
        <el-table-column label="订单数" prop="quantity" width="90" align="center" />
        <el-table-column label="已转" prop="quantityProduced" width="90" align="center" />
        <el-table-column label="可转" prop="quantityConvertible" width="90" align="center" />
        <el-table-column label="交期" prop="requestDate" width="150" align="center" :show-overflow-tooltip="true" />
      </el-table>
      <el-empty v-if="pickerOrderId && !pickerLines.length" description="该订单暂无可转明细行" :image-size="60" />
      <template #footer><el-button @click="orderPickerOpen = false">取 消</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, nextTick, getCurrentInstance } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  createWorkorderFull, updateWorkorderFull, getWorkorderFullDetail, getWorkorderCopyTemplate,
  genWorkorderCode, listWorkorderBom, extractProductionAttrs
} from '@/api/mes/pro/workorderFull'
import { listOrder, getOrderDetail } from '@/api/mes/sal/order'
import { listRouteProduct, getRouteProduct, resolveRouteProduct } from '@/api/mes/pro/routeproduct'
import { listRoute, getRouteProdAttrSchema } from '@/api/mes/pro/proroute'
import { listRouteProcessByRouteId } from '@/api/mes/pro/routeprocess'
import { listRouteProductBomByRouteId } from '@/api/mes/pro/routeproductbom'
import { listAllProcess } from '@/api/mes/pro/process'
import { listUserOptions } from '@/api/system/user'
import { getItem } from '@/api/mes/md/item'
import { getEffAttrSchema } from '@/api/mes/md/attr'
import { getDicts } from '@/api/system/dict/data'
import useUserStore from '@/store/modules/user'
import ItemSelect from '@/components/itemSelect/single.vue'
import ExtAttrForm from '@/components/ExtAttrForm/index.vue'
import WorkorderRouteEditor from './components/WorkorderRouteEditor.vue'
import WorkorderDocPanel from './components/WorkorderDocPanel.vue'
import DocSyncDialog from './components/DocSyncDialog.vue'
import { buildDocSyncPlan, applyDocSyncPlan, resolveRollWidthSpec, resolveProductionAttr, type DocSyncPlan } from './docSync'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const router = useRouter()

const mode = ref<'add' | 'edit' | 'view' | 'copy'>('add')
const workorderId = ref<number | null>(null)
const activeTab = ref('base')
const submitting = ref(false)
const autoGen = ref(true)

const formRef = ref()
const extAttrRef = ref()
const itemRef = ref()

const ownerOptions = ref<any[]>([])
const ownerLoading = ref(false)
const routeOptions = ref<any[]>([])
const processOptions = ref<any[]>([])
const routeProcesses = ref<any[]>([])
const attrSchema = ref<any[]>([])
/** 生产属性 schema 按工艺路线配置（路线未配置时后端回退产品分类） */
const productionSchema = ref<any[]>([])
const orderTypeOptions = ref<any[]>([])
/** 当前选中的工艺路线ID（下拉选项为全部可用路线，与产品无关） */
const routeProductId = ref<number | null>(null)
/** 当前产品已建立的「产品+路线」绑定（用于路线切换时回填绑定ID） */
const itemRouteBindings = ref<any[]>([])

const purchaseDocs = ref<any[]>([])
const processDocs = ref<any[]>([])
/** 加载时的工序ID快照：用于识别本次被移除的工序 */
const loadedProcessIds = ref<Set<number>>(new Set())
/** 单据同步确认弹窗 */
const docSyncOpen = ref(false)
const docSyncPlan = ref<DocSyncPlan | null>(null)
const bomRows = ref<any[]>([])
// 复制模式下选择目标销售订单行
const orderPickerOpen = ref(false)
const orderOptions = ref<any[]>([])
const orderLoading = ref(false)
const pickerOrderId = ref<number | null>(null)
const pickerOrder = ref<any>(null)
const pickerLines = ref<any[]>([])
/** 当前工单已关联的来源订单，保证搜索时始终保留在候选中 */
const currentSourceOrder = ref<any>(null)
const routeConfig = reactive<any>({ productName: '', deliveryAddress: '', orderDate: today(), purchaser: '' })
/** 单据配置页「选择工序生成单据」用的上下文（产品/单位/下单日期/申购人/送货地址） */
const docContext = computed(() => ({
  productName: routeConfig.productName || form.productName || '',
  unitOfMeasure: form.unitOfMeasure,
  unitName: form.unitName,
  orderDate: routeConfig.orderDate,
  purchaser: routeConfig.purchaser || '',
  deliveryAddress: routeConfig.deliveryAddress || ''
}))

function today() {
  const d = new Date()
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0')
}

/** 统一为 yyyy-MM-dd HH:mm:ss：销售明细行交期是 yyyy-MM-dd，工单需求日期要求带时分秒 */
function normalizeDateTime(v: any): string | null {
  if (!v) return null
  const s = String(v)
  return s.length === 10 ? s + ' 00:00:00' : s
}

/** 印刷要求合并值「材质；印刷」，与后端 joinMaterialPrinting 保持一致 */
function joinMaterialPrinting(material?: string | null, printingMode?: string | null) {
  return [material, printingMode].map(v => String(v ?? '').trim()).filter(Boolean).join('；')
}

const form = reactive<any>({
  workorderCode: null, workorderName: null, workorderType: 'SELF', orderSource: 'MANUAL',
  productId: null, productCode: null, productName: null, productSpc: null,
  unitOfMeasure: 'PCS', unitName: '个', quantity: 1, status: 'PREPARE',
  clientOrderCode: null, orderType: null, productSize: null, printingReq: null, craftReq: null,
  packageReq: null, shippingReq: null, processFlow: null, productImage: null, lineAttrs: {},
  requestDate: null, remark: null, ownerId: null, ownerName: null,
  sourceCode: null, salesOrderLineId: null, routeProductId: null
})

const rules = {
  workorderCode: [{ required: true, message: '编码不能为空', trigger: 'blur' }],
  workorderName: [{ required: true, message: '名称不能为空', trigger: 'blur' }],
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  ownerId: [{ required: true, message: '请选择工单负责人', trigger: 'change' }],
  quantity: [{ required: true, message: '数量不能为空', trigger: 'blur' }],
  // 未绑定产品的路线以负 recordId 作为临时选项，校验以当前选中值为准
  routeProductId: [{
    required: true,
    trigger: 'change',
    validator: (_rule: any, _value: any, callback: any) => {
      if (routeProductId.value) callback()
      else callback(new Error('请选择工艺路线'))
    }
  }]
}

const readonly = computed(() => mode.value === 'view')
/** 工单状态：PREPARE-待生产，其余（PRODUCING/COMPLETED/CLOSED/CANCEL）视为已开工或已结束 */
const status = computed(() => String(form.status || 'PREPARE').toUpperCase())
/** 非待生产工单：本页整体只读，单据请到采购单/加工单页面维护 */
const pageReadonly = computed(() => readonly.value || status.value !== 'PREPARE')
const pageTitle = computed(() => {
  if (mode.value === 'add') return '新增生产工单'
  if (mode.value === 'copy') return '复制生产工单'
  return mode.value === 'edit' ? '编辑生产工单' : '查看生产工单'
})
const productLabel = computed(() => (form.productName ? `${form.productName} (${form.productCode || ''})` : ''))
const sourceOrderLabel = computed(() => {
  if (!form.sourceCode) return ''
  return form.salesOrderLineId ? `${form.sourceCode} · ${form.productName || ''}` : form.sourceCode
})
const docCount = computed(() => purchaseDocs.value.length + processDocs.value.length)
/** 单据配置页顶部的「订单与生产摘要条」展开状态（默认展开，可收起） */
const summaryOpen = ref(true)
const qtyLabel = computed(() => `${Number(form.quantity || 0)}${form.unitName || form.unitOfMeasure || ''}`)
const orderTypeLabel = computed(() => {
  const t = orderTypeOptions.value.find((d: any) => d.dictValue === form.orderType)
  return t?.dictLabel || form.orderType || '-'
})
/** 收起态的摘要（一行速览，保证收起后仍能对上单据） */
const summaryBrief = computed(() => [
  form.productName || '-',
  form.productSize || '',
  qtyLabel.value,
  orderTypeLabel.value,
  form.clientOrderCode || ''
].filter(Boolean).join(' · '))
/** 按属性域拆分，未配置则不展示对应版块 */
const productAttrs = computed(() => (attrSchema.value || []).filter((a: any) => (a.attrScope || 'PRODUCT') === 'PRODUCT'))
const productionAttrs = computed(() => (productionSchema.value || []).filter((a: any) => a.attrScope === 'PRODUCTION'))
/** 摘要条用的生产属性「标签:值」对（行内换行展示，规则与 ExtAttrForm 的只读展示一致） */
const productionAttrItems = computed(() => {
  const values = form.lineAttrs || {}
  return (productionAttrs.value || []).map((a: any) => {
    const raw = values[a.attrCode]
    const widget = a.widgetType || a.attrType || 'TEXT'
    let val = '-'
    if (raw !== null && raw !== undefined && raw !== '') {
      if (widget === 'BOOL') val = raw === true || raw === '1' || raw === 1 ? '是' : '否'
      else if (Array.isArray(raw)) val = raw.join('、')
      else val = String(raw)
    }
    return {
      key: a.attrCode,
      label: (a.attrName || '') + (a.attrUnit ? `(${a.attrUnit})` : ''),
      value: val
    }
  })
})

// ─────────── 生产属性 AI 抽取 ───────────

/** AI 抽取中 */
const aiExtractLoading = ref(false)
/** 销售订单预填完成后，等生产属性 schema 就绪再自动抽取一次 */
const pendingAutoExtract = ref(false)

/** 抽取来源：印刷/包装/发货/备注原文 */
function aiExtractSources() {
  return {
    printingReq: form.printingReq || '',
    packageReq: form.packageReq || '',
    shippingReq: form.shippingReq || '',
    remark: form.remark || ''
  }
}

/** 调后端 AI 从要求原文提取生产属性；auto=true 时不弹错误/空结果提示 */
async function aiExtractAttrs(auto = false) {
  if (pageReadonly.value || !productionAttrs.value.length || aiExtractLoading.value) return
  const sources = aiExtractSources()
  if (!Object.values(sources).some((v: any) => String(v || '').trim())) {
    if (!auto) ElMessage.warning('请先填写印刷要求、包装要求、发货要求或备注')
    return
  }
  aiExtractLoading.value = true
  try {
    const res: any = await extractProductionAttrs({
      ...sources,
      attrs: productionAttrs.value.map((a: any) => ({
        attrCode: a.attrCode,
        attrName: a.attrName,
        attrUnit: a.attrUnit,
        widgetType: a.widgetType || a.attrType,
        optionsJson: a.optionsJson
      }))
    })
    const extracted = res.data || {}
    const codes = Object.keys(extracted).filter((k: string) => {
      const v = extracted[k]
      return v !== null && v !== undefined && v !== '' && !(Array.isArray(v) && !v.length)
    })
    if (!codes.length) {
      if (!auto) ElMessage.info('未从要求文本中提取到匹配的生产属性')
      return
    }
    form.lineAttrs = { ...(form.lineAttrs || {}) }
    codes.forEach((k: string) => { form.lineAttrs[k] = extracted[k] })
    ElMessage.success(`已提取 ${codes.length} 项生产属性，请核对`)
  } catch {
    // 错误提示由 request 响应拦截器统一弹出，这里只结束 loading
  } finally {
    aiExtractLoading.value = false
  }
}

/** 标记待自动抽取：schema 已就绪则立即执行，否则等 productionAttrs 出现再执行 */
function markPendingAutoExtract() {
  pendingAutoExtract.value = true
  if (productionAttrs.value.length) runPendingAutoExtract()
}

function runPendingAutoExtract() {
  pendingAutoExtract.value = false
  nextTick(() => aiExtractAttrs(true))
}

watch(productionAttrs, (list: any[]) => {
  if (pendingAutoExtract.value && list.length) runPendingAutoExtract()
})

/** 工艺流程：由工序节点自动生成（新增/编辑一致）；切换工艺路线、增删工序都会刷新，页面只读 */
function syncProcessFlow() {
  form.processFlow = routeProcesses.value.map((p: any) => p.processName).filter(Boolean).join('-')
}
watch(routeProcesses, syncProcessFlow, { deep: true })

/**
 * 工序默认负责人兜底：工单已选负责人、而该工序没配负责人时，用工作单负责人赋值。
 * 外协工序同样需要内部负责人（对外由供应商做，但厂内仍要有人跟单/报工确认）。
 */
function applyOwnerDefaultLeader() {
  const ownerId = form.ownerId
  if (!ownerId || !routeProcesses.value.length) return
  const u = ownerOptions.value.find((x: any) => x.userId === ownerId)
  routeProcesses.value.forEach((p: any) => {
    if (!p) return
    // 已手工指派给别人的工序不覆盖
    if (p.defaultLeaderId && p.defaultLeaderId !== ownerId) return
    p.defaultLeaderId = ownerId
    // 姓名快照可能先到后到（用户列表异步），缺了再补，别覆盖已有快照
    if (!p.defaultLeaderName) p.defaultLeaderName = u?.userName || form.ownerName || null
    if (!p.defaultLeaderNick) p.defaultLeaderNick = u?.nickName || form.ownerName || null
  })
}
// 选/换工单负责人：先记住负责人姓名（后端 ownerName 也靠这个字段），再把空着的工序默认负责人补齐
function onOwnerChange(ownerId: any) {
  const u = ownerOptions.value.find((x: any) => x.userId === ownerId)
  form.ownerName = u ? (u.nickName || u.userName) : null
  nextTick(applyOwnerDefaultLeader)
}
// 选/换工单负责人：把空着的工序默认负责人补齐
watch(() => form.ownerId, () => nextTick(applyOwnerDefaultLeader))
/** 工序默认负责人兜底数据：新增工序行时由子组件直接带出（外协工序同样需要内部负责人） */
const ownerLeaderDefault = computed(() => {
  if (!form.ownerId) return null
  const u = ownerOptions.value.find((x: any) => x.userId === form.ownerId)
  return {
    id: form.ownerId,
    name: u?.userName || form.ownerName || null,
    nick: u?.nickName || form.ownerName || null
  }
})

onMounted(() => {
  const id = route.query.workorderId ? Number(route.query.workorderId) : null
  const sourceId = route.query.sourceWorkorderId ? Number(route.query.sourceWorkorderId) : null
  mode.value = (route.query.mode as any) || (id ? 'edit' : 'add')
  workorderId.value = id
  loadProcessOptions()
  loadAllRoutes()
  routeConfig.purchaser = useUserStore().name || ''
  getDicts('mes_source_order_type').then((r: any) => { orderTypeOptions.value = r.data || [] })
  searchOwners('')
  if (mode.value === 'copy' && sourceId) loadCopyTemplate(sourceId)
  else if (id) loadDetail(id)
  else initFromSalesOrder()
  if (mode.value === 'add') {
    // 新增工单默认自动生成编码，关闭开关后可手动输入
    genWorkorderCode().then((r: any) => { form.workorderCode = r.data })
  } else if (mode.value === 'copy' && !form.workorderCode) {
    form.workorderCode = ''
  }
})

function loadProcessOptions() {
  listAllProcess().then((r: any) => { processOptions.value = r.data || [] })
}

function initFromSalesOrder() {
  const q = route.query
  if (!q.sourceOrderCode && !q.productId) return
  form.sourceCode = (q.sourceOrderCode as string) || null
  form.clientOrderCode = (q.clientOrderCode as string) || null
  form.salesOrderLineId = q.salesOrderLineId ? Number(q.salesOrderLineId) : null
  form.quantity = q.quantity ? Number(q.quantity) : 1
  form.requestDate = normalizeDateTime(q.requestDate)
  if (q.orderType) form.orderType = q.orderType as string
  if (q.productId) {
    onProductSelected({
      itemId: Number(q.productId), itemCode: q.productCode, itemName: q.productName,
      specification: q.productSpc, unitOfMeasure: q.unitOfMeasure, unitName: q.unitName
    })
    return
  }
  if (q.sourceOrderCode) loadSalesOrderPrefill(q.sourceOrderCode as string, form.salesOrderLineId)
}

/** 按销售订单预填工单：产品/路线/名称/交期/尺寸/印刷/包装/发货/备注/图片 */
async function loadSalesOrderPrefill(orderCode: string, lineId: number | null) {
  try {
    const res: any = await listOrder({ pageNum: 1, pageSize: 10, orderCode } as any)
    const order = (res.rows || []).find((o: any) => o.orderCode === orderCode) || (res.rows || [])[0]
    if (!order) return
    const detail: any = await getOrderDetail(order.orderId)
    const lines = detail.data?.lines || []
    let line = lineId ? lines.find((l: any) => l.lineId === lineId) : null
    if (!line) line = lines.find((l: any) => Number(l.quantityConvertible ?? l.quantity ?? 0) > 0) || lines[0]
    if (!line) return
    form.sourceCode = order.orderCode
    form.orderSource = 'SALES_ORDER'
    form.clientId = order.clientId
    form.clientCode = order.clientCode
    form.clientName = order.clientName
    form.clientOrderCode = order.clientOrderCode
    form.salesperson = order.salesperson
    // 订单类型取销售订单的源订单类型（ERP 采购单原类型：新单/翻单/异常单/打样）
    form.orderType = order.sourceOrderType || form.orderType || null
    form.salesOrderLineId = line.lineId
    // 计划数量默认取销售订单该产品的数量（可转数量不足时仍以订单数量为准，保存时再按可转量校验）
    form.quantity = Number(line.quantity ?? line.quantityConvertible) || 1
    form.requestDate = normalizeDateTime(line.requestDate || order.requestDate)
    form.productSize = line.productSize || line.productSpc || null
    // 印刷要求 = 销售明细的 材质；印刷；工艺要求单独带出
    form.printingReq = joinMaterialPrinting(line.material, line.printingMode) || line.printingReq || null
    form.craftReq = line.processTxt || null
    form.packageReq = line.packageReq || null
    // ERP 采购单没有结构化发货/补充说明字段，这两块在订单备注里以标题块存在，按标题提取
    form.shippingReq = line.shippingReq || extractRemarkSection(order.remark, '包装和出货要求')
    form.remark = line.remark || order.productionRemark
      || extractRemarkSection(order.remark, '订单补充说明') || order.remark || null
    form.workorderName = (line.mesProductName || line.productName || '') + '-' + order.orderCode
    if (line.productId) {
      const item: any = (await getItem(line.productId)).data
      await onProductSelected({
        itemId: line.productId,
        itemCode: line.productCode,
        itemName: line.mesProductName || line.productName || item?.itemName,
        specification: line.productSpc,
        unitOfMeasure: line.unitOfMeasure,
        unitName: line.unitName,
        imageUrl: item?.imageUrl
      }, true)
    }
    await prefillRouteFromLine(line, order)
    // 销售订单预填完成：等生产属性 schema 就绪后自动做一次 AI 提取
    markPendingAutoExtract()
  } catch (e) {
    // 预填失败不阻塞手工开单
  }
}

/** 从订单备注中按标题提取一个区块（如“包装和出货要求：xxx / 订单补充说明：xxx”） */
function extractRemarkSection(text: any, label: string): string | null {
  if (!text) return null
  const lines = String(text).split(/\r?\n/)
  const idx = lines.findIndex((l: string) => l.replace(/^[\s　]+/, '').startsWith(label))
  if (idx < 0) return null
  const first = lines[idx].replace(/^[^：:]*[：:]\s*/, '')
  const out: string[] = first ? [first] : []
  for (let i = idx + 1; i < lines.length; i++) {
    const t = lines[i].trim()
    if (/^[^\s：:]{2,16}[：:]/.test(t)) break
    if (t) out.push(t)
  }
  return out.join('\n').trim() || null
}

/** 预填销售明细的工艺路线与工序；路线不属于当前产品时按默认重新解析 */
async function prefillRouteFromLine(line: any, order: any) {
  const routeProductIdValue = line.routeProductId || null
  let routeId = null
  if (routeProductIdValue) {
    const rp: any = await getRouteProduct(routeProductIdValue)
    routeId = rp.data?.routeId || null
  }
  if (!routeId) {
    const r: any = await resolveRouteProduct({
      itemId: line.productId, orderType: order?.orderType || form.orderType,
      outsourceFlag: order?.outsourceFlag, packageFlag: order?.packageFlag
    })
    if (r.data?.matched) routeId = r.data.routeId
  }
  if (!routeId) return
  await selectRoute(routeId)
}

function loadDetail(id: number) {
  getWorkorderFullDetail(id).then((r: any) => {
    const d = r.data || {}
    Object.assign(form, d.workorder || {})
    form.requestDate = normalizeDateTime(form.requestDate)
    if (!form.lineAttrs) form.lineAttrs = {}
    // 已保存的是「产品+路线」绑定ID，需解析回路线ID用于下拉回显
    if (form.routeProductId) {
      getRouteProduct(form.routeProductId).then((rp: any) => {
        routeProductId.value = rp.data?.routeId || null
        loadProductionSchema(routeProductId.value, form.productId)
      })
    } else {
      loadProductionSchema(null, form.productId)
    }
    routeProcesses.value = normalizeRouteRows(d.routeProcesses || [])
    bomRows.value = d.bomList || []
    routeConfig.productName = form.productName || ''
    routeConfig.orderDate = today()
    loadSchema(form.productId)
    onProductSelected({
      itemId: form.productId, itemCode: form.productCode, itemName: form.productName,
      unitOfMeasure: form.unitOfMeasure, unitName: form.unitName
    }, true)
    purchaseDocs.value = (d.purchaseDocs || []).map((x: any, i: number) => ({
      ...x.order,
      // 稳定 key：删除单据后按下标复用时不会串卡片
      __docKey: 'p-' + (x.order?.orderId ?? i),
      // 回显字段对齐：后端行是 quantityOrdered，单据卡片绑定的是 quantity
      lines: (x.lines || []).map((l: any) => ({ ...l, quantity: l.quantity ?? l.quantityOrdered ?? 0 }))
    }))
    processDocs.value = (d.processDocs || []).map((x: any, i: number) => ({
      ...x,
      __docKey: 'o-' + (x.orderId ?? i),
      lines: x.processLines || [],
      issueLines: x.issueLines || []
    }))
    // 记录加载时的工序快照，供同步时识别“本次删除的工序”
    loadedProcessIds.value = new Set(
      routeProcesses.value.map((p: any) => Number(p.processId)).filter((id: number) => !!id)
    )
    // 工序没配负责人的，用工作单负责人兜底
    applyOwnerDefaultLeader()
  })
}

/** 复制模板：加载源工单定义层数据，清空单号并自动生成新编码 */
function loadCopyTemplate(sourceId: number) {
  getWorkorderCopyTemplate(sourceId).then((r: any) => {
    const d = r.data || {}
    Object.assign(form, d.workorder || {})
    form.workorderId = null
    form.workorderCode = ''
    form.status = 'PREPARE'
    form.requestDate = normalizeDateTime(form.requestDate)
    if (!form.lineAttrs) form.lineAttrs = {}
    if (form.routeProductId) {
      getRouteProduct(form.routeProductId).then((rp: any) => {
        routeProductId.value = rp.data?.routeId || null
        loadProductionSchema(routeProductId.value, form.productId)
      })
    } else {
      loadProductionSchema(null, form.productId)
    }
    routeProcesses.value = normalizeRouteRows(d.routeProcesses || [])
    bomRows.value = d.bomList || []
    routeConfig.productName = form.productName || ''
    routeConfig.orderDate = today()
    loadSchema(form.productId)
    onProductSelected({
      itemId: form.productId, itemCode: form.productCode, itemName: form.productName,
      unitOfMeasure: form.unitOfMeasure, unitName: form.unitName
    }, true)
    purchaseDocs.value = (d.purchaseDocs || []).map((x: any, i: number) => ({
      ...x.order,
      // 稳定 key：删除单据后按下标复用时不会串卡片
      __docKey: 'p-' + (x.order?.orderId ?? i),
      // 回显字段对齐：后端行是 quantityOrdered，单据卡片绑定的是 quantity
      lines: (x.lines || []).map((l: any) => ({ ...l, quantity: l.quantity ?? l.quantityOrdered ?? 0 }))
    }))
    processDocs.value = (d.processDocs || []).map((x: any, i: number) => ({
      ...x,
      __docKey: 'o-' + (x.orderId ?? i),
      lines: x.processLines || [],
      issueLines: x.issueLines || []
    }))
    // 记录加载时的工序快照，供同步时识别“本次删除的工序”
    loadedProcessIds.value = new Set(
      routeProcesses.value.map((p: any) => Number(p.processId)).filter((id: number) => !!id)
    )
    applyOwnerDefaultLeader()
    genWorkorderCode().then((res: any) => {
      form.workorderCode = res.data
      autoGen.value = true
    })
  })
}

function onAutoGen(flag: boolean) {
  if (flag) genWorkorderCode().then((r: any) => { form.workorderCode = r.data })
  else form.workorderCode = ''
}

// ─────────── 复制模式：选择目标销售订单行 ───────────

/** 打开选择器：无需先清除，自动定位并回显当前来源订单 */
async function openOrderPicker() {
  orderPickerOpen.value = true
  pickerLines.value = []
  if (!orderOptions.value.length) await searchOrders('')
  const code = form.sourceCode
  if (!code) return
  let current = orderOptions.value.find((o: any) => o.orderCode === code)
  if (!current) {
    const r: any = await listOrder({ pageNum: 1, pageSize: 10, orderCode: code } as any)
    current = (r.rows || [])[0]
    if (current) orderOptions.value = [current, ...orderOptions.value]
  }
  if (current) {
    currentSourceOrder.value = current
    pickerOrderId.value = current.orderId
    onPickerOrderChange(current.orderId)
  }
}

/** 支持按订单号或客户名称搜索；当前来源订单始终保留在候选中 */
async function searchOrders(keyword: string) {
  orderLoading.value = true
  try {
    const kw = keyword || undefined
    const [c1, c2, c3, c4]: any[] = await Promise.all([
      listOrder({ pageNum: 1, pageSize: 30, orderCode: kw, status: 'CONFIRMED' } as any),
      listOrder({ pageNum: 1, pageSize: 30, orderCode: kw, status: 'PRODUCING' } as any),
      kw ? listOrder({ pageNum: 1, pageSize: 30, clientName: kw, status: 'CONFIRMED' } as any) : Promise.resolve({ rows: [] }),
      kw ? listOrder({ pageNum: 1, pageSize: 30, clientName: kw, status: 'PRODUCING' } as any) : Promise.resolve({ rows: [] })
    ])
    const map = new Map<number, any>()
    ;[c1, c2, c3, c4].forEach((r: any) => (r.rows || []).forEach((o: any) => map.set(o.orderId, o)))
    if (currentSourceOrder.value && !map.has(currentSourceOrder.value.orderId)) {
      map.set(currentSourceOrder.value.orderId, currentSourceOrder.value)
    }
    orderOptions.value = Array.from(map.values())
  } finally {
    orderLoading.value = false
  }
}

function onPickerOrderChange(orderId: number) {
  pickerOrder.value = orderOptions.value.find((o: any) => o.orderId === orderId) || null
  pickerLines.value = []
  if (!orderId) return
  getOrderDetail(orderId).then((r: any) => {
    const all = r.data?.lines || []
    const sameProduct = all.filter((l: any) => l.productId === form.productId)
    const base = sameProduct.length ? sameProduct : all
    // 可转数量大的排前面；0 可转行保留展示用于核对来源，但点击不可选
    pickerLines.value = [...base].sort((a: any, b: any) =>
      Number(b.quantityConvertible || 0) - Number(a.quantityConvertible || 0))
    if (!all.length) ElMessage.info('该订单暂无明细行')
  })
}

/** 清除销售订单关联：复制为手工工单 */
function clearOrderLink() {
  form.sourceCode = null
  form.salesOrderLineId = null
  form.orderSource = 'MANUAL'
  purchaseDocs.value.forEach((d: any) => { d.sourceOrderCode = form.clientOrderCode })
  processDocs.value.forEach((d: any) => { d.sourceOrderCode = form.clientOrderCode })
  ElMessage.info('已清除销售订单关联，将作为手工工单保存')
}

function pickOrderLine(line: any) {
  const convertible = Number(line.quantityConvertible || 0)
  if (convertible <= 0) {
    ElMessage.warning('该明细行已无可转数量，请选择其他行')
    return
  }
  const o = pickerOrder.value || {}
  form.sourceCode = o.orderCode || form.sourceCode
  form.salesOrderLineId = line.lineId
  form.orderSource = 'SALES_ORDER'
  if (o.clientId) {
    form.clientId = o.clientId
    form.clientCode = o.clientCode
    form.clientName = o.clientName
  }
  if (o.clientOrderCode) form.clientOrderCode = o.clientOrderCode
  if (o.salesperson) form.salesperson = o.salesperson
  if (!form.quantity || Number(form.quantity) > convertible) form.quantity = convertible
  if (line.requestDate) form.requestDate = normalizeDateTime(line.requestDate)
  // 单据来源订单号随新销售订单同步
  purchaseDocs.value.forEach((d: any) => { d.sourceOrderCode = form.clientOrderCode })
  processDocs.value.forEach((d: any) => { d.sourceOrderCode = form.clientOrderCode })
  orderPickerOpen.value = false
  ElMessage.success('已关联销售订单行，可继续微调数量、交期与单据')
}

async function onProductSelected(row: any, keepRoute = false) {
  if (!row) return
  form.productId = row.itemId
  form.productCode = row.itemCode
  form.productName = row.itemName
  routeConfig.productName = row.itemName
  form.productSpc = row.specification
  form.unitOfMeasure = row.unitOfMeasure
  form.unitName = row.unitName
  if (!form.productImage && row.imageUrl) form.productImage = row.imageUrl
  loadSchema(row.itemId)
  if (!routeOptions.value.length) await loadAllRoutes()
  await loadItemRouteBindings(row.itemId)
  if (keepRoute) {
    await loadProductionSchema(routeProductId.value, row.itemId)
    return
  }
  // 切换产品只重新选中该产品关联的路线；无关联时保留当前路线，仅按新产品刷新工序与 BOM
  const availableBound = itemRouteBindings.value.filter((b: any) =>
    routeOptions.value.some((o: any) => o.routeId === b.routeId))
  const associated = availableBound.find((b: any) => b.isDefault === 'Y') || availableBound[0]
  if (associated) {
    await selectRoute(associated.routeId)
  } else if (routeProductId.value) {
    form.routeProductId = null
    await loadRouteProcesses(routeProductId.value)
    await loadProductionSchema(routeProductId.value, row.itemId)
  } else {
    routeProcesses.value = []
    await loadProductionSchema(null, row.itemId)
  }
}

function loadSchema(productId: number) {
  attrSchema.value = []
  if (!productId) return
  getItem(productId).then((r: any) => {
    const item = r.data
    if (item?.itemTypeId) getEffAttrSchema(item.itemTypeId).then((s: any) => { attrSchema.value = s.data || [] })
  })
}

/** 生产属性 schema：按工单所选工艺路线；未选路线时按产品分类回退（与后端口径一致） */
async function loadProductionSchema(routeId?: number | null, productId?: number | null) {
  const pid = productId ?? form.productId
  productionSchema.value = []
  if (!pid) return
  try {
    if (routeId) {
      const r: any = await getRouteProdAttrSchema(routeId, pid)
      productionSchema.value = r.data || []
    } else {
      const item: any = (await getItem(pid)).data
      if (!item?.itemTypeId) return
      const s: any = await getEffAttrSchema(item.itemTypeId)
      productionSchema.value = (s.data || []).filter((a: any) => a.attrScope === 'PRODUCTION')
    }
    pruneLineAttrs()
  } catch {
    productionSchema.value = []
  }
}

/** 切换路线后清理不属于当前 schema 的扩展属性键，避免无效值随工单保存 */
function pruneLineAttrs() {
  if (!productionSchema.value.length || !form.lineAttrs) return
  // 产品属性 schema 未加载完成时跳过，避免把产品属性值误删
  if (!attrSchema.value.length) return
  const allowed = new Set<string>([
    ...productAttrs.value.map((a: any) => a.attrCode),
    ...productionSchema.value.map((a: any) => a.attrCode)
  ].filter(Boolean))
  Object.keys(form.lineAttrs).forEach((k) => { if (!allowed.has(k)) delete form.lineAttrs[k] })
}

/** 加载全部可用工艺路线（下拉选项与产品无关，切换产品不重建列表） */
function loadAllRoutes() {
  return listRoute({ pageSize: 1000 }).then((rtRes: any) => {
    routeOptions.value = (rtRes.rows || []).map((rt: any) => ({
      routeId: rt.routeId,
      routeCode: rt.routeCode,
      _routeName: rt.routeName || rt.routeCode || ('路线#' + rt.routeId)
    }))
  })
}

/** 加载当前产品已建立的「产品+路线」绑定 */
function loadItemRouteBindings(itemId: number) {
  itemRouteBindings.value = []
  if (!itemId) return Promise.resolve()
  return listRouteProduct({ itemId, pageSize: 100 }).then((rpRes: any) => {
    itemRouteBindings.value = rpRes.rows || []
  })
}

/** 当前产品已关联该路线则返回绑定记录ID，未关联返回 null（保存时后端自动建立关联） */
function bindingIdOf(routeId: number | null): number | null {
  if (!routeId) return null
  const b = itemRouteBindings.value.find((x: any) => x.routeId === routeId)
  return b ? b.recordId : null
}

/** 选中路线：同步绑定ID并按路线装载工序与 BOM */
async function selectRoute(routeId: number) {
  if (!routeId || !routeOptions.value.some((o: any) => o.routeId === routeId)) return
  routeProductId.value = routeId
  form.routeProductId = bindingIdOf(routeId)
  await loadRouteProcesses(routeId)
  await loadProductionSchema(routeId, form.productId)
}

function onRouteChange(routeId: number) {
  selectRoute(routeId)
}

/** 按路线加载工序与 BOM（开单页与销售订单预填共用） */
async function loadRouteProcesses(routeId: number) {
  if (!routeId) return
  const res: any = await listRouteProcessByRouteId(routeId)
  const list = res.data || []
  routeProcesses.value = normalizeRouteRows(list.map((p: any, i: number) => ({
    ...p, routeId, orderNum: i + 1, docType: 'PROCESS',
    // 工序数量默认 0：按工序生成的单据只有用户在此版块填了数量才带值，避免默认带满工单计划量
    planQty: 0, unitPrice: 0, expectedDate: routeConfig.orderDate
  })))
  // 切路线后工序全换：没配负责人的先用工作单负责人兜底
  applyOwnerDefaultLeader()
  loadBomRows(routeId, form.productId)
}

function getProcessName(pid: number) {
  const p = processOptions.value.find((i: any) => i.processId === pid) || routeProcesses.value.find((i: any) => i.processId === pid)
  return p ? p.processName : pid
}

/** 加载路线BOM + 产品BOM，作为工单物料明细提交 */
function loadBomRows(routeId: number, itemId: number) {
  if (!routeId || !itemId) return
  const pids = new Set(routeProcesses.value.map((p: any) => p.processId))
  Promise.all([
    listRouteProductBomByRouteId(routeId),
    listWorkorderBom({ itemId, pageSize: 999 })
  ]).then(([rb, pb]: any[]) => {
    const rows = (rb.data || [])
      .filter((b: any) => b.productId === itemId && pids.has(b.processId))
      .map((b: any) => ({
        processId: b.processId, processName: getProcessName(b.processId),
        itemId: b.itemId, itemCode: b.itemCode, itemName: b.itemName,
        unitOfMeasure: b.unitOfMeasure, unitName: b.unitName,
        itemOrProduct: b.itemOrProduct || 'RAW', quantityMode: 'PER_UNIT',
        bomSource: 'PROCESS', scrapRate: b.scrapRate || 0, quantity: b.quantity || 0
      }))
    const existing = new Set(rows.map((r: any) => r.itemId))
    const prod = (pb.rows || [])
      .filter((p: any) => !existing.has(p.bomItemId))
      .map((p: any) => ({
        processId: null, processName: '产品级原料',
        itemId: p.bomItemId, itemCode: p.bomItemCode, itemName: p.bomItemName,
        unitOfMeasure: p.unitOfMeasure, unitName: p.unitName,
        itemOrProduct: 'RAW', quantityMode: 'PER_UNIT', bomSource: 'PRODUCT',
        scrapRate: p.scrapRate || 0, quantity: p.quantity || 0
      }))
    bomRows.value = [...rows, ...prod]
  })
}

function searchOwners(kw: string) {
  ownerLoading.value = true
  // keyword 同时匹配登录账号与昵称；默认加载 50 条，避免员工排在 20 名后看不到
  listUserOptions({ keyword: kw || undefined, status: '0', pageNum: 1, pageSize: 50 })
    .then((r: any) => { ownerOptions.value = r.rows || []; applyOwnerDefaultLeader() })
    .finally(() => { ownerLoading.value = false })
}

/** 按工序配置同步单据：计算差异 → 弹窗确认 → 应用到页面数据（保存时才落库） */
function openDocSync() {
  const plan = buildDocSyncPlan({
    routeProcesses: routeProcesses.value,
    purchaseDocs: purchaseDocs.value,
    processDocs: processDocs.value,
    loadedProcessIds: loadedProcessIds.value,
    ctx: {
      productName: routeConfig.productName || form.productName,
      unitOfMeasure: form.unitOfMeasure,
      unitName: form.unitName,
      orderDate: routeConfig.orderDate,
      purchaser: routeConfig.purchaser || '',
      deliveryAddress: routeConfig.deliveryAddress,
      rollWidthSpec: resolveRollWidthSpec(productionSchema.value, form.lineAttrs),
      orderMaterial: resolveProductionAttr(productionSchema.value, form.lineAttrs, 'ORDER_MATERIAL', '订单材质')
    }
  })
  if (plan.isEmpty) {
    ElMessage.info('单据与当前工序配置一致，无需同步')
    return
  }
  docSyncPlan.value = plan
  docSyncOpen.value = true
}

function confirmDocSync() {
  if (!docSyncPlan.value) return
  const res = applyDocSyncPlan(docSyncPlan.value, purchaseDocs.value, processDocs.value)
  purchaseDocs.value = res.purchaseDocs
  processDocs.value = res.processDocs
  docSyncOpen.value = false
  docSyncPlan.value = null
  activeTab.value = 'docs'
  ElMessage.success(
    `同步完成：新增 ${res.addedLines} 行/新建 ${res.addedDocs} 张，删除 ${res.removedLines} 行/整单 ${res.removedDocs} 张`
  )
}

/** 单据配置校验：明细数量必填（>0），单据表头必填项齐全 */
function validateDocs(): boolean {
  for (const doc of purchaseDocs.value) {
    const title = doc.docTitle || '采购单'
    if (!doc.vendorId) { ElMessage.warning(`采购单「${title}」请选择供应商`); activeTab.value = 'docs'; return false }
    if (!(doc.lines || []).length) { ElMessage.warning(`采购单「${title}」至少需要一行明细`); activeTab.value = 'docs'; return false }
    const bad = (doc.lines || []).findIndex((l: any) => Number(l.quantity || 0) <= 0)
    if (bad >= 0) {
      ElMessage.warning(`采购单「${title}」第 ${bad + 1} 行数量为 0，请填写实际采购数量后再保存`)
      activeTab.value = 'docs'
      return false
    }
  }
  for (const doc of processDocs.value) {
    const slitting = String(doc.sourceType || '').toUpperCase() === 'SLITTING'
    const title = doc.docTitle || (slitting ? '分切单' : '加工单')
    const inside = String(doc.supplierType || '').toUpperCase() === 'INSIDE'
    if (!inside && !doc.vendorId) {
      ElMessage.warning(`${slitting ? '分切单' : '加工单'}「${title}」请选择${slitting ? '分切商' : '加工商'}`)
      activeTab.value = 'docs'
      return false
    }
    if (!(doc.lines || []).length) {
      ElMessage.warning(`${slitting ? '分切单' : '加工单'}「${title}」至少需要一行工序`)
      activeTab.value = 'docs'
      return false
    }
    const badLine = (doc.lines || []).findIndex((l: any) => Number(l.planQty || 0) <= 0)
    if (badLine >= 0) {
      ElMessage.warning(`${slitting ? '分切单' : '加工单'}「${title}」第 ${badLine + 1} 行数量为 0，请填写实际外发数量后再保存`)
      activeTab.value = 'docs'
      return false
    }
  }
  return true
}

/** 工序行口径归一：外协＝厂商加工，不占厂内机台（免机台），避免历史数据在外协行上显示"需机台" */
function normalizeRouteRows(rows: any[]): any[] {
  return (rows || []).map((r: any) => {
    if (r && r.isOutsource === '1' && r.needWorkstation !== '0') {
      return { ...r, needWorkstation: '0', defaultWorkstationId: null, defaultWorkstationCode: null, defaultWorkstationName: null }
    }
    return r
  })
}

/** 工序配置校验：外协/采购工序必须有供应商（否则单据同步不出供应商，外协收货也无从对账） */
function validateRouteProcesses(): boolean {
  const bad = (routeProcesses.value || []).find((p: any) => p.isOutsource === '1' && !p.vendorId)
  if (bad) {
    ElMessage.warning(`工序「${bad.processName || ''}」是外协/采购，请先选择供应商`)
    activeTab.value = 'base'
    return false
  }
  return true
}

function submit() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (!routeProcesses.value.length) { ElMessage.warning('请选择工艺路线或添加工序'); return }
    if (!validateRouteProcesses()) return
    if (!validateDocs()) return
    const payload = {
      workorder: {
        ...form,
        requestDate: normalizeDateTime(form.requestDate),
        // 未绑定路线时留空，由后端按所选工序的 routeId 自动建立绑定
        routeProductId: form.routeProductId || null
      },
      bomList: bomRows.value,
      paramList: [],
      routeProcesses: routeProcesses.value,
      purchaseDocs: purchaseDocs.value.map((d: any) => ({ ...d, lines: d.lines || [] })),
      processDocs: processDocs.value.map((d: any) => ({
        ...d,
        lines: d.lines || [],
        // 分切单带母卷发料明细；其他单据为空数组，后端按空忽略
        issueLines: (d.issueLines || []).filter((l: any) => l.itemId)
      }))
    }
    submitting.value = true
    const isCreate = mode.value === 'add' || mode.value === 'copy'
    const call = isCreate
      ? createWorkorderFull(payload)
      : updateWorkorderFull(workorderId.value as number, payload)
    call.then((res: any) => {
      if (!isCreate) {
        // 编辑态保存后留在本页（主表单与单据配置共用一个保存按钮，不用再提示下一步）
        ElMessage.success('保存成功')
        return
      }
      const newId = res?.data?.workorderId
      if (!newId) {
        ElMessage.success('保存成功')
        return
      }
      // 新增/复制保存后就地转为编辑态：留在本页继续配单据，不跳回列表
      workorderId.value = newId
      form.workorderId = newId
      mode.value = 'edit'
      router.replace({ path: route.path, query: { workorderId: newId, mode: 'edit' } })
      ElMessage.success('保存成功')
      loadDetail(newId)
    }).catch(() => {}).finally(() => { submitting.value = false })
  })
}

function goBack() { router.push({ path: '/mes/pro/workorder' }) }
</script>

<style scoped>
.wo-edit { padding-bottom: 40px; }
.page-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.head-left { display: flex; align-items: center; gap: 10px; }
.page-title { font-size: 16px; font-weight: 600; }
.tip { color: #909399; font-size: 12px; margin-left: 8px; }
.tip-block { color: #909399; font-size: 12px; line-height: 1.6; }
/* el-tabs__content 默认 overflow:hidden，会让内部 position:sticky 完全失效（摘要条无法吸顶） */
:deep(.el-tabs__content) { overflow: visible; }
/* 单据配置页顶部的订单与生产摘要条：吸附顶部，可收起 */
.doc-summary { position: sticky; top: 0; z-index: 6; margin-bottom: 10px;
  background: var(--el-bg-color, #fff); border: 1px solid var(--el-border-color-lighter); border-radius: 4px; }
.doc-summary-head { display: flex; align-items: center; gap: 10px; padding: 6px 10px; cursor: pointer; user-select: none; }
.doc-summary-head .ds-title { font-weight: 600; font-size: 13px; white-space: nowrap; }
.doc-summary-head .ds-brief { flex: 1; min-width: 0; color: #606266; font-size: 12px;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.doc-summary-body { padding: 0 10px 10px; }
.doc-summary-body :deep(.el-descriptions__label) { width: 84px; }
/* 生产属性：标签+值行内排列，一行放不下自动换行（比逐条竖排紧凑很多） */
.attr-inline { display: flex; flex-wrap: wrap; column-gap: 18px; row-gap: 0; }
.attr-inline-item { font-size: 12px; line-height: 1.9; white-space: nowrap; }
.attr-inline-label { color: #909399; margin-right: 2px; }
.attr-inline-label::after { content: '：'; }
.doc-badge { margin-left: 6px; }
.doc-toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; }
.img-100 :deep(.el-upload--picture-card),
.img-100 :deep(.el-upload-list--picture-card .el-upload-list__item) { width: 100px !important; height: 100px !important; }
.img-100 :deep(.el-upload--picture-card) { line-height: 100px; }
:deep(.el-form-item__label) { padding-right: 16px !important; }
</style>
