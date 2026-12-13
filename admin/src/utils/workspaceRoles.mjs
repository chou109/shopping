export const workspaceNames = { user: '用户端', merchant: '商家端', admin: '平台管理端', none: '未分配入口' }

// 与服务端 LoginClient 的入口优先级保持一致，停用角色不授予入口。
export function workspaceForRoles(roles, selected) {
  const keys = roles.filter(role => String(role.status) === '0' && selected.includes(role.roleId)).map(role => role.roleKey)
  if (keys.includes('admin')) return 'admin'
  if (keys.includes('shang')) return 'merchant'
  return keys.includes('common') ? 'user' : 'none'
}
