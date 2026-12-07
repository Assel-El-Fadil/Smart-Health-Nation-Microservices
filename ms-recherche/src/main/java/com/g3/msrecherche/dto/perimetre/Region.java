package com.g3.msrecherche.dto.perimetre;

/**
 * 12 régions administratives du Maroc.
 * Le libellé est celui utilisé dans les rapports et le formulaire de dépôt.
 */
public enum Region {
    TANGER_TETOUAN_AL_HOCEIMA("Tanger-Tétouan-Al Hoceïma"),
    ORIENTAL("L'Oriental"),
    FES_MEKNES("Fès-Meknès"),
    RABAT_SALE_KENITRA("Rabat-Salé-Kénitra"),
    BENI_MELLAL_KHENIFRA("Béni Mellal-Khénifra"),
    CASABLANCA_SETTAT("Casablanca-Settat"),
    MARRAKECH_SAFI("Marrakech-Safi"),
    DRAA_TAFILALET("Drâa-Tafilalet"),
    SOUSS_MASSA("Souss-Massa"),
    GUELMIM_OUED_NOUN("Guelmim-Oued Noun"),
    LAAYOUNE_SAKIA_EL_HAMRA("Laâyoune-Sakia El Hamra"),
    DAKHLA_OUED_ED_DAHAB("Dakhla-Oued Ed-Dahab");

    private final String libelle;

    Region(String libelle) {
        this.libelle = libelle;
    }

    /** Libellé officiel de la région. */
    public String libelle() {
        return libelle;
    }
}
