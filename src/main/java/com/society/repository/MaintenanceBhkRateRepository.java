package com.society.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.society.entity.MaintenanceBhkRate;
import com.society.entityenum.BhkType;

public interface MaintenanceBhkRateRepository extends JpaRepository<MaintenanceBhkRate, Integer> {
	  List<MaintenanceBhkRate> findBySociety_SocietyId(Integer societyId);
	  Optional<MaintenanceBhkRate> findBySociety_SocietyIdAndBhkType(Integer societyId, BhkType bhkType);
}
