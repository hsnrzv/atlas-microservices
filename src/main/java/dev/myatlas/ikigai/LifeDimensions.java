package dev.myatlas.ikigai;

import java.util.List;
import java.util.Set;

import dev.myatlas.shared.OwnerId;

/** Published API of the ikigai module. */
public interface LifeDimensions {

	/** The owner's seven areas in display order. */
	List<IkigaiArea> areas(OwnerId owner);

	/** Marks exactly {@code keys} as the owner's focus areas (onboarding step {@code areas}, FQ-17). */
	void setFocused(OwnerId owner, Set<IkigaiAreaKey> keys);

}
