package dev.myatlas.profile;

import dev.myatlas.shared.OwnerId;

/**
 * What the onboarding wizard may change in the profile (API-CONTRACT §9.3). Callers validate the values with Bean
 * Validation first; each call runs in the caller's transaction.
 */
public interface ProfileOnboarding {

	/** Replaces the preferences as a whole. */
	void replacePreferences(OwnerId owner, Preferences preferences);

	/** Replaces the personal context as a whole ({@link PersonalContext#EMPTY} clears it). */
	void replacePersonalContext(OwnerId owner, PersonalContext personalContext);

	/** Appends a baseline snapshot of the current preferences and personal context. */
	void captureBaseline(OwnerId owner, BaselineReason reason);

}
