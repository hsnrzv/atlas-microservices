package dev.myatlas.finance.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScenarioRepository extends JpaRepository<Scenario, UUID> {

	Optional<Scenario> findByIdAndOwnerId(UUID id, UUID ownerId);

	Page<Scenario> findByOwnerId(UUID ownerId, Pageable pageable);

	boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(UUID ownerId, String name, UUID id);

}
