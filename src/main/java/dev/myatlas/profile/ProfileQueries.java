package dev.myatlas.profile;

import dev.myatlas.shared.OwnerId;

/** Published read API of the profile module, e.g. for the dashboard's {@code today}. */
public interface ProfileQueries {

	/** The owner's preferences, or {@link Preferences#DEFAULTS} if none are stored. */
	Preferences preferences(OwnerId owner);

}
