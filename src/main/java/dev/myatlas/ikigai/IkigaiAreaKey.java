package dev.myatlas.ikigai;

import java.util.Locale;

/** The seven canonical Life Dimensions; the declaration order is the default display order. */
public enum IkigaiAreaKey {

	CAREER("Career / Profession"), FINANCE("Finance"), HEALTH("Health"), LOVE("Love / Partnership"),
	PASSION("Passion"), FRIENDSHIP("Friendship"), FAMILY("Family");

	private final String defaultLabel;

	IkigaiAreaKey(String defaultLabel) {
		this.defaultLabel = defaultLabel;
	}

	public String defaultLabel() {
		return defaultLabel;
	}

	/** The design token of the area's colour, e.g. {@code area-career}. */
	public String defaultColorToken() {
		return "area-" + name().toLowerCase(Locale.ROOT);
	}

	/** Default display position, starting at 1. */
	public int defaultSortOrder() {
		return ordinal() + 1;
	}

}
