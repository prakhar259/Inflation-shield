import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The dev server proxies /api to Spring Boot so the session cookie stays same-origin.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // The backend's CORS allows only this origin, so fail instead of silently moving to 5174.
    strictPort: true,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
});
