package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;

/** Owned by the liquidation team (Member 6); no amounts are computed in this service. */
public interface LiquidationPort {

    LiquidationResult liquidate(LiquidationCommand command);
}
