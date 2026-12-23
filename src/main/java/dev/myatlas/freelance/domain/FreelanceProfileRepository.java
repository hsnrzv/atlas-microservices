package dev.myatlas.freelance.domain;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FreelanceProfileRepository extends JpaRepository<FreelanceProfile, UUID> {

	Optional<FreelanceProfile> findByOwnerId(UUID ownerId);

	Optional<FreelanceProfile> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	Optional<FreelanceProfile> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
