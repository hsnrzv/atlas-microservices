package dev.myatlas.profile;

import dev.myatlas.shared.OwnerId;

/** Published after the owner's preferences changed (time zone, currency, ...). */
public record PreferencesChanged(OwnerId owner, Preferences preferences) {
}
