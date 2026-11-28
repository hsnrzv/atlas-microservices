package dev.myatlas.onboarding.domain;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OnboardingProgressRepository extends JpaRepository<OnboardingProgress, UUID> {
}
