// 只比较一秒内连续提交的写请求，避免在浏览器存储中留下密码、客服消息或收件信息。
export function createSubmissionGuard() {
  let previous
  let timer
  return ({ method, url, params, data }) => {
    if (method !== 'post' && method !== 'put') return false
    if (data instanceof FormData) return false
    const signature = JSON.stringify([method, url, params, data])
    if (signature === previous) return true
    previous = signature
    clearTimeout(timer)
    timer = setTimeout(() => { previous = undefined }, 1000)
    return false
  }
}
