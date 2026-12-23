package dev.myatlas.tradinglearning.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Derives a trade's figures from what the owner entered (pure and deterministic):
 * <ul>
 * <li>{@code result} = (exit − entry) × quantity × (+1 long, −1 short) − fees; {@code null} while open;</li>
 * <li>{@code resultPercent} = result ÷ (entry × quantity) × 100;</li>
 * <li>{@code initialRisk} = |entry − stop| × quantity; {@code null} without a stop;</li>
 * <li>{@code rMultiple} = result ÷ initialRisk; {@code null} while open or without a stop.</li>
 * </ul>
 * Amounts are rounded half-even to {@value #AMOUNT_SCALE} decimals, percentages and R-multiples to
 * {@value #RATIO_SCALE}; ratios are computed from the unrounded values. Nothing here predicts anything.
 */
public final class TradeResultCalculator {

	public static final int AMOUNT_SCALE = 4;

	public static final int RATIO_SCALE = 2;

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private TradeResultCalculator() {
	}

	public static Result calculate(TradeDirection direction, BigDecimal entryPrice, BigDecimal exitPrice,
			BigDecimal quantity, BigDecimal stopPrice, BigDecimal fees) {
		Objects.requireNonNull(direction, "direction");
		Objects.requireNonNull(entryPrice, "entryPrice");
		Objects.requireNonNull(quantity, "quantity");
		BigDecimal risk = stopPrice == null ? null : entryPrice.subtract(stopPrice).abs().multiply(quantity);
		BigDecimal initialRisk = risk == null ? null : risk.setScale(AMOUNT_SCALE, RoundingMode.HALF_EVEN);
		if (exitPrice == null) {
			return new Result(null, null, initialRisk, null);
		}
		BigDecimal gross = exitPrice.subtract(entryPrice).multiply(quantity);
		if (direction == TradeDirection.SHORT) {
			gross = gross.negate();
		}
		BigDecimal net = fees == null ? gross : gross.subtract(fees);
		BigDecimal percent = net.multiply(HUNDRED)
			.divide(entryPrice.multiply(quantity), RATIO_SCALE, RoundingMode.HALF_EVEN);
		BigDecimal rMultiple = risk == null || risk.signum() == 0 ? null
				: net.divide(risk, RATIO_SCALE, RoundingMode.HALF_EVEN);
		return new Result(net.setScale(AMOUNT_SCALE, RoundingMode.HALF_EVEN), percent, initialRisk, rMultiple);
	}

	/** A trade's derived figures; see {@link TradeResultCalculator}. */
	public record Result(BigDecimal result, BigDecimal resultPercent, BigDecimal initialRisk, BigDecimal rMultiple) {

		public boolean isWin() {
			return result != null && result.signum() > 0;
		}

		public boolean isLoss() {
			return result != null && result.signum() < 0;
		}

	}

}
