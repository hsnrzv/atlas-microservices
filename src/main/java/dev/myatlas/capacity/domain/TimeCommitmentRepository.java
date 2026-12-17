package dev.myatlas.capacity.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeCommitmentRepository extends JpaRepository<TimeCommitment, UUID> {

	Page<TimeCommitment> findByOwnerId(UUID ownerId, Pageable pageable);

	Optional<TimeCommitment> findByIdAndOwnerId(UUID id, UUID ownerId);

}
