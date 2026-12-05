package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;

/** Dev/test only: no TNR/NGAP computation, no amounts, no liquidation identifier. */
public class StubLiquidationPort implements LiquidationPort {

    @Override
    public LiquidationResult liquidate(LiquidationCommand command) {
        return new LiquidationResult("EN_ATTENTE_LIQUIDATION", null, null, null, null, null);
    }
}
