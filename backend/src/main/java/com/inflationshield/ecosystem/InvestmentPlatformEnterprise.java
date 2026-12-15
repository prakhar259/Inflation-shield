package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Hosts the investor and advisory organizations. */
@Entity
@DiscriminatorValue("INVESTMENT_PLATFORM")
public class InvestmentPlatformEnterprise extends Enterprise {

    protected InvestmentPlatformEnterprise() {
        // for JPA
    }

    public InvestmentPlatformEnterprise(String name, Network network) {
        super(name, network);
    }

    @Override
    public EnterpriseType getType() {
        return EnterpriseType.INVESTMENT_PLATFORM;
    }
}
