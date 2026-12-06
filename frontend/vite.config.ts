import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发态代理：统一走 Gateway，避免前端跨域与硬编码服务地址
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        // 默认走 Nginx（80）：业务服务不发布宿主机端口（SAD 15.4）。
        // 若在 IDE 内直接跑 Gateway，改 VITE_GATEWAY_URL=http://127.0.0.1:8080
        // 本地开发默认直连网关 8080（compose 场景由 Nginx 托管 SPA，不走 dev server）
        target: process.env.VITE_GATEWAY_URL || 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
    chunkSizeWarningLimit: 1300,
    rollupOptions: {
      output: {
        // 拆出稳定的第三方包，利用浏览器长期缓存；业务代码变更不影响 vendor 哈希
        manualChunks: {
          'vendor-vue': ['vue', 'vue-router', 'pinia'],
          'vendor-element': ['element-plus', '@element-plus/icons-vue'],
          'vendor-echarts': ['echarts']
        }
      }
    }
  }
})
