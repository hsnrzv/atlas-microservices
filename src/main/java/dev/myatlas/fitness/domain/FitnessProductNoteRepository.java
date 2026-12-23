package dev.myatlas.fitness.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FitnessProductNoteRepository
		extends JpaRepository<FitnessProductNote, UUID>, JpaSpecificationExecutor<FitnessProductNote> {

	Optional<FitnessProductNote> findByIdAndOwnerId(UUID id, UUID ownerId);

}
