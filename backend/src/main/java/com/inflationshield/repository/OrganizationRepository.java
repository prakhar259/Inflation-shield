package com.inflationshield.repository;

import com.inflationshield.ecosystem.Organization;
import com.inflationshield.ecosystem.OrganizationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findFirstByTypeAndEnterpriseNetworkIdOrderByIdAsc(OrganizationType type, Long networkId);

    List<Organization> findByEnterpriseId(Long enterpriseId);
}
