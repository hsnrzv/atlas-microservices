package dev.myatlas.goals.domain;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChangeLogRepository extends JpaRepository<ChangeLogEntry, UUID> {

	Page<ChangeLogEntry> findByGoalId(UUID goalId, Pageable pageable);

}
