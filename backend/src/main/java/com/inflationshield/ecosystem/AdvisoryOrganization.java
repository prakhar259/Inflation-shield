package com.inflationshield.ecosystem;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Financial advisors who propose rebalances and answer questions. */
@Entity
@DiscriminatorValue("ADVISORY")
public class AdvisoryOrganization extends Organization {

    protected AdvisoryOrganization() {
        // for JPA
    }

    public AdvisoryOrganization(String name, Enterprise enterprise) {
        super(name, enterprise, OrganizationType.ADVISORY);
    }
}
