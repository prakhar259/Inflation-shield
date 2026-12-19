package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.dto.AuthDtos.MeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile of the logged-in account. */
@Service
public class AccountService {

    private final CurrentUserService currentUser;

    public AccountService(CurrentUserService currentUser) {
        this.currentUser = currentUser;
    }

    /** Who is logged in, their role and where they sit in the ecosystem. */
    @Transactional(readOnly = true)
    public MeResponse me() {
        UserAccount a = currentUser.current();
        return new MeResponse(a.getId(), a.getUsername(), a.getFullName(), a.getRole(),
                a.getOrganization() == null ? null : a.getOrganization().getName(),
                a.getEnterprise() == null ? null : a.getEnterprise().getName(),
                a.getNetwork() == null ? null : a.getNetwork().getName(),
                a.getInvestor() == null ? null : a.getInvestor().getId());
    }
}
