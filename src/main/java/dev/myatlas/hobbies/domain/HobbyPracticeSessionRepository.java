package dev.myatlas.hobbies.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface HobbyPracticeSessionRepository
		extends JpaRepository<HobbyPracticeSession, UUID>, JpaSpecificationExecutor<HobbyPracticeSession> {

	Optional<HobbyPracticeSession> findByIdAndOwnerIdAndHobbyId(UUID id, UUID ownerId, UUID hobbyId);

	List<HobbyPracticeSession> findByOwnerIdAndOccurredOnBetween(UUID ownerId, LocalDate from, LocalDate to);

}
