package dev.myatlas.profile.domain;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredPreferencesRepository extends JpaRepository<StoredPreferences, UUID> {
}
