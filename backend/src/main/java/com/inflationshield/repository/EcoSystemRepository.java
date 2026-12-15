package com.inflationshield.repository;

import com.inflationshield.ecosystem.EcoSystem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EcoSystemRepository extends JpaRepository<EcoSystem, Long> {

    Optional<EcoSystem> findFirstByOrderByIdAsc();
}
