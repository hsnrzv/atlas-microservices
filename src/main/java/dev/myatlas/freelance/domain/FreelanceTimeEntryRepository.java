package dev.myatlas.freelance.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FreelanceTimeEntryRepository
		extends JpaRepository<FreelanceTimeEntry, UUID>, JpaSpecificationExecutor<FreelanceTimeEntry> {

	/** Minutes and last day worked per project. */
	interface ProjectTime {

		UUID getProjectId();

		long getMinutes();

		LocalDate getLastWorkedOn();

	}

	Optional<FreelanceTimeEntry> findByIdAndProjectIdAndOwnerId(UUID id, UUID projectId, UUID ownerId);

	@Query("""
			select e.projectId as projectId, sum(e.durationMinutes) as minutes, max(e.occurredOn) as lastWorkedOn
			from FreelanceTimeEntry e where e.ownerId = :ownerId and e.projectId in :projectIds group by e.projectId""")
	List<ProjectTime> totals(@Param("ownerId") UUID ownerId, @Param("projectIds") Collection<UUID> projectIds);

	@Query("""
			select e.projectId as projectId, sum(e.durationMinutes) as minutes, max(e.occurredOn) as lastWorkedOn
			from FreelanceTimeEntry e where e.ownerId = :ownerId and e.occurredOn between :from and :to
			group by e.projectId""")
	List<ProjectTime> totalsBetween(@Param("ownerId") UUID ownerId, @Param("from") LocalDate from,
			@Param("to") LocalDate to);

}
