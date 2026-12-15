package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Brokers who execute stock orders. */
@Entity
@DiscriminatorValue("TRADING")
public class TradingOrganization extends Organization {

    protected TradingOrganization() {
        // for JPA
    }

    public TradingOrganization(String name, Enterprise enterprise) {
        super(name, enterprise, OrganizationType.TRADING);
    }
}
