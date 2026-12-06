<template>
  <el-dialog v-model="open" title="手工建来料检验单" width="620px" append-to-body>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-row>
        <el-col :span="24">
          <el-form-item label="供应商" prop="vendorId">
            <el-select v-model="form.vendorId" placeholder="请选择供应商" filterable style="width: 100%" @change="onVendorChange">
              <el-option v-for="v in vendors" :key="v.vendorId" :label="v.vendorName" :value="v.vendorId" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="物料" prop="itemId">
            <el-select v-model="form.itemId" placeholder="输入编码/名称搜索物料" filterable remote :remote-method="searchItems"
              :loading="itemLoading" style="width: 100%" @change="onItemChange">
              <el-option v-for="it in items" :key="it.itemId" :label="`${it.itemCode} · ${it.itemName}`" :value="it.itemId" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="批次号">
            <el-input v-model="form.vendorBatch" placeholder="选填" maxlength="64" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="到货数量" prop="quantityReceived">
            <el-input-number v-model="form.quantityReceived" :min="0.01" :precision="2" :controls="false" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="备注">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" placeholder="选填" />
          </el-form-item>
        </el-col>
      </el-row>
      <div class="tip">未配置来料检验模板的物料会被拒绝；建单后可在入库单创建时自动关联复用。</div>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="submitting" @click="submit">确 定</el-button>
      <el-button @click="open = false">取 消</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts" name="IqcCreateDialog">
import { ref, getCurrentInstance } from 'vue'
import { manualIqc } from '@/api/mes/qc/iqc'
import { listAllVendor } from '@/api/mes/md/vendor'
import { listItem } from '@/api/mes/md/item'

const emit = defineEmits<{ (e: 'success'): void }>()
const { proxy } = getCurrentInstance() as any

const open = ref(false)
const submitting = ref(false)
const itemLoading = ref(false)
const formRef = ref()
const vendors = ref<any[]>([])
const items = ref<any[]>([])
const form = ref<any>({})

const rules = {
  vendorId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  itemId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  quantityReceived: [{ required: true, message: '请填写到货数量', trigger: 'blur' }]
}

function loadVendors() {
  listAllVendor().then((r: any) => { vendors.value = r.data || [] })
}

function searchItems(keyword: string) {
  itemLoading.value = true
  listItem({ pageNum: 1, pageSize: 50, itemName: keyword || undefined } as any).then((r: any) => {
    items.value = r.rows || []
  }).finally(() => { itemLoading.value = false })
}

function onVendorChange(vendorId: number) {
  const v = vendors.value.find((x: any) => x.vendorId === vendorId)
  form.value.vendorCode = v?.vendorCode
  form.value.vendorName = v?.vendorName
}

function onItemChange(itemId: number) {
  const it = items.value.find((x: any) => x.itemId === itemId)
  if (!it) return
  form.value.itemCode = it.itemCode
  form.value.itemName = it.itemName
  form.value.specification = it.specification
  form.value.unitOfMeasure = it.unitOfMeasure || it.unitName
}

function reset() {
  form.value = {}
  items.value = []
  loadVendors()
  searchItems('')
}

function show() {
  reset()
  open.value = true
}

function submit() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    manualIqc(form.value).then(() => {
      proxy.$modal.msgSuccess('检验单已创建')
      open.value = false
      emit('success')
    }).finally(() => { submitting.value = false })
  })
}

defineExpose({ open: show })
</script>

<style scoped lang="scss">
.tip {
  font-size: 12px;
  color: #909399;
  padding-left: 100px;
}
:deep(.el-form-item__label) { padding-right: 16px !important; }
</style>
