<template>
  <el-col :span="element.span" :class="className" @click.stop="activeItem(element)">
    <el-form-item :label="element.label" :label-width="element.labelWidth ? element.labelWidth + 'px' : null"
      :required="element.required" v-if="element.layout === 'colFormItem'">
      <render :key="element.tag" :conf="element" v-model="element.defaultValue" />
    </el-form-item>
    <el-row :gutter="element.gutter" :class="element.class" @click.stop="activeItem(element)" v-else>
      <span class="component-name"> {{ element.componentName }} </span>
      <draggable group="componentsGroup" :animation="340" :list="element.children" class="drag-wrapper" item-key="label"
        ref="draggableItemRef" :component-data="getComponentData()">
        <template #item="scoped">
          <draggable-item :key="scoped.element.renderKey" :drawing-list="element.children" :element="scoped.element"
            :index="index" :active-id="activeId" :form-conf="formConf" @activeItem="activeItem(scoped.element)"
            @copyItem="copyItem(scoped.element, element.children)"
            @deleteItem="deleteItem(scoped.index, element.children)" />
        </template>
      </draggable>
    </el-row>
    <span class="drawing-item-copy" title="复制" @click.stop="copyItem(element)">
      <el-icon><CopyDocument /></el-icon>
    </span>
    <span class="drawing-item-delete" title="删除" @click.stop="deleteItem(index)">
      <el-icon><Delete /></el-icon>
    </span>
  </el-col>
</template>
<script setup lang="ts" name="DraggableItem">
import type { PropType } from 'vue'
import draggable from "vuedraggable/dist/vuedraggable.common"
import render from '@/utils/generator/render'

/** 表单设计器元素（配置项随控件类型变化，统一用索引签名兜底） */
interface FormElement {
  span?: number
  label?: string
  labelWidth?: number | string | null
  required?: boolean
  /** colFormItem-表单项 / rowFormItem-栅格容器 */
  layout?: string
  tag?: string
  defaultValue?: any
  gutter?: number
  class?: string
  componentName?: string
  children?: FormElement[]
  formId?: string | number
  renderKey?: string | number
  [key: string]: any
}

const props = defineProps({
  // 递归组件：父级始终传 element，声明为必填，避免模板里到处判空
  element: { type: Object as PropType<FormElement>, required: true },
  index: Number,
  drawingList: { type: Array as PropType<FormElement[]> },
  activeId: {
    type: [String, Number] as PropType<string | number>
  },
  formConf: { type: Object as PropType<Record<string, any>> }
})
const className = ref('')
const draggableItemRef = ref(null)
const emits = defineEmits(['activeItem', 'copyItem', 'deleteItem'])

function activeItem(item: FormElement): void {
  emits('activeItem', item)
}
function copyItem(item: FormElement, parent?: FormElement[]): void {
  emits('copyItem', item, parent ?? props.drawingList)
}
function deleteItem(item: number | FormElement | undefined, parent?: FormElement[]): void {
  emits('deleteItem', item, parent ?? props.drawingList)
}

function getComponentData(): Record<string, any> {
  return {
    gutter: props.element.gutter,
    justify: props.element.justify,
    align: props.element.align
  }
}

watch(() => props.activeId, (val: string | number | undefined) => {
  className.value = (props.element.layout === 'rowFormItem' ? 'drawing-row-item' : 'drawing-item') + (val === props.element.formId ? ' active-from-item' : '')
  if (props.formConf?.unFocusedComponentBorder) {
    className.value += ' unfocus-bordered'
  }
}, { immediate: true })
</script>
