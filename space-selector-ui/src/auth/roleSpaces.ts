import type { AccessibleSpace } from "../types/auth";

export const ROLE_TO_SPACE: Record<string, AccessibleSpace> = {
  CHERCHEUR: {
    title: "Espace Chercheur",
    path: "/chercheur",
    category: "RECHERCHE SCIENTIFIQUE",
    accent: "blue",
  },
  COMITE_RECHERCHE: {
    title: "Espace Comité de recherche",
    path: "/comite",
    category: "GOUVERNANCE & ÉVALUATION",
    accent: "slate",
  },
};
