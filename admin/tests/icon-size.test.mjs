import assert from 'node:assert/strict'
import test from 'node:test'
import createSvgIcon from '../vite/plugins/svg-icon.js'

test('平台图标按源文件的绘图区缩放，保留非正方形菜单图标', async () => {
  const plugin = createSvgIcon()
  await plugin.configResolved({ command: 'serve', root: process.cwd() })
  const source = plugin.load(plugin.resolveId('virtual:svg-sprite'))
  const html = JSON.parse(source.match(/const sprite = (".*");/)[1])
  for (const [icon, size] of [['search', '128 128'], ['dashboard', '128 100'], ['fullscreen', '128 128']]) {
    const symbol = html.match(new RegExp(`<symbol[^>]*id="icon-${icon}"[^>]*>`))
    assert.ok(symbol, icon)
    assert.ok(symbol[0].includes(`viewBox="0 0 ${size}"`), symbol[0])
  }
})
