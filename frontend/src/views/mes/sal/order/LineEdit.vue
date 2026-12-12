<template>
  <el-dialog :title="title" v-model="showFlag" width="760px" append-to-body :close-on-click-modal="false" @close="onClose">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="基本信息" name="basic">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
          <el-row>
            <el-col :span="16">
              <el-form-item label="产品" prop="productName">
                <el-input v-model="form.productName" placeholder="请选择产品" readonly>
                  <template #append><el-button icon="Search" @click="itemSelectRef?.open()" /></template>
                </el-input>
                <el-button link type="primary" size="small" @click="openSpecDialog">按规格建档</el-button>
                <el-button link type="primary" size="small" @click="skuPickerVisible = true">选择/新增 SKU</el-button>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="订单数量" prop="quantity">
                <el-input-number v-model="form.quantity" :min="0" :precision="2" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="8">
              <el-form-item label="单价" prop="unitPrice">
                <el-input-number v-model="form.unitPrice" :min="0" :precision="4" style="width:100%" @change="calcAmount" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="行金额" prop="lineAmount">
                <el-input-number v-model="form.lineAmount" :min="0" :precision="2" style="width:100%" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="间距" prop="spacing">
                <el-input v-model="form.spacing" placeholder="如7.5cm" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="8">
              <el-form-item label="产品尺寸" prop="productSize">
                <el-input v-model="form.productSize" placeholder="如200*100*150mm" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="行交期" prop="requestDate">
                <el-date-picker v-model="form.requestDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="16">
              <el-form-item label="工艺路线">
                <el-select v-model="form.routeProductId" clearable placeholder="留空则转工单时手选" style="width:100%" @change="onRouteChange">
                  <el-option v-for="r in routeOptions" :key="r.recordId"
                    :label="r._routeName + ' — ' + r.itemName" :value="r.recordId">
                    <span>{{ r._routeName }} — {{ r.itemName }}</span>
                    <el-tag v-if="r.isDefault === 'Y'" size="small" type="success" style="margin-left:6px">默认</el-tag>
                  </el-option>
                </el-select>
                <div v-if="routeBlocked" style="color:#f56c6c;font-size:12px;line-height:1.4">{{ routeBlockMsg }}</div>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="12">
              <el-form-item label="材质" prop="material">
                <el-input v-model="form.material" type="textarea" :autosize="{ minRows: 2 }" placeholder="如白牛皮300克" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="印刷" prop="printingMode">
                <el-input v-model="form.printingMode" type="textarea" :autosize="{ minRows: 2 }" placeholder="如1色满版黑印刷" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="24">
              <el-form-item label="工艺" prop="processTxt">
                <el-input v-model="form.processTxt" type="textarea" :autosize="{ minRows: 2 }" placeholder="如覆膜、烫金、压纹" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="12">
              <el-form-item label="绳料规格" prop="ropeSpec">
                <el-input v-model="form.ropeSpec" placeholder="如红色圆纸绳" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="包装要求" prop="packageReq">
                <el-input v-model="form.packageReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="如500个/箱,贴唛头" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row>
            <el-col :span="24">
              <el-form-item label="发货要求" prop="shippingReq">
                <el-input v-model="form.shippingReq" type="textarea" :autosize="{ minRows: 2 }" placeholder="发货要求" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="备注" prop="remark">
            <el-input v-model="form.remark" type="textarea" :autosize="{ minRows: 2 }" />
          </el-form-item>
        </el-form>
      </el-tab-pane>
      <el-tab-pane label="扩展属性" name="extAttr">
        <!-- 生产属性按工艺路线配置，订单明细阶段只维护产品属性；生产属性在工单页按路线填 -->
        <ExtAttrForm ref="extAttrFormRef" :schema="effAttrSchema" v-model="form.lineAttrs" scope="PRODUCT" />
      </el-tab-pane>
    </el-tabs>
    <template #footer>
      <el-button type="primary" :disabled="routeBlocked" @click="confirm">确 定</el-button>
      <el-button @click="showFlag = false">取 消</el-button>
    </template>
    <ItemSelect ref="itemSelectRef" @onSelected="onProductSelected" />
    <SkuPickerDialog v-model="skuPickerVisible" title="销售订单选择/新增 SKU" @selected="onSkuPicked" />
  </el-dialog>

  <el-dialog v-model="specVisible" title="按规格建档" width="680px" append-to-body :close-on-click-modal="false">
    <el-form :model="specForm" label-width="100px">
      <el-row>
        <el-col :span="12">
          <el-form-item label="产品大类" required>
            <el-select v-model="specForm.parentId" filterable placeholder="选择 SPU" style="width:100%" @change="onSpuChange">
              <el-option v-for="spu in spuOptions" :key="spu.itemId" :label="spu.itemName" :value="spu.itemId" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="规格描述" required>
            <el-input v-model="specForm.specification" placeholder="如 白牛皮300克+白牛色扁纸绳+平口提手" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-row>
        <el-col :span="12"><el-form-item label="产品尺寸"><el-input v-model="specForm.productSize" placeholder="如 254*127*330mm" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="印刷要求"><el-input v-model="specForm.printingReq" /></el-form-item></el-col>
      </el-row>
      <el-row>
        <el-col :span="12"><el-form-item label="装箱规格"><el-input v-model="specForm.packageSpec" placeholder="如 250个/箱" /></el-form-item></el-col>
        <el-col :span="12"><el-form-item label="单位"><el-input v-model="specForm.unitName" disabled /></el-form-item></el-col>
      </el-row>
      <el-alert type="info" :closable="false" show-icon title="系统按产品大类+规格指纹自动查重，已存在则直接复用。" />
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="specSaving" @click="submitSpec">确 定</el-button>
      <el-button @click="specVisible = false">取 消</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts" name="SalOrderLineEdit">
import ItemSelect from '@/components/itemSelect/single.vue'
import SkuPickerDialog from '@/components/SkuPickerDialog/index.vue'
import ExtAttrForm from '@/components/ExtAttrForm/index.vue'
import { ElMessage } from 'element-plus'
import { getItem, listItem, specVariantItem } from '@/api/mes/md/item'
import { getEffAttrSchema } from '@/api/mes/md/attr'
import { listRouteProduct, resolveRouteProduct } from '@/api/mes/pro/routeproduct'
import { listRoute } from '@/api/mes/pro/proroute'
import type { SalOrderLine } from '@/types'
import type { MdItemTypeAttr } from '@/types/api/mes/md/attr'

const props = defineProps<{
  modelValue: boolean
  line: SalOrderLine | null
  orderType?: string
  outsourceFlag?: string
  packageFlag?: string
}>()
const emit = defineEmits<{
  'update:modelValue': [v: boolean]
  confirm: [line: SalOrderLine]
}>()

const showFlag = ref(props.modelValue)
watch(() => props.modelValue, (v: boolean) => { showFlag.value = v; if (v) initForm() })
watch(showFlag, (v: boolean) => emit('update:modelValue', v))

const itemSelectRef = ref()
const extAttrFormRef = ref()
const title = ref('新增明细行')
const activeTab = ref('basic')
const effAttrSchema = ref<MdItemTypeAttr[]>([])
const routeOptions = ref<any[]>([])
const routeBlocked = ref(false)
const routeBlockMsg = ref('')
// 异步请求序号: 快速切换产品/弹窗重开时丢弃过期响应, 防止旧产品路线污染当前行
let routeReqSeq = 0
// 扩展属性(schema/快照)加载序号, 同理防止旧产品属性覆盖当前行
let attrReqSeq = 0
const form = reactive<SalOrderLine>({})
const specVisible = ref(false)
const skuPickerVisible = ref(false)
const specSaving = ref(false)
const spuOptions = ref<any[]>([])
const specForm = reactive<any>({ parentId: null, specification: '', productSize: '', printingReq: '', packageSpec: '', unitName: '' })
const rules = {
  productName: [{ required: true, message: '请选择产品', trigger: 'change' }],
  quantity: [{ required: true, message: '订单数量不能为空', trigger: 'blur' }],
  unitPrice: [{ required: true, message: '单价不能为空', trigger: 'blur' }],
  lineAmount: [{ required: true, message: '行金额不能为空（单价×数量自动计算）', trigger: 'change' }]
}

function initForm() {
  routeReqSeq++ // 使上一产品的在途响应作废
  attrReqSeq++
  routeOptions.value = []
  routeBlocked.value = false
  routeBlockMsg.value = ''
  effAttrSchema.value = []
  const src = props.line
  title.value = src && src.lineId ? '修改明细行' : '新增明细行'
  activeTab.value = 'basic'
  Object.assign(form, {
    lineId: null, productId: null, productCode: null, productName: null, mesProductName: null, productSpc: null,
    unitOfMeasure: null, unitName: null, quantity: undefined, unitPrice: undefined, lineAmount: undefined,
    spacing: null, productSize: null, material: null, printingMode: null, processTxt: null,
    printingReq: null, ropeSpec: null, packageReq: null,
    shippingReq: null, routeProductId: null, routeCode: null, routeName: null,
    requestDate: null, remark: null, lineAttrs: {}, lineNo: src?.lineNo
  }, src || {})
  // 编辑已有行：若带产品，按产品分类拉 schema + 回填扩展属性
  if (src?.productId) {
    // 编辑已有行不回填物料默认规格，避免覆盖用户/ERP 已填的产品尺寸、印刷、包装
    loadExtAttrsByProduct(src.productId, src.lineAttrs, false)
    // 已有路线选择(自动带出或手选)时只拉候选不重算, 保留原选择
    loadRouteOptions(!src.routeProductId)
  }
}

/** 拉产品绑定的路线候选, 并按头维度预览默认路线 */
async function loadRouteOptions(selectResolved = true) {
  routeBlocked.value = false
  routeBlockMsg.value = ''
  if (!form.productId) { routeOptions.value = []; return }
  const seq = ++routeReqSeq
  const itemId = form.productId
  try {
    const [bindRes, routeRes] = await Promise.all([
      listRouteProduct({ itemId, pageSize: 100 }),
      listRoute({ pageSize: 1000 })
    ])
    if (seq !== routeReqSeq || form.productId !== itemId || !showFlag.value) return
    const routeMap: Record<number, string> = {}
    ;(routeRes.rows || []).forEach((rt: any) => { routeMap[rt.routeId] = rt.routeName || rt.routeCode })
    const bound = (bindRes.rows || []).map((rp: any) => ({
      ...rp, _routeName: routeMap[rp.routeId] || ('路线#' + rp.routeId)
    }))
    const boundRouteIds = new Set(bound.map((rp: any) => rp.routeId))
    // 展示全部路线：未与产品绑定的以负 recordId 作为临时选项，保存订单时后端自动建立「产品+路线」绑定
    const unbound = (routeRes.rows || [])
      .filter((rt: any) => !boundRouteIds.has(rt.routeId))
      .map((rt: any) => ({
        recordId: -rt.routeId, routeId: rt.routeId, itemId,
        routeCode: rt.routeCode, _routeName: routeMap[rt.routeId] || ('路线#' + rt.routeId),
        itemName: form.productName, isDefault: 'N', __unbound: true
      }))
    routeOptions.value = [...bound, ...unbound]
    // 历史路线可能属于其它产品（如 ERP 接单换过产品），不在候选内视为孤儿路线：
    // 按当前产品重新解析默认路线，解析不到则清空，避免下拉直接显示 recordId
    const orphan = form.routeProductId != null
      && !routeOptions.value.some((o: any) => o.recordId === form.routeProductId)
    if (selectResolved || orphan) await applyResolvedRoute(seq, itemId)
  } catch {
    if (seq === routeReqSeq && form.productId === itemId && showFlag.value) {
      routeOptions.value = []
      ElMessage.error('工艺路线候选加载失败，请重试')
    }
  }
}

async function applyResolvedRoute(seq: number, itemId: number) {
  if (form.productId !== itemId) return
  const r = await resolveRouteProduct({
    itemId, orderType: props.orderType,
    outsourceFlag: props.outsourceFlag, packageFlag: props.packageFlag
  })
  if (seq !== routeReqSeq || form.productId !== itemId || !showFlag.value) return
  const d = r.data || {}
  if (d.hardBlocked) {
    routeBlocked.value = true
    routeBlockMsg.value = d.message || '该产品未配置含外发工序的工艺路线，请先在工艺路线主数据配置'
    form.routeProductId = null
    form.routeCode = null
    form.routeName = null
  } else if (d.matched && d.routeProductId) {
    form.routeProductId = d.routeProductId
    const hit = routeOptions.value.find((o: any) => o.recordId === d.routeProductId)
    if (hit) { form.routeCode = hit.routeCode || null; form.routeName = hit._routeName || null }
  } else {
    // 当前产品没有可用路线：清空历史孤儿路线
    form.routeProductId = null
    form.routeCode = null
    form.routeName = null
  }
}

function onRouteChange(recordId: number | undefined) {
  const hit = routeOptions.value.find((o: any) => o.recordId === recordId)
  form.routeCode = hit?.routeCode || null
  form.routeName = hit?._routeName || null
}

/** 选物料后拉详情：取 extAttrs（物料扩展属性快照）+ 按分类拉 schema */
function loadExtAttrsByProduct(itemId: number, snapshot?: Record<string, any>, applyDefaults = false) {
  const seq = ++attrReqSeq
  getItem(itemId).then(r => {
    if (seq !== attrReqSeq || form.productId !== itemId || !showFlag.value) return
    const item = r.data
    if (!item) return
    // 优先用传入快照（编辑已有行），否则用物料当前 extAttrs（新选料时快照）
    const hasSnapshot = !!(snapshot && Object.keys(snapshot).length)
    form.lineAttrs = hasSnapshot ? { ...snapshot } : { ...(item.extAttrs || {}) }
    // 新选产品时默认带出物料上维护的规格值（产品尺寸/印刷要求/装箱规格→包装要求），避免重复手输
    if (applyDefaults) {
      if (item.productSize) form.productSize = item.productSize
      // 物料档案的印刷要求描述 → 明细「印刷」
      if (item.printingReq) form.printingMode = item.printingReq
      if (item.packageSpec) form.packageReq = item.packageSpec
    }
    if (item.itemTypeId) {
      getEffAttrSchema(item.itemTypeId).then(s => {
        if (seq !== attrReqSeq || form.productId !== itemId || !showFlag.value) return
        effAttrSchema.value = s.data || []
      }).catch(() => { if (seq === attrReqSeq) ElMessage.error('扩展属性配置加载失败') })
    } else {
      effAttrSchema.value = []
    }
  }).catch(() => { if (seq === attrReqSeq && form.productId === itemId) ElMessage.error('物料详情加载失败') })
}

function openSpecDialog() {
  specForm.parentId = null
  specForm.specification = form.productSpc || ''
  specForm.productSize = form.productSize || ''
  specForm.printingReq = form.printingMode || form.printingReq || ''
  specForm.packageSpec = ''
  specForm.unitName = ''
  specVisible.value = true
  if (!spuOptions.value.length) {
    listItem({ parentIdFilter: 'spu', pageNum: 1, pageSize: 1000 } as any)
      .then((r: any) => { spuOptions.value = r.rows || [] })
  }
}

function onSpuChange(itemId: number) {
  const spu = spuOptions.value.find((s: any) => s.itemId === itemId)
  specForm.unitName = spu?.unitName || ''
}

function submitSpec() {
  if (!specForm.parentId) { ElMessage.warning('请选择产品大类'); return }
  if (!specForm.specification) { ElMessage.warning('请填写规格描述'); return }
  specSaving.value = true
  specVariantItem({
    parentId: specForm.parentId,
    specification: specForm.specification,
    productSize: specForm.productSize,
    printingReq: specForm.printingReq,
    packageSpec: specForm.packageSpec
  } as any).then((r: any) => {
    specVisible.value = false
    if (r.data) {
      onProductSelected(r.data)
      ElMessage.success('已关联产品：' + r.data.itemCode)
    }
  }).finally(() => { specSaving.value = false })
}

function onProductSelected(row: any) {
  const isNewLine = !form.productId
  form.productId = row.itemId
  form.productCode = row.itemCode
  form.mesProductName = row.itemName
  // 外部单（ERP/SRM）已带源产品名称时保留，只更新 MES 物料名称，避免覆盖采购单名称
  if (isNewLine || !form.productName) form.productName = row.itemName
  form.productSpc = row.specification
  form.unitOfMeasure = row.unitOfMeasure
  form.unitName = row.unitName
  // 立即清空旧产品路线, 避免候选加载窗口期内误提交跨产品路线
  form.routeProductId = null
  form.routeCode = null
  form.routeName = null
  if (row.itemId) {
    // 真正重新选产品时才带出物料默认规格
    loadExtAttrsByProduct(row.itemId, undefined, true)
    loadRouteOptions(true)
  }
}

/** SKU 选择器：已按规格查找/创建 SKU，直接作为订单行产品 */
function onSkuPicked(row: any) {
  skuPickerVisible.value = false
  if (!row) return
  onProductSelected(row)
  ElMessage.success(`已关联 SKU：${row.itemCode} ${row.itemName}`)
}
function calcAmount() {
  if (form.unitPrice != null && form.quantity != null) {
    form.lineAmount = Number((form.unitPrice * form.quantity).toFixed(2))
  }
}
/** 印刷要求合并值「材质；印刷」，保留给历史消费者（产品建档/旧接口） */
function joinMaterialPrinting(material?: string | null, printingMode?: string | null) {
  return [material, printingMode].map(v => String(v ?? '').trim()).filter(Boolean).join('；')
}
async function confirm() {
  if (!form.productName) { emit('update:modelValue', false); return }
  if (routeBlocked.value) { ElMessage.error(routeBlockMsg.value || '外发路线未配置'); return }
  // 扩展属性必填校验
  if (extAttrFormRef.value) {
    try { await extAttrFormRef.value.validate() }
    catch (e: any) { ElMessage.error(e.message || '扩展属性校验失败'); return }
  }
  calcAmount()
  form.printingReq = joinMaterialPrinting(form.material, form.printingMode) || form.printingReq
  emit('confirm', { ...form })
  showFlag.value = false
}
function onClose() { emit('update:modelValue', false) }
</script>
