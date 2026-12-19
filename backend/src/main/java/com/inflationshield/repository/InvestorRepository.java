package com.inflationshield.repository;

import com.inflationshield.domain.Investor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvestorRepository extends JpaRepository<Investor, Long> {

    List<Investor> findByAdvisorIdOrderByFullNameAsc(Long advisorId);
}
