import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'
import path from 'node:path'
import { safeReturnPath, workspaceUrl } from '../src/utils/workspaces.mjs'

const require = createRequire(new URL('../package.json', import.meta.url))
const { compileTemplate, parse } = require('@vue/compiler-sfc')
const filename = fileURLToPath(new URL('../src/views/login.vue', import.meta.url))

test('concurrent login, merchant and buyer dev servers keep separate prebundled entry styles', async () => {
  const { loadConfigFromFile } = await import('vite')
  const configFile = fileURLToPath(new URL('../vite.config.js', import.meta.url))
  const caches = new Set()
  for (const mode of ['auth', 'merchant', 'development']) {
    const { config } = await loadConfigFromFile({ command: 'serve', mode }, configFile)
    caches.add(config.cacheDir)
    for (const name of ['form', 'button', 'config-provider']) {
      assert.ok(config.optimizeDeps.include.includes(`element-plus/es/components/${name}/style/css`))
    }
  }
  assert.equal(caches.size, 3)
})

test('binds Enter on both password and captcha inputs to the Vue 3 login handler', () => {
  const { descriptor, errors } = parse(readFileSync(filename, 'utf8'), { filename })
  assert.deepEqual(errors, [])

  const compiled = compileTemplate({
    source: descriptor.template.content,
    filename,
    id: path.basename(filename)
  })
  assert.deepEqual(compiled.errors, [])
  assert.equal(compiled.code.split('onKeyup: _withKeys(_ctx.handleLogin').length - 1, 2)
})

test('clears the session on the destination if loading the account fails after exchange', () => {
  const source = readFileSync(filename, 'utf8')
  const storeSource = readFileSync(new URL('../src/store/modules/user.js', import.meta.url), 'utf8')
  assert.match(source, /continueLogin\(clientType, data\.state, this\.\$route\.query\.redirect\)/)
  assert.match(source, /验证码加载失败，请点击验证码区域重试/)
  assert.match(storeSource, /async AcceptLogin[\s\S]*await exchangeLogin\(state\)[\s\S]*await dispatch\('GetInfo'\)[\s\S]*catch \(error\) \{\s*clearUserState\(commit\)/)
})

test('keeps login return paths on the selected local workspace', () => {
  assert.equal(safeReturnPath('/merchant/orders?status=20'), '/merchant/orders?status=20')
  for (const value of ['https://example.test', '//example.test', '/\\example.test', '/\n/example.test', ['/index']]) {
    assert.equal(safeReturnPath(value), undefined)
  }
  const url = new URL(workspaceUrl({ origin: 'http://localhost:18185' }, 'merchant', '/session', {
    redirect: '/merchant/orders?status=20'
  }))
  assert.equal(url.origin, 'http://localhost:18184')
  assert.equal(url.searchParams.get('redirect'), '/merchant/orders?status=20')
})

test('uses public workspace subdomains outside local development', () => {
  const authUrl = new URL(workspaceUrl({ origin: 'https://egoshop.store', hostname: 'egoshop.store' }, 'auth', '/login', { role: 'user' }))
  assert.equal(authUrl.href, 'https://auth.egoshop.store/login?role=user')
  const merchantUrl = new URL(workspaceUrl({ origin: 'https://egoshop.store', hostname: 'egoshop.store' }, 'merchant', '/session'))
  assert.equal(merchantUrl.href, 'https://merchant.egoshop.store/session')
})

test('honors the server captcha switch on consumer login and registration forms', () => {
  const loginSource = readFileSync(filename, 'utf8')
  const registerFilename = fileURLToPath(new URL('../src/views/register.vue', import.meta.url))
  const registerSource = readFileSync(registerFilename, 'utf8')
  const { descriptor: loginDescriptor } = parse(loginSource, { filename })
  const { descriptor: registerDescriptor } = parse(registerSource, { filename: registerFilename })
  const loginTemplate = compileTemplate({ source: loginDescriptor.template.content, filename, id: 'login' })
  const registerTemplate = compileTemplate({ source: registerDescriptor.template.content, filename: registerFilename, id: 'register' })

  assert.deepEqual(loginTemplate.errors, [])
  assert.deepEqual(registerTemplate.errors, [])
  assert.match(loginTemplate.code, /_ctx\.captchaEnabled/)
  assert.match(registerTemplate.code, /_ctx\.captchaEnabled/)
  assert.match(loginSource, /this\.captchaEnabled && !value/)
  assert.match(registerSource, /if \(!captchaEnabled\.value\)/)
})

test('the workspace shell keeps the HTML mount point unique for all three entries', () => {
  const entry = readFileSync(new URL('../index.html', import.meta.url), 'utf8')
  const shell = readFileSync(new URL('../src/App.vue', import.meta.url), 'utf8')
  const { descriptor } = parse(shell)
  const ids = markup => Array.from(markup.matchAll(/\sid=["']([^"']+)["']/g), match => match[1])
  const rootIds = ids(entry)
  assert.ok(rootIds.includes('app'))
  assert.deepEqual(ids(descriptor.template.content).filter(id => rootIds.includes(id)), [])
})
