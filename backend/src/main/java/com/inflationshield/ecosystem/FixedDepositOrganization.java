package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Bank officers who open fixed deposits. */
@Entity
@DiscriminatorValue("FIXED_DEPOSIT")
public class FixedDepositOrganization extends Organization {

    protected FixedDepositOrganization() {
        // for JPA
    }

    public FixedDepositOrganization(String name, Enterprise enterprise) {
        super(name, enterprise, OrganizationType.FIXED_DEPOSIT);
    }
}
