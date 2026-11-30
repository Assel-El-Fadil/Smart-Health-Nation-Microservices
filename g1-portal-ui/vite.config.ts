import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const identiteTarget = process.env.VITE_IDENTITE_URL || 'http://localhost:8001';
const facturationTarget = process.env.VITE_FACTURATION_URL || 'http://localhost:8002';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/mock-dgsn': {
        target: identiteTarget,
        changeOrigin: true,
      },
      '/api/v1/ins': {
        target: identiteTarget,
        changeOrigin: true,
      },
      '/api/v1/fse': {
        target: facturationTarget,
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/testSetup.ts'],
  },
});
