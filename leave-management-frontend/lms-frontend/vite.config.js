import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Dev server proxies /api -> Spring Boot on :8080, so the frontend code
// always calls a relative '/api/...' path. No CORS headaches in dev, and
// in prod the same relative path just gets pointed at nginx (see Step 4).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
    },
  },
});
