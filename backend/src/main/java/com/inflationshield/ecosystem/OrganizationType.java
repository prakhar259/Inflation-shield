package com.inflationshield.ecosystem;

import com.inflationshield.account.Role;

/** Each organization type belongs to one enterprise type and hosts exactly one role. */
public enum OrganizationType {
    INVESTOR(Role.INVESTOR, EnterpriseType.INVESTMENT_PLATFORM),
    ADVISORY(Role.ADVISOR, EnterpriseType.INVESTMENT_PLATFORM),
    FIXED_DEPOSIT(Role.BANK_OFFICER, EnterpriseType.BANK),
    TRADING(Role.BROKER, EnterpriseType.BROKERAGE),
    MUTUAL_FUND(Role.FUND_MANAGER, EnterpriseType.FUND_HOUSE);

    private final Role role;
    private final EnterpriseType enterpriseType;

    OrganizationType(Role role, EnterpriseType enterpriseType) {
        this.role = role;
        this.enterpriseType = enterpriseType;
    }

    public Role getRole() {
        return role;
    }

    public EnterpriseType getEnterpriseType() {
        return enterpriseType;
    }
}
