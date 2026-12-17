package dev.myatlas.capacity;

/** Why a week's plan does not fit its availability; the summary only reports, it never reschedules. */
public enum CapacityConflictType {

	/** Time is planned or committed but no availability entry is in effect. */
	NO_AVAILABILITY,

	/** Fixed commitments alone need more time than is available. */
	COMMITMENTS_EXCEED_AVAILABILITY,

	/** Planned goal time exceeds the free time (available minus committed, at least 0). */
	OVER_CAPACITY

}
