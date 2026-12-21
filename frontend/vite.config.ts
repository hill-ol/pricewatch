import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// changeOrigin: false keeps the browser's Host header, so the backend builds Google's redirect
// and invite links for this dev server instead of :8080.
const backend = { target: 'http://localhost:8080', changeOrigin: false }
const backendPaths = ['/items', '/me', '/demo', '/invite', '/oauth2', '/login', '/logout']

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: Object.fromEntries(backendPaths.map((path) => [path, backend])),
  },
})