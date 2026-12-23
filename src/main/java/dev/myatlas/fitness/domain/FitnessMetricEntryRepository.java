package dev.myatlas.fitness.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FitnessMetricEntryRepository
		extends JpaRepository<FitnessMetricEntry, UUID>, JpaSpecificationExecutor<FitnessMetricEntry> {

	Optional<FitnessMetricEntry> findByIdAndMetricIdAndOwnerId(UUID id, UUID metricId, UUID ownerId);

	long countByMetricId(UUID metricId);

	boolean existsByMetricId(UUID metricId);

}
