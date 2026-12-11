import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const s2Target = process.env.VITE_S2_URL || 'http://localhost:8082';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    proxy: {
      '/api/v1/certification': { target: s2Target, changeOrigin: true },
      '/dev': { target: s2Target, changeOrigin: true },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/testSetup.ts'],
  },
});
