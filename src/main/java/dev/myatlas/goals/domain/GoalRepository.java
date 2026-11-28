package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import dev.myatlas.goals.GoalStatus;

public interface GoalRepository extends JpaRepository<Goal, UUID>, JpaSpecificationExecutor<Goal> {

	Optional<Goal> findByIdAndOwnerId(UUID id, UUID ownerId);

	List<Goal> findByOwnerIdAndStatusIn(UUID ownerId, Collection<GoalStatus> statuses);

	List<Goal> findByOwnerIdAndIdIn(UUID ownerId, Collection<UUID> ids);

}
