package dev.myatlas.capacity.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WeeklyAvailabilityRepository extends JpaRepository<WeeklyAvailability, UUID> {

	List<WeeklyAvailability> findByOwnerIdOrderByEffectiveFromAsc(UUID ownerId);

	@Modifying
	@Query("delete from WeeklyAvailability w where w.ownerId = :ownerId")
	int deleteByOwnerId(UUID ownerId);

}
