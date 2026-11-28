package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NodeDependencyRepository extends JpaRepository<NodeDependency, UUID> {

	List<NodeDependency> findByGoalIdOrderByCreatedAtAscIdAsc(UUID goalId);

	List<NodeDependency> findByGoalIdIn(Collection<UUID> goalIds);

	Optional<NodeDependency> findByIdAndGoalId(UUID id, UUID goalId);

}
