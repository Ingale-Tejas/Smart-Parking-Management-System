package com.smartparking.repository;

import com.smartparking.entity.PricingConfig;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for reading and updating dynamic pricing & parking rules in MySQL.
 */
public interface PricingConfigRepository extends JpaRepository<PricingConfig, Long> {
}
