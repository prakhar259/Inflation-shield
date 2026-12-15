package com.inflationshield.repository;

import com.inflationshield.domain.PlannedInstallment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PlannedInstallmentRepository extends JpaRepository<PlannedInstallment, Long> {

    List<PlannedInstallment> findByPortfolioIdOrderByDueDateAsc(Long portfolioId);

    List<PlannedInstallment> findByExecutedFalseAndDueDateLessThanEqual(LocalDate date);
}
