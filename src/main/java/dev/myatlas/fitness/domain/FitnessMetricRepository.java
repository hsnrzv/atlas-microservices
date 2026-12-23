package dev.myatlas.fitness.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FitnessMetricRepository
		extends JpaRepository<FitnessMetric, UUID>, JpaSpecificationExecutor<FitnessMetric> {

	Optional<FitnessMetric> findByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(UUID ownerId, String name, UUID id);

	List<FitnessMetric> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<FitnessMetric> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
