import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import App from "./App";
import { recevoirJetonDuSelecteur } from "./auth/token";
import "./styles.css";

// Le jeton doit être en place avant le premier appel API : on attend la page de choix des espaces.
void recevoirJetonDuSelecteur().then(() => {
  createRoot(document.getElementById("root")!).render(
    <StrictMode>
      <BrowserRouter>
        <App />
      </BrowserRouter>
    </StrictMode>,
  );
});
