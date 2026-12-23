package dev.myatlas.freelance.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FreelanceProjectRepository
		extends JpaRepository<FreelanceProject, UUID>, JpaSpecificationExecutor<FreelanceProject> {

	/** An income link: the impact and the project it belongs to. */
	interface IncomeLink {

		UUID getImpactId();

		UUID getProjectId();

	}

	@Query("""
			select i.impactId as impactId, p.id as projectId from FreelanceProject p join p.incomes i
			where p.ownerId = :ownerId and i.impactId in :impactIds""")
	List<IncomeLink> incomeLinks(@Param("ownerId") UUID ownerId, @Param("impactIds") Collection<UUID> impactIds);

	Optional<FreelanceProject> findByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByIdAndOwnerId(UUID id, UUID ownerId);

	List<FreelanceProject> findByOwnerId(UUID ownerId);

	List<FreelanceProject> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<FreelanceProject> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
