package dev.myatlas.profile.api;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.application.ProfileView;

/** The owner's profile (API-CONTRACT §9.2). */
record ProfileResponse(@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String displayName,
		@Schema(requiredMode = RequiredMode.REQUIRED) Preferences preferences,
		@Schema(requiredMode = RequiredMode.REQUIRED) PersonalContext personalContext,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static ProfileResponse of(ProfileView view) {
		return new ProfileResponse(view.displayName(), view.preferences(), view.personalContext(), view.version());
	}

}
