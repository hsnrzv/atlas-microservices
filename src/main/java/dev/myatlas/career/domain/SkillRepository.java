package dev.myatlas.career.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, UUID> {

	Page<Skill> findByOwnerId(UUID ownerId, Pageable pageable);

	Page<Skill> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId, Pageable pageable);

	Optional<Skill> findByIdAndOwnerId(UUID id, UUID ownerId);

	boolean existsByOwnerIdAndNameIgnoreCaseAndIdNot(UUID ownerId, String name, UUID id);

	long countByOwnerIdAndIdIn(UUID ownerId, Collection<UUID> ids);

	List<Skill> findByOwnerIdAndIdIn(UUID ownerId, Collection<UUID> ids);

	List<Skill> findByOwnerIdAndGoalId(UUID ownerId, UUID goalId);

	List<Skill> findByOwnerIdAndNodeIdIn(UUID ownerId, Collection<UUID> nodeIds);

}
