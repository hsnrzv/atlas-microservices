package dev.myatlas.finance;

import dev.myatlas.shared.OwnerId;

/**
 * What the onboarding wizard may change in finance (API-CONTRACT §9.3, B-10). Callers validate the request with Bean
 * Validation first; the call runs in the caller's transaction.
 */
public interface FinanceOnboarding {

	/** Replaces the financial baseline as a whole, without a version check. */
	void replaceBaseline(OwnerId owner, FinancialBaselineRequest baseline);

}
