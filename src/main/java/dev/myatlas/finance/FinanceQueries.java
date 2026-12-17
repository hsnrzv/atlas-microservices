package dev.myatlas.finance;

import java.time.YearMonth;
import java.util.List;

import dev.myatlas.shared.OwnerId;

/** Published read API of the finance module for read models in other modules (dashboard, Connections). */
public interface FinanceQueries {

	/**
	 * The month's figures per currency (BE-6.20): the baseline and committed impacts as in the projection without a
	 * scenario, and the planned and scenario impacts separately; {@code null} when the month has no figures.
	 */
	MoneySnapshot monthSnapshot(OwnerId owner, YearMonth month);

	/** The owner's goal impacts in every state, by effective date (BE-6.21). */
	List<GoalImpactSummary> goalImpacts(OwnerId owner);

}
