package dev.myatlas.finance.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectionSnapshotRepository extends JpaRepository<ProjectionSnapshot, UUID> {

	Optional<ProjectionSnapshot> findByIdAndOwnerId(UUID id, UUID ownerId);

	Page<ProjectionSnapshot> findByOwnerId(UUID ownerId, Pageable pageable);

	Page<ProjectionSnapshot> findByOwnerIdAndScenarioId(UUID ownerId, UUID scenarioId, Pageable pageable);

}
