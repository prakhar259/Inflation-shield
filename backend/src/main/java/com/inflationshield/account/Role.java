package com.inflationshield.account;

/** One role per user account. Spring authorities are {@code ROLE_<name>}. */
public enum Role {
    SYSTEM_ADMIN,
    ENTERPRISE_ADMIN,
    INVESTOR,
    ADVISOR,
    BANK_OFFICER,
    BROKER,
    FUND_MANAGER;

    public String authority() {
        return "ROLE_" + name();
    }
}
