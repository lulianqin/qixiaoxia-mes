<template>
  <el-dialog :title="title || '按规格选择/新增 SKU'" v-model="visible" width="720px" append-to-body @closed="reset">
    <el-form label-width="110px">
      <el-form-item label="产品大类" required>
        <el-select v-model="spuId" filterable clearable placeholder="选择 SPU 产品大类"
                   :loading="spuLoading" style="width:100%" @change="onSpuChange">
          <el-option v-for="s in spuOptions" :key="s.itemId"
                     :label="`${s.itemCode} ${s.itemName}`" :value="s.itemId" />
        </el-select>
      </el-form-item>

      <template v-if="identityAttrs.length">
        <el-form-item v-for="a in identityAttrs" :key="a.attrCode"
                      :label="a.attrName + (a.attrUnit ? `(${a.attrUnit})` : '')"
                      :required="a.required === '1'">
          <el-select :ref="(el: any) => setSelectRef(a.attrCode!, el)" v-model="values[a.attrCode!]"
                     filterable clearable allow-create default-first-option
                     :placeholder="`选择或直接输入${a.attrName}`" style="width:100%"
                     @change="blurSelect(a.attrCode!)">
            <el-option v-for="opt in optionsOf(a)" :key="opt" :label="opt" :value="opt" />
          </el-select>
        </el-form-item>
        <el-form-item label="规格预览">
          <el-input :model-value="preview" disabled placeholder="按规格维度自动生成" />
        </el-form-item>
        <el-form-item label="选项维护">
          <el-checkbox v-model="saveOptions">保存新选项到规格字典</el-checkbox>
          <div class="sku-picker-tip">
            不勾选：只创建/复用 SKU，不改变下拉选项；勾选：新输入的值会追加到该分类的规格选项。
          </div>
        </el-form-item>
      </template>

      <el-empty v-else-if="spuId"
                description="该产品大类未配置 SKU 规格维度，请直接在物料档案新增，或使用按名称新增" />
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!canSubmit" @click="confirm">确 定</el-button>
      <el-button @click="visible = false">取 消</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listItem, specVariantItem } from '@/api/mes/md/item'
import { getEffAttrSchema, listSpecOptions, saveSpecOptions } from '@/api/mes/md/attr'

const props = defineProps<{
  modelValue: boolean
  title?: string
}>()
const emit = defineEmits<{
  'update:modelValue': [v: boolean]
  selected: [item: any]
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v)
})

const spuLoading = ref(false)
const spuOptions = ref<any[]>([])
const spuId = ref<number | null>(null)
const spu = ref<any>(null)
const schema = ref<any[]>([])
const values = ref<Record<string, string>>({})
const saveOptions = ref(true)
const saving = ref(false)

/** 仅身份维度参与 SKU 唯一性；必填与否由 required 控制 */
const identityAttrs = computed(() =>
  (schema.value || []).filter(a => a.skuDimension === '1' && a.attrCode
    && (a.attrScope || 'PRODUCT') === 'PRODUCT'))

const canSubmit = computed(() => !!spuId.value && identityAttrs.value.length > 0
  && identityAttrs.value.every(a => a.required !== '1' || !!values.value[a.attrCode!]))

const preview = computed(() => identityAttrs.value
  .map(a => {
    const v = values.value[a.attrCode!]
    if (!v) return ''
    return a.attrUnit && !String(v).endsWith(a.attrUnit) ? `${v}${a.attrUnit}` : String(v)
  })
  .filter(Boolean)
  .join('/'))

watch(() => props.modelValue, (v: boolean) => {
  if (v) loadSpus()
})

function loadSpus() {
  if (spuOptions.value.length) return
  spuLoading.value = true
  listItem({ parentIdFilter: 'spu', pageNum: 1, pageSize: 1000 } as any)
    .then((r: any) => { spuOptions.value = r.rows || [] })
    .finally(() => { spuLoading.value = false })
}

function onSpuChange(id: number | null) {
  spuId.value = id
  spu.value = spuOptions.value.find(s => s.itemId === id) || null
  schema.value = []
  values.value = {}
  if (!id || !spu.value?.itemTypeId) return
  getEffAttrSchema(spu.value.itemTypeId).then((r: any) => {
    schema.value = r.data || []
    const defaults = spu.value?.extAttrs || {}
    const init: Record<string, string> = {}
    identityAttrs.value.forEach(a => { init[a.attrCode!] = defaults[a.attrCode!] || '' })
    values.value = init
  })
}

function optionsOf(attr: any): string[] {
  try {
    const arr = JSON.parse(attr.optionsJson || '[]')
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

/** 选完一个维度后主动收起该下拉，避免浮层遮挡下一个维度 */
const selectRefs: Record<string, any> = {}
function setSelectRef(code: string, el: any) {
  selectRefs[code] = el
}
function blurSelect(code: string) {
  setTimeout(() => selectRefs[code]?.blur?.(), 0)
}

async function saveNewOptions(item: any) {
  for (const a of identityAttrs.value) {
    const value = values.value[a.attrCode!]
    if (!value) continue
    const existingOptions = optionsOf(a)
    if (existingOptions.includes(value)) continue
    const typeId = a.itemTypeId || spu.value?.itemTypeId || item.itemTypeId
    if (!typeId || !a.attrId) continue
    const list = await listSpecOptions(typeId, a.attrId)
    const valuesList = (list.data || []).map((o: any) => o.optionValue)
    if (!valuesList.includes(value)) valuesList.push(value)
    await saveSpecOptions({
      itemTypeId: typeId,
      attrId: a.attrId,
      options: valuesList.map((v: string, i: number) => ({ optionValue: v, sortOrder: i, enableFlag: '1' }))
    })
  }
}

async function confirm() {
  if (!spuId.value) return
  const missing = identityAttrs.value.find(a => a.required === '1' && !values.value[a.attrCode!])
  if (missing) {
    ElMessage.warning(`请填写${missing.attrName}`)
    return
  }
  saving.value = true
  try {
    const res: any = await specVariantItem({
      parentId: spuId.value,
      extAttrs: { ...values.value }
    })
    const item = res?.data || res
    if (saveOptions.value) {
      try { await saveNewOptions(item) } catch { /* 选项保存失败不影响 SKU 创建 */ }
    }
    ElMessage.success(`已关联 SKU：${item.itemCode} ${item.itemName}`)
    emit('selected', item)
    visible.value = false
  } finally {
    saving.value = false
  }
}

function reset() {
  spuId.value = null
  spu.value = null
  schema.value = []
  values.value = {}
  saveOptions.value = true
}
</script>

<style scoped>
.sku-picker-tip {
  width: 100%;
  margin-top: 4px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.5;
}
</style>
