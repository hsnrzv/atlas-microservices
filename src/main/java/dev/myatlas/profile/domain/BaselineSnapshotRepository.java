package dev.myatlas.profile.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BaselineSnapshotRepository extends JpaRepository<BaselineSnapshot, UUID> {

	List<BaselineSnapshot> findByOwnerIdOrderByCapturedAtDesc(UUID ownerId);

}
