package dev.myatlas.property.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PropertyCandidateRepository
		extends JpaRepository<PropertyCandidate, UUID>, JpaSpecificationExecutor<PropertyCandidate> {

	Optional<PropertyCandidate> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<PropertyCandidate> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<PropertyCandidate> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
