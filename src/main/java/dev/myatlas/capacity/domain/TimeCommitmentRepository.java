package dev.myatlas.capacity.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TimeCommitmentRepository extends JpaRepository<TimeCommitment, UUID> {

	Page<TimeCommitment> findByOwnerId(UUID ownerId, Pageable pageable);

	Optional<TimeCommitment> findByIdAndOwnerId(UUID id, UUID ownerId);

	/** The owner's commitments that may take place between {@code from} and {@code to} (inclusive). */
	@Query("""
			select c from TimeCommitment c where c.ownerId = :ownerId and c.effectiveFrom <= :to
			and (c.effectiveFrom >= :from or c.effectiveTo >= :from
			  or (c.effectiveTo is null and c.recurrence = dev.myatlas.capacity.domain.CommitmentRecurrence.WEEKLY))""")
	List<TimeCommitment> findInPeriod(UUID ownerId, LocalDate from, LocalDate to);

}
