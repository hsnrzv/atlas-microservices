package dev.myatlas.finance.application;

import dev.myatlas.finance.ImpactState;

/** Impact states a client may set directly; {@code REALIZED} uses {@code POST …/realize}. */
public enum SettableImpactState {

	PLANNED, SCENARIO, COMMITTED;

	ImpactState toState() {
		return ImpactState.valueOf(name());
	}

}
