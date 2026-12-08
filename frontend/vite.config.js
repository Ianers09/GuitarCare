import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";

// The React app always calls /api on its own origin; Vite proxies it to Spring Boot.
// Override the backend location with VITE_API_TARGET (env var or frontend/.env.local).
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const target = env.VITE_API_TARGET || "http://localhost:8080";
  return {
    plugins: [react()],
    server: {
      host: "localhost",
      port: 5173,
      strictPort: true,
      proxy: { "/api": { target, changeOrigin: false } },
    },
  };
});
