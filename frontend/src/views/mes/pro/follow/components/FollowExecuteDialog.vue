<template>
  <el-dialog
    v-model="visible"
    title="执行跟单任务"
    width="620px"
    append-to-body
    :close-on-click-modal="false"
    :before-close="handleClose"
    @close="onClose"
  >
    <el-descriptions :column="1" size="small" border class="mb12">
      <el-descriptions-item label="跟单编号">{{ task.followCode || '-' }}</el-descriptions-item>
      <el-descriptions-item label="生产工单">{{ task.workorderCode || '-' }}<span v-if="task.workorderName"> · {{ task.workorderName }}</span></el-descriptions-item>
      <el-descriptions-item label="任务标题">{{ task.title || '-' }}</el-descriptions-item>
      <el-descriptions-item label="执行要求">{{ task.requirement || '-' }}</el-descriptions-item>
    </el-descriptions>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="92px" @submit.prevent>
      <el-form-item v-if="task.needQty === 'Y'" label="进度数量" prop="progressQty">
        <el-input-number v-model="form.progressQty" :min="0" :precision="2" :step="1" style="width:200px" />
      </el-form-item>
      <el-form-item label="跟进说明" prop="description">
        <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit
          placeholder="如：首件已确认，生产正常" />
      </el-form-item>
      <el-form-item label="现场照片" :required="task.needPhoto === 'Y'">
        <el-upload
          action="#"
          list-type="picture-card"
          name="file"
          accept="image/png,image/jpeg"
          multiple
          v-model:file-list="fileList"
          :limit="MAX_IMAGES"
          :before-upload="beforeUpload"
          :http-request="doUpload"
          :on-exceed="onExceed"
          :on-error="onUploadError"
          :on-preview="previewImage"
        >
          <el-icon><Plus /></el-icon>
        </el-upload>
        <div class="field-hint">最多 {{ MAX_IMAGES }} 张，png/jpg，单张 ≤ {{ MAX_FILE_MB }}MB</div>
        <el-dialog v-model="previewVisible" title="预览" width="720px" append-to-body>
          <img :src="previewUrl" style="display:block;max-width:100%;margin:0 auto" />
        </el-dialog>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="uploading > 0 || submitting" @click="handleClose()">取 消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="uploading > 0" @click="submit">提交跟进</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, reactive, computed, getCurrentInstance } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { submitFollow } from '@/api/mes/pro/follow'
import { normalizeImageUrl } from '@/utils/image'
import request from '@/utils/request'

// 与手机端九宫格上限、单图大小保持一致
const MAX_IMAGES = 9
const MAX_FILE_MB = 10
const UPLOAD_URL = '/common/uploadMinio'
// 弱网下 10MB 图片给 30s（全局默认 10s 偏紧）
const UPLOAD_TIMEOUT_MS = 30000

const { proxy } = getCurrentInstance() as any
const emit = defineEmits(['success'])

const visible = ref(false)
const submitting = ref(false)
const uploading = ref(0)
const formRef = ref()
const task = ref<any>({})
const fileList = ref<any[]>([])
const previewVisible = ref(false)
const previewUrl = ref('')
const form = reactive<any>({
  progressQty: undefined as number | undefined,
  description: ''
})

const rules = computed(() => ({
  progressQty: task.value.needQty === 'Y'
    ? [{ required: true, message: '请填写进度数量', trigger: 'blur' }]
    : []
}))

function open(row: any) {
  task.value = row || {}
  form.progressQty = undefined
  form.description = ''
  fileList.value = []
  previewVisible.value = false
  visible.value = true
  formRef.value?.clearValidate()
}

function onClose() {
  formRef.value?.clearValidate()
  previewVisible.value = false
}

// 上传/提交中禁止关窗：在途请求完成后会回调到已重开的弹窗形成幻影图片
function handleClose(done?: () => void) {
  if (submitting.value) {
    proxy.$modal.msgWarning('跟单记录提交中，请稍候')
    return
  }
  if (uploading.value > 0) {
    proxy.$modal.msgWarning('图片仍在上传，请稍候')
    return
  }
  visible.value = false
  done?.()
}

// 纯校验：返回 false 时 el-upload 不会调用 http-request，计数只能放在 doUpload 里
function beforeUpload(file: File): boolean {
  const ext = (file.name.slice(file.name.lastIndexOf('.') + 1) || '').toLowerCase()
  if (!['png', 'jpg', 'jpeg'].includes(ext)) {
    proxy.$modal.msgError('仅支持 png/jpg 图片')
    return false
  }
  if (file.size / 1024 / 1024 > MAX_FILE_MB) {
    proxy.$modal.msgError(`单张图片不能超过 ${MAX_FILE_MB}MB`)
    return false
  }
  return true
}

function onExceed() {
  proxy.$modal.msgWarning(`最多上传 ${MAX_IMAGES} 张`)
}

async function doUpload(options: any) {
  uploading.value++
  const fd = new FormData()
  fd.append('file', options.file)
  try {
    // repeatSubmit:false 关闭防重复提交拦截（FormData 序列化后都是 "{}"，并发上传会被误拦）；
    // 显式 multipart 头避免 axios 把 FormData 误转 JSON 导致后端 file=null
    const data: any = await request.post(UPLOAD_URL, fd, {
      headers: { repeatSubmit: false, 'Content-Type': 'multipart/form-data' },
      timeout: UPLOAD_TIMEOUT_MS
    })
    if (!data?.url) {
      proxy.$modal.msgError('上传响应缺少文件地址，请重试')
      throw new Error('上传响应缺少文件地址')
    }
    const wrapper = fileList.value.find((f: any) => f.uid === options.file?.uid)
    const blobUrl = wrapper?.url
    // 展示用同源 /qxx-mes 代理地址；提交取响应里的原始地址（与手机端落库格式一致）
    if (wrapper) wrapper.url = normalizeImageUrl(data.url)
    else options.file.url = data.url
    if (blobUrl && String(blobUrl).startsWith('blob:')) URL.revokeObjectURL(blobUrl)
    return data
  } finally {
    uploading.value = Math.max(0, uploading.value - 1)
  }
}

// EP 失败时把卡片移出列表但不释放其 blob: 预览地址，需手动回收避免内存泄漏
function onUploadError(_err: Error, uploadFile: any) {
  const url = uploadFile?.url
  if (url && String(url).startsWith('blob:')) URL.revokeObjectURL(url)
}

function previewImage(file: any) {
  previewUrl.value = file.url || ''
  if (previewUrl.value) previewVisible.value = true
}

function images(): string {
  return fileList.value
    .filter((f: any) => f.status === 'success' && (f.response?.url || f.url)
      && !String(f.url).startsWith('blob:'))
    .map((f: any) => f.response?.url || f.url)
    .join(',')
}

function submit() {
  if (uploading.value > 0) {
    proxy.$modal.msgWarning('图片仍在上传，请稍候')
    return
  }
  const uploaded = images()
  if (task.value.needPhoto === 'Y' && !uploaded) {
    proxy.$modal.msgError('该任务要求上传现场照片')
    return
  }
  formRef.value?.validate(async (valid: boolean) => {
    if (!valid) return
    submitting.value = true
    try {
      await submitFollow({
        followId: task.value.followId,
        progressQty: form.progressQty === undefined ? null : Number(form.progressQty),
        description: form.description ? form.description.trim() : null,
        images: uploaded || null
      })
      proxy.$modal.msgSuccess('跟进记录已提交，任务已完成')
      visible.value = false
      emit('success')
    } catch {
      // 错误提示由 request 拦截器统一弹出
    } finally {
      submitting.value = false
    }
  })
}

defineExpose({ open })
</script>

<style scoped lang="scss">
.mb12 { margin-bottom: 12px; }
.field-hint { font-size: 12px; color: #909399; line-height: 1.6; width: 100%; }
:deep(.el-form-item__label) { padding-right: 16px !important; }
</style>
