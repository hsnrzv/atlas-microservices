package dev.myatlas.profile.application;

import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;

/** The owner's profile as one value. */
public record ProfileView(String displayName, Preferences preferences, PersonalContext personalContext,
		long version) {
}
