package com.inflationshield.workrequest;

import com.inflationshield.account.Role;

/** Kinds of work request and the role that acts on each. */
public enum WorkRequestType {
    REBALANCE(Role.INVESTOR),
    FD_OPEN(Role.BANK_OFFICER),
    TRADE_ORDER(Role.BROKER),
    SIP(Role.FUND_MANAGER),
    ADVISORY(Role.ADVISOR);

    private final Role handlerRole;

    WorkRequestType(Role handlerRole) {
        this.handlerRole = handlerRole;
    }

    public Role getHandlerRole() {
        return handlerRole;
    }
}
