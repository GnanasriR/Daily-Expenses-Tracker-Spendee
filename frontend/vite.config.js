import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const BACKEND_ORIGIN = 'http://localhost:9090';

const proxyToBackend = {
  target: BACKEND_ORIGIN,
  changeOrigin: true,
  autoRewrite: true,
  bypass(req) {
    if (req.method === 'GET' && req.headers.accept?.includes('text/html')) {
      return '/index.html';
    }
    return undefined;
  },
  configure(proxy) {
    proxy.on('proxyRes', (proxyRes) => {
      const location = proxyRes.headers.location;
      if (typeof location === 'string' && location.startsWith(BACKEND_ORIGIN)) {
        proxyRes.headers.location = location.slice(BACKEND_ORIGIN.length) || '/';
      }
    });
  },
};

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    strictPort: true,
    proxy: {
      '/api': {
        target: BACKEND_ORIGIN,
        changeOrigin: true,
      },
      '/login': proxyToBackend,
      '/signup': proxyToBackend,
      '/logout': proxyToBackend,
      '/add_expense': proxyToBackend,
      '/delete_expense': proxyToBackend,
      '/userdetails': proxyToBackend,
      '/edit_details': proxyToBackend,
    },
  },
});
