import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  // docs: 화면에서 여는 입문 안내서(PDF)
  server: { fs: { allow: ['.', '../docs'] }, proxy: { '/api': 'http://127.0.0.1:8080' } },
})
