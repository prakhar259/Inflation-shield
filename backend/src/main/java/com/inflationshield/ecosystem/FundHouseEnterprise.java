package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Runs mutual fund schemes and publishes NAVs. */
@Entity
@DiscriminatorValue("FUND_HOUSE")
public class FundHouseEnterprise extends Enterprise {

    protected FundHouseEnterprise() {
        // for JPA
    }

    public FundHouseEnterprise(String name, Network network) {
        super(name, network);
    }

    @Override
    public EnterpriseType getType() {
        return EnterpriseType.FUND_HOUSE;
    }
}
