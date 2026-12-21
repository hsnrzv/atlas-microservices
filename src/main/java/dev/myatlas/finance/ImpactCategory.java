package dev.myatlas.finance;

/**
 * What a goal impact changes (project-instruction §7.2). {@code ASSET} and {@code LIABILITY} are stocks, not cash
 * flows, and are therefore not part of the monthly projection.
 */
public enum ImpactCategory {

	INCOME, EXPENSE, SAVINGS, ASSET, LIABILITY, DEBT_SERVICE, ONE_TIME_COST;

	/** Whether the impact moves money every period it is active (or on its schedule). */
	public boolean isCashFlow() {
		return this != ASSET && this != LIABILITY;
	}

}
