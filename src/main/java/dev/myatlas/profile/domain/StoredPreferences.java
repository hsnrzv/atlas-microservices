package dev.myatlas.profile.domain;

import java.time.DayOfWeek;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.profile.MeasurementSystem;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.Theme;

/** Row of {@code profile_preferences} (1:1 with the owner). */
@Entity
@Table(name = "profile_preferences")
public class StoredPreferences {

	@Id
	private UUID ownerId;

	private String locale;

	private String timezone;

	private String currency;

	@Enumerated(EnumType.STRING)
	private DayOfWeek weekStart;

	@Enumerated(EnumType.STRING)
	private MeasurementSystem measurementSystem;

	@Enumerated(EnumType.STRING)
	private Theme theme;

	protected StoredPreferences() {
	}

	public StoredPreferences(UUID ownerId, Preferences preferences) {
		this.ownerId = ownerId;
		replace(preferences);
	}

	public final void replace(Preferences preferences) {
		this.locale = preferences.locale();
		this.timezone = preferences.timezone();
		this.currency = preferences.currency();
		this.weekStart = preferences.weekStart();
		this.measurementSystem = preferences.measurementSystem();
		this.theme = preferences.theme();
	}

	public Preferences toPreferences() {
		return new Preferences(locale, timezone, currency, weekStart, measurementSystem, theme);
	}

}
