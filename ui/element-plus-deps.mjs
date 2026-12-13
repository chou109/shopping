import { globSync } from 'node:fs'
import { join, sep } from 'node:path'

// 按需组件在模板编译后才引入样式。提前收集入口，防止首次路由跳转时重新预构建并刷新页面。
export function elementPlusDeps(project) {
  const base = 'element-plus/es/components'
  const styles = globSync('*/style/css.mjs', { cwd: join(project, 'node_modules', base) })
  return ['element-plus/es', ...styles.map(file => `${base}/${file.split(sep)[0]}/style/css`)]
}
