import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  resolve: { dedupe: ['react', 'react-dom', 'lucide-react'] },
  plugins: [react()],
  server: {
    fs: {
      allow: [
        '.',
        '../../ms-recherche/recherche-ui/src/auth',
        '../../ms-recherche/recherche-ui/src/assets',
        '../../ms-recherche/recherche-ui/src/complications',
      ],
    },
    port: 5180,
    strictPort: true,
    proxy: {
      '/api': { target: 'http://localhost:8008', changeOrigin: true },
    },
  },
  preview: { port: 5180, strictPort: true },
});
