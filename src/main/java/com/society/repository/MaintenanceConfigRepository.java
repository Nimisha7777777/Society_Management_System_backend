package com.society.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.society.entity.MaintenanceConfig;

import java.util.Optional;

public interface MaintenanceConfigRepository extends JpaRepository<MaintenanceConfig, Integer> {
    Optional<MaintenanceConfig> findBySociety_SocietyId(Integer societyId);
}