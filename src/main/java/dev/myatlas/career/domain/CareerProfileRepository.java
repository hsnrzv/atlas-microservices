package dev.myatlas.career.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CareerProfileRepository extends JpaRepository<CareerProfile, UUID> {

	Optional<CareerProfile> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

}
