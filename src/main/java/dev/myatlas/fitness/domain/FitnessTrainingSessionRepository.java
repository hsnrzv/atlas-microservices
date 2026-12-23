package dev.myatlas.fitness.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FitnessTrainingSessionRepository
		extends JpaRepository<FitnessTrainingSession, UUID>, JpaSpecificationExecutor<FitnessTrainingSession> {

	Optional<FitnessTrainingSession> findByIdAndOwnerId(UUID id, UUID ownerId);

}
