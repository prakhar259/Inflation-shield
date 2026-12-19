package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Investors who own portfolios. */
@Entity
@DiscriminatorValue("INVESTOR")
public class InvestorOrganization extends Organization {

    protected InvestorOrganization() {
        // for JPA
    }

    public InvestorOrganization(String name, Enterprise enterprise) {
        super(name, enterprise, OrganizationType.INVESTOR);
    }
}
