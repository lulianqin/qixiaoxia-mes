import { describe, it, expect, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'

vi.mock('@/utils/request', () => ({
  default: vi.fn().mockResolvedValue({ data: [] })
}))

import GanttChart from '@/components/GanttChart/index.vue'
import type { GanttTask } from '@/types/api/mes/pro/gantt'

/** 工单 268 的排产形态：8 道工序、每道 1 小时，时间落在当前周之外 */
function makeWorkorderTasks(): GanttTask[] {
  const children = Array.from({ length: 8 }, (_, i) => {
    const h = 12 + i
    const p = (n: number) => String(n).padStart(2, '0')
    return {
      id: String(i + 1), text: `工序${i + 1}`, type: 'task',
      start: `2026-11-30 ${p(h)}:23:44`, end: `2026-11-30 ${p(h + 1)}:23:44`,
      duration: 60, colorCode: '#409eff', status: 'NORMAL', quantity: 100
    } as GanttTask
  })
  return [{ id: 'WO-268', text: '测试工单', type: 'project', children }]
}

function mountGantt(tasks: GanttTask[], clientWidth = 1200) {
  const wrapper = mount(GanttChart, {
    props: { tasks },
    global: {
      stubs: {
        'el-button': { template: '<button><slot /></button>' },
        'el-button-group': { template: '<div><slot /></div>' }
      }
    }
  })
  Object.defineProperty(wrapper.find('.gc-right').element, 'clientWidth', {
    value: clientWidth, configurable: true
  })
  return wrapper
}

describe('GanttChart 默认小时粒度与视窗定位', () => {
  it('默认时间轴为小时格（按钮「时」），表头列带小时标签', async () => {
    const wrapper = mountGantt(makeWorkorderTasks())
    await nextTick()
    await (wrapper.vm as any).render()
    await nextTick()

    expect((wrapper.vm as any).mode).toBe('day')
    expect(wrapper.find('.gc-time-cell').text()).toContain('时')
  })

  it('居中定位后保持小时粒度，时间窗落在工序当天且任务条在可视区内', async () => {
    const wrapper = mountGantt(makeWorkorderTasks())
    await (wrapper.vm as any).fitToData({ keepMode: true, center: true })

    const vm = wrapper.vm as any
    expect(vm.mode).toBe('day')
    expect(vm.range.s.getFullYear()).toBe(2026)
    expect(vm.range.s.getMonth() + 1).toBe(11)
    expect(vm.range.s.getDate()).toBe(30)

    const row = vm.rows.find((r: any) => r.id === '1')
    const left = vm.posX(row.s)
    expect(left).toBeGreaterThanOrEqual(0)
    expect(left).toBeLessThan(1200)
    // 程序化滚动不应被 onScroll 再扩展时间窗
    expect(wrapper.find('.gc-right').element.scrollLeft).toBeGreaterThanOrEqual(0)
  })

  it('只读看板走默认 fitToData 时仍按跨度自动切天格，原行为不变', async () => {
    const tasks = makeWorkorderTasks()
    tasks[0].children![0].start = '2026-11-26 08:00:00'
    tasks[0].children![0].end = '2026-11-26 09:00:00'
    const wrapper = mountGantt(tasks)
    await (wrapper.vm as any).fitToData()

    expect((wrapper.vm as any).mode).toBe('week')
  })

  it('小时粒度下跨度极大时保留 7 天窗口，不生成上千时间列', async () => {
    const tasks = makeWorkorderTasks()
    tasks[0].children![0].start = '2026-11-18 08:00:00'
    tasks[0].children![0].end = '2026-11-26 09:00:00'
    const wrapper = mountGantt(tasks)
    await (wrapper.vm as any).fitToData({ keepMode: true, center: true })

    const vm = wrapper.vm as any
    expect(vm.mode).toBe('day')
    expect(vm.cols.length).toBeLessThanOrEqual(24 * 7 + 2)
  })
})
