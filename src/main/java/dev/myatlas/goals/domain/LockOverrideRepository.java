package dev.myatlas.goals.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LockOverrideRepository extends JpaRepository<LockOverride, UUID> {

	List<LockOverride> findByGoalIdAndRevokedAtIsNull(UUID goalId);

	List<LockOverride> findByGoalIdInAndRevokedAtIsNull(Collection<UUID> goalIds);

	Optional<LockOverride> findByNodeIdAndRevokedAtIsNull(UUID nodeId);

}
