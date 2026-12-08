import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// The React app always calls /api on its own origin; Vite proxies it to Spring Boot.
// Override the backend location with VITE_API_TARGET (e.g. http://localhost:8081).
const target = process.env.VITE_API_TARGET || "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  server: {
    host: "localhost",
    port: 5173,
    strictPort: true,
    proxy: { "/api": { target, changeOrigin: false } },
  },
});
