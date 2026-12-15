import react from '@vitejs/plugin-react';
import { defineConfig, type Plugin } from 'vite';

// Live Mode: a API pode estar na mesma origem (nginx do compose), no backend local
// (o site publico chamando http://localhost:8080) ou na origem definida em VITE_API_URL.
// Nada mais: a CSP continua bloqueando qualquer outro destino de rede.
function connectSources(): string {
  const sources = ["'self'", 'http://localhost:*', 'http://127.0.0.1:*'];
  const configured = process.env.VITE_API_URL?.trim();
  if (configured) {
    try {
      const origin = new URL(configured).origin;
      if (/^https?:/.test(origin) && !sources.includes(origin)) sources.push(origin);
    } catch {
      throw new Error(`VITE_API_URL invalida: ${configured}`);
    }
  }
  return sources.join(' ');
}

// Content-Security-Policy injetada so no build (o servidor de dev do Vite usa scripts inline).
const CSP = [
  "default-src 'self'",
  "script-src 'self'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob:",
  `connect-src ${connectSources()}`,
  "worker-src 'self' blob:",
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'none'",
].join('; ');

function cspPlugin(): Plugin {
  return {
    name: 'coopshield-csp',
    apply: 'build',
    transformIndexHtml: (html) =>
      html.replace('<meta charset="UTF-8" />', `<meta charset="UTF-8" />\n    <meta http-equiv="Content-Security-Policy" content="${CSP}" />`),
  };
}

// base relativa: o mesmo build serve na raiz (nginx/Docker) e em subcaminho
// (GitHub Pages em /CoopShield-SOC/), ja que as rotas usam HashRouter.
export default defineConfig({
  base: './',
  plugins: [react(), cspPlugin()],
  build: {
    chunkSizeWarningLimit: 1200,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/three') || id.includes('@react-three') || id.includes('postprocessing')) return 'three';
          if (id.includes('node_modules/react')) return 'react';
          return undefined;
        },
      },
    },
  },
});
