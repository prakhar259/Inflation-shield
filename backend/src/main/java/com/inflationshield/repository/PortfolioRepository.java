package com.inflationshield.repository;

import com.inflationshield.domain.Portfolio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PortfolioRepository extends JpaRepository<Portfolio, Long> {

    Optional<Portfolio> findByInvestorId(Long investorId);
}
