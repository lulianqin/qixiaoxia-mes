<template>
  <el-dialog v-model="visible" title="工序任务二维码" width="360px" append-to-body>
    <div v-if="task" style="text-align:center">
      <QrCode v-if="payload" :payload="payload" :size="240" />
      <div style="margin-top:12px;font-size:18px;font-weight:bold">{{ task.processName || '-' }}</div>
      <div style="color:#999;margin-top:4px">{{ task.taskCode || '' }} · {{ statusText }}</div>
      <div style="color:#999;margin-top:4px">扫码直达该工序报工页</div>
    </div>
    <el-empty v-else description="暂无工序任务" :image-size="80" />
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import QrCode from '@/components/QrCode/index.vue'
import { buildTaskUrl } from '@/utils/qrPayload'

const props = defineProps<{ modelValue: boolean; task?: any; workorderCode?: string }>()
const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
watch(() => props.modelValue, (v: boolean) => { visible.value = v })
watch(visible, (v: boolean) => emit('update:modelValue', v))

const TASK_STATUS: Record<string, string> = {
  NORMAL: '待下发', PREPARE: '待排产', DISPATCHED: '已下发', PRODUCING: '生产中',
  PAUSED: '已停止', COMPLETED: '已完成', CANCEL: '已取消'
}
const statusText = computed(() => TASK_STATUS[props.task?.status] || props.task?.status || '')

const payload = computed(() => {
  const t = props.task
  if (!t?.taskId) return ''
  const workorderCode = props.workorderCode || t.workorderCode || ''
  return buildTaskUrl(workorderCode, t.taskId)
})
</script>
