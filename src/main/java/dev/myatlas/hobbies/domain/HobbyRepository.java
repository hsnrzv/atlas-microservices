package dev.myatlas.hobbies.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface HobbyRepository extends JpaRepository<Hobby, UUID>, JpaSpecificationExecutor<Hobby> {

	Optional<Hobby> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<Hobby> findByOwnerIdAndStatus(UUID ownerId, HobbyStatus status, Sort sort);

	boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(UUID ownerId, String name, UUID id);

	List<Hobby> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<Hobby> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
