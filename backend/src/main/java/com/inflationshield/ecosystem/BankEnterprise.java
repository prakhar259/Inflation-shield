package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Opens and services fixed deposits. */
@Entity
@DiscriminatorValue("BANK")
public class BankEnterprise extends Enterprise {

    protected BankEnterprise() {
        // for JPA
    }

    public BankEnterprise(String name, Network network) {
        super(name, network);
    }

    @Override
    public EnterpriseType getType() {
        return EnterpriseType.BANK;
    }
}
