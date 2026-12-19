package com.inflationshield.service;

import com.inflationshield.account.AccountPrincipal;
import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Investor;
import com.inflationshield.repository.UserAccountRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/** Loads the logged-in account. Call from inside a transaction. */
@Service
public class CurrentUserService {

    private final UserAccountRepository accounts;

    public CurrentUserService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    /**
     * The logged-in account.
     *
     * @throws AccessDeniedException if nobody is logged in or the account was disabled
     */
    public UserAccount current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AccountPrincipal principal)) {
            throw new AccessDeniedException("Not logged in");
        }
        UserAccount account = accounts.findById(principal.getAccountId())
                .orElseThrow(() -> new AccessDeniedException("Account no longer exists"));
        if (!account.isEnabled()) {
            throw new AccessDeniedException("Account is disabled");
        }
        return account;
    }

    /** The investor record of the logged-in INVESTOR account. */
    public Investor currentInvestor() {
        Investor investor = current().getInvestor();
        if (investor == null) {
            throw new AccessDeniedException("Only investors have a portfolio");
        }
        return investor;
    }
}
