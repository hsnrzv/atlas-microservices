package dev.myatlas.fitness.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FitnessProfileRepository extends JpaRepository<FitnessProfile, UUID> {

	Optional<FitnessProfile> findByOwnerId(UUID ownerId);

	List<FitnessProfile> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<FitnessProfile> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
