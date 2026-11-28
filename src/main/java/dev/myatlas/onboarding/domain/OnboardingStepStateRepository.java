package dev.myatlas.onboarding.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OnboardingStepStateRepository extends JpaRepository<OnboardingStepState, OnboardingStepState.Key> {

	List<OnboardingStepState> findByOwnerId(UUID ownerId);

}
