/**
 * Vue 全局属性类型增强（模板里可直接使用的全局方法）。
 *
 * ⚠️ 必须放在「模块文件」（有顶层 import/export）里，并且要增强 `@vue/runtime-core`
 * 而不是 `vue`：vue 包只是 `export * from '@vue/runtime-core'` 的转发，
 * 对 'vue' 做 interface 增强不会合并到原接口。
 */
import '@vue/runtime-core'
import type { ComponentInternalInstance } from '@vue/runtime-core'

declare module '@vue/runtime-core' {
  interface ComponentCustomProperties {
    /** 日期格式化（main.ts 里挂到 globalProperties） */
    parseTime: (time: unknown, pattern?: string) => string | null
    /** 重置响应式对象（main.ts: resetForm） */
    resetForm: (refName: string) => void
    /** 树形数据处理（main.ts: handleTree） */
    handleTree: (data: any[], id?: string, parentId?: string, children?: string) => any
    /** 添加日期范围参数（main.ts: addDateRange） */
    addDateRange: (params: any, dateRange: any[], propName?: string) => any
    /** 发起下载（main.ts: download） */
    download: (url: string, params: any, fileName: string, config?: any) => any
    /** 弹窗便捷方法（plugins/modal.ts） */
    $modal: any
    /** 标签页便捷方法（plugins/tab.ts） */
    $tab: any
    /** 下载便捷方法（plugins/download.ts） */
    $download: any
    /** 权限校验（plugins/auth.ts） */
    $auth: any
  }
}

/** 供脚本内显式引用，避免「未使用」告警（同时确保本文件被视为模块） */
export type __VueGlobalAugment = ComponentInternalInstance
