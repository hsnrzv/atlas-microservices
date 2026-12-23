package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NoteRepository extends JpaRepository<Note, UUID> {

	Page<Note> findByGoalId(UUID goalId, Pageable pageable);

	Page<Note> findByGoalIdAndNodeId(UUID goalId, UUID nodeId, Pageable pageable);

	List<Note> findByGoalIdInOrderByCreatedAtAscIdAsc(Collection<UUID> goalIds);

	Optional<Note> findByIdAndGoalId(UUID id, UUID goalId);

	/** {@code [nodeId, count]} of the goal's node notes. */
	@Query("select n.nodeId, count(n) from Note n where n.goalId = :goalId and n.nodeId is not null group by n.nodeId")
	List<Object[]> countByNode(UUID goalId);

}
