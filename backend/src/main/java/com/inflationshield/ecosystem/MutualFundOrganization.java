package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Fund managers who process SIPs and redemptions and publish NAVs. */
@Entity
@DiscriminatorValue("MUTUAL_FUND")
public class MutualFundOrganization extends Organization {

    protected MutualFundOrganization() {
        // for JPA
    }

    public MutualFundOrganization(String name, Enterprise enterprise) {
        super(name, enterprise, OrganizationType.MUTUAL_FUND);
    }
}
