package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Executes stock trade orders. */
@Entity
@DiscriminatorValue("BROKERAGE")
public class BrokerageEnterprise extends Enterprise {

    protected BrokerageEnterprise() {
        // for JPA
    }

    public BrokerageEnterprise(String name, Network network) {
        super(name, network);
    }

    @Override
    public EnterpriseType getType() {
        return EnterpriseType.BROKERAGE;
    }
}
