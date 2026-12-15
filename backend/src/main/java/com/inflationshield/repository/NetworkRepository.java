package com.inflationshield.repository;

import com.inflationshield.ecosystem.Network;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NetworkRepository extends JpaRepository<Network, Long> {
}
