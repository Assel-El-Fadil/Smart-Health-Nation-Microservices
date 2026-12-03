package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.service.LiquidationService.ActeItem;
import com.g1.msfacturationamo.service.LiquidationService.LiquidationRequest;
import com.g1.msfacturationamo.service.impl.TnrLiquidationServiceImpl;
import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.stubs.enabled", havingValue = "false", matchIfMissing = true)
public class TnrLiquidationPort implements LiquidationPort {

    private final TnrLiquidationServiceImpl moteur;

    public TnrLiquidationPort(TnrLiquidationServiceImpl moteur) {
        this.moteur = moteur;
    }

    @Override
    public LiquidationResult liquidate(LiquidationCommand command) {
        // Sans tarif dans le catalogue, le moteur refuse le calcul : aucun TNR saisi par l'appelant.
        var acte = new ActeItem(command.codeProduit(), null, command.montantFacture(), null);
        var demande = new LiquidationRequest(null, command.ins(), command.organismeAmo(), null,
                command.statutAld() ? "ALD" : "AMBULATOIRE", command.dateDispensation(), List.of(acte));
        var resultat = moteur.liquidate(demande, command.quantite());
        return new LiquidationResult(resultat.statutLiquidation(), resultat.baseTnr(),
                resultat.tauxAmoApplique(), resultat.partAmoRemboursee(), resultat.resteACharge(),
                UUID.randomUUID().toString(), acte.codeNgap());
    }
}
