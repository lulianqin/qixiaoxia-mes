import request from '@/utils/request'
import upload from '@/utils/upload'

// 我的跟单任务（分页，status 可选）
export function listMyFollow(query) {
  return request({ url: '/mes/pro/follow/myList', method: 'get', params: query })
}

// 我的任务状态计数（动态 tab）
export function myFollowSummary() {
  return request({ url: '/mes/pro/follow/mySummary', method: 'get' })
}

// 跟单详情（含跟进记录）
export function getFollow(followId) {
  return request({ url: '/mes/pro/follow/' + followId, method: 'get' })
}

// 开始执行
export function startFollow(followId) {
  return request({ url: '/mes/pro/follow/start/' + followId, method: 'put' })
}

// 提交跟进记录并完成任务
export function submitFollow(data) {
  return request({ url: '/mes/pro/follow/submit', method: 'post', data: data })
}

// 现场照片上传：优先 MinIO，未部署 MinIO 的本地环境回退到本地上传（返回 { url }）
export function uploadFollowImage(filePath) {
  return upload({ url: '/common/uploadMinio', name: 'file', filePath })
    .catch(() => upload({ url: '/common/upload', name: 'file', filePath }))
}
