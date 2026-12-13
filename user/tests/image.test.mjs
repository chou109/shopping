import test from 'node:test'
import assert from 'node:assert/strict'
import { fileURLToPath } from 'node:url'
import { build } from 'vite'

test('built storefront images stay local while uploads use the active API prefix', async () => {
  const src = fileURLToPath(new URL('../src', import.meta.url))
  const result = await build({
    configFile: false,
    envFile: false,
    logLevel: 'silent',
    resolve: { alias: { '@': src } },
    define: { 'import.meta.env.VITE_APP_BASE_API': JSON.stringify('/prod-api') },
    build: {
      write: false,
      assetsInlineLimit: 0,
      rollupOptions: { input: src + '/utils/image.js', preserveEntrySignatures: 'strict' }
    }
  })
  const entry = result.output.find(item => item.isEntry)
  const images = await import(`data:text/javascript;base64,${Buffer.from(entry.code).toString('base64')}`)
  for (const image of [images.DEFAULT_AVATAR_IMAGE, images.DEFAULT_PRODUCT_IMAGE, images.DEFAULT_SHOP_IMAGE, images.BLIND_BOX_IMAGE]) {
    assert.match(image, /^\/assets\//)
    assert.equal(images.getProductImageUrl(image), image)
  }
  assert.equal(images.getProductImageUrl('/dev-api/profile/upload/a.png'), '/prod-api/profile/upload/a.png')
  assert.equal(images.getProductImageUrl('/profile/upload/a.png'), '/prod-api/profile/upload/a.png')
})
