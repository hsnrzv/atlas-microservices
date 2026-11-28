package dev.myatlas.onboarding.domain;

import java.util.Arrays;
import java.util.Optional;

/** The wizard steps in order (DB-2.2, FQ-17); {@link #key()} is the wire and database value. */
public enum StepKey {

	AREAS("areas"), PREFERENCES("preferences"), PERSONAL_CONTEXT("personal-context"),
	FINANCIAL_BASELINE("financial-baseline");

	private final String key;

	StepKey(String key) {
		this.key = key;
	}

	public String key() {
		return key;
	}

	public static Optional<StepKey> fromKey(String key) {
		return Arrays.stream(values()).filter(step -> step.key.equals(key)).findFirst();
	}

}
