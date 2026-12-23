package dev.myatlas.freelance.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FreelanceProjectRepository
		extends JpaRepository<FreelanceProject, UUID>, JpaSpecificationExecutor<FreelanceProject> {

	Optional<FreelanceProject> findByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByIdAndOwnerId(UUID id, UUID ownerId);

	List<FreelanceProject> findByOwnerId(UUID ownerId);

	List<FreelanceProject> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<FreelanceProject> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
