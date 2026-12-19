package com.inflationshield.repository;

import com.inflationshield.account.Role;
import com.inflationshield.account.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

    Optional<UserAccount> findByInvestorId(Long investorId);

    List<UserAccount> findByEnterpriseId(Long enterpriseId);

    List<UserAccount> findByRoleAndEnterpriseNetworkIdOrderByIdAsc(Role role, Long networkId);

    long countByOrganizationId(Long organizationId);
}
