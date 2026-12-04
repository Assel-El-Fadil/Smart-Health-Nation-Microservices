import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

// En mode maquette, aucune requête n'est envoyée : les données sont simulées (src/data.ts).
// Pour brancher le vrai service, VITE_MODE_API=reel et les appels /api/v1/macert passent
// par la gateway G1 (port 8080), qui vérifie le jeton.
const gateway = process.env.VITE_GATEWAY_URL || "http://localhost:8080";

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5174,
    proxy: {
      "/api/v1/macert": { target: gateway, changeOrigin: true },
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
  },
});
