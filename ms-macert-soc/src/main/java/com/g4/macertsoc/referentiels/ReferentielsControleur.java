package com.g4.macertsoc.referentiels;

import com.g4.macertsoc.integration.ClientComptesG1;
import com.g4.macertsoc.referentiels.ServiceReferentiels.Referentiels;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Listes de valeurs (§10.6) et analystes assignables (fenêtre « Assigner », D23). */
@RestController
@RequestMapping("/api/v1/macert")
public class ReferentielsControleur {

    private final ServiceReferentiels referentiels;
    private final ClientComptesG1 comptes;

    public ReferentielsControleur(ServiceReferentiels referentiels, ClientComptesG1 comptes) {
        this.referentiels = referentiels;
        this.comptes = comptes;
    }

    public record AnalysteVue(String uid, String nom) {
    }

    @GetMapping("/referentiels")
    public Referentiels referentiels() {
        return referentiels.lire();
    }

    /** Comptes {@code ANALYSTE_CERT} actifs chez G1 (cache 5 min côté client, jamais en base). */
    @GetMapping("/analystes")
    public List<AnalysteVue> analystes() {
        return comptes.listerAnalystes().stream()
                .map(c -> new AnalysteVue(c.uid(), c.nomAffiche()))
                .toList();
    }
}
