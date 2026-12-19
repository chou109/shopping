import { defineConfig, loadEnv } from 'vite'
import path from 'path'
import createVitePlugins from './vite/plugins'
import { elementPlusDeps } from '../ui/element-plus-deps.mjs'
import { workspacePorts } from './src/utils/workspaces.mjs'

// https://vitejs.dev/config/
export default defineConfig(({ mode, command }) => {
  const workspace = mode === 'merchant' || mode === 'auth' ? mode : 'user'
  const baseMode = command === 'serve' ? 'development' : 'production'
  const env = { ...loadEnv(baseMode, process.cwd()), ...loadEnv(mode, process.cwd()) }
  const { VITE_APP_ENV } = env
  const apiTarget = env.VITE_API_TARGET || 'http://127.0.0.1:9091'
  const websocketTarget = apiTarget.replace(/^http/, 'ws')
  return {
    // 部署生产环境和开发环境下的URL。
    // 默认情况下，vite 会假设你的应用是被部署在一个域名的根路径上
    // 例如 https://www.ruoyi.vip/。如果应用被部署在一个子路径上，你就需要用这个选项指定这个子路径。例如，如果你的应用被部署在 https://www.ruoyi.vip/admin/，则设置 baseUrl 为 /admin/。
    base: VITE_APP_ENV === 'production' ? '/' : '/',
    // 三个开发入口可同时运行，避免依赖重建时使另一个入口的登录交接失效。
    cacheDir: `node_modules/.vite-${workspace}`,
    optimizeDeps: { include: elementPlusDeps(__dirname) },
    define: {
      __SHOP_WORKSPACE__: JSON.stringify(workspace),
      'import.meta.env.VITE_APP_BASE_API': JSON.stringify(env.VITE_APP_BASE_API)
    },
    plugins: createVitePlugins(env, command === 'build'),
    resolve: {
      dedupe: ['vue'],
      // https://cn.vitejs.dev/config/#resolve-alias
      alias: {
        // 设置路径
        '~': path.resolve(__dirname, './'),
        // 设置别名
        '@': path.resolve(__dirname, './src')
      },
      // https://cn.vitejs.dev/config/#resolve-extensions
      extensions: ['.mjs', '.js', '.ts', '.jsx', '.tsx', '.json', '.vue']
    },
    // vite 相关配置
    server: {
      fs: { allow: [__dirname, path.resolve(__dirname, '../ui')] },
      port: workspacePorts[workspace],
      strictPort: true,
      host: '127.0.0.1',
      proxy: {
        // https://cn.vitejs.dev/config/#server-proxy
        '/dev-api': {
          target: apiTarget,
          changeOrigin: true,
          rewrite: (p) => p.replace(/^\/dev-api/, ''),
          secure: false
        },
        // WebSocket 代理配置
        '/ai/chat': {
          target: websocketTarget,
          ws: true, // 启用 WebSocket 代理
          changeOrigin: true,
          secure: false,
          configure: (proxy) => {
            proxy.on('error', (err) => {
              console.log('WebSocket 代理错误:', err.message)
            })
          }
          // 这里不需要 rewrite，因为要保持路径 /ai/chat 不变
        }
      },
      hmr: {
        // 禁用 HMR 覆盖层
        overlay: false
      },
      watch: {
        usePolling: false
      }
    },
     // 构建配置
    build: {
      outDir: workspace === 'user' ? 'dist' : `dist-${workspace}`,
      sourcemap: false,
      chunkSizeWarningLimit: 2000,
      rollupOptions: {
        output: {
          manualChunks: {
            vue: ['vue', 'vue-router']
          }
        }
      }
    },
    
    css: {
      preprocessorOptions: {
        scss: {
          api: 'legacy'
        }
      },
      postcss: {
        plugins: [
          {
            postcssPlugin: 'internal:charset-removal',
            AtRule: {
              charset: (atRule) => {
                if (atRule.name === 'charset') {
                  atRule.remove();
                }
              }
            }
          }
        ]
      }
    },
    //fix:error:stdin>:7356:1: warning: "@charset" must be the first rule in the file

  }
})
