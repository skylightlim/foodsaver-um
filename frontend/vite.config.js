import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The build goes to ../web, which the Java backend (WebServer.java) serves.
// base './' makes the same build work at http://localhost:8080/ and on GitHub Pages
// (https://<user>.github.io/<repo>/).
export default defineConfig({
  plugins: [react()],
  base: './',
  build: {
    outDir: '../web',
    emptyOutDir: true,
  },
  server: {
    port: 5173,
    // During `npm run dev`, API calls go to the Java backend running on 8080.
    proxy: { '/api': 'http://localhost:8080', '/photos': 'http://localhost:8080' },
  },
});
