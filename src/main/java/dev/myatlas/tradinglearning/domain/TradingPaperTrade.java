package dev.myatlas.tradinglearning.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.shared.Ids;

/**
 * A paper trade, or a real trade written down for review. Prices, quantity and fees are what the owner entered; the
 * result is derived by {@link TradeResultCalculator} and is information only. Deleting the topic clears
 * {@code topicId} in the database.
 */
@Entity
@Table(name = "trading_paper_trade")
public class TradingPaperTrade {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TradeMode mode;

	@Column(nullable = false)
	private String instrument;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TradeDirection direction;

	@Column(nullable = false)
	private LocalDate openedOn;

	private LocalDate closedOn;

	@Column(nullable = false)
	private BigDecimal entryPrice;

	private BigDecimal exitPrice;

	@Column(nullable = false)
	private BigDecimal quantity;

	private BigDecimal stopPrice;

	private BigDecimal fees;

	@Column(nullable = false)
	private String currency;

	private String setup;

	private String rationale;

	private String lessons;

	private UUID topicId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected TradingPaperTrade() {
	}

	public TradingPaperTrade(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public TradeMode getMode() {
		return mode;
	}

	public String getInstrument() {
		return instrument;
	}

	public TradeDirection getDirection() {
		return direction;
	}

	public LocalDate getOpenedOn() {
		return openedOn;
	}

	public LocalDate getClosedOn() {
		return closedOn;
	}

	public boolean isOpen() {
		return closedOn == null;
	}

	public BigDecimal getEntryPrice() {
		return entryPrice;
	}

	public BigDecimal getExitPrice() {
		return exitPrice;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public BigDecimal getStopPrice() {
		return stopPrice;
	}

	public BigDecimal getFees() {
		return fees;
	}

	public String getCurrency() {
		return currency;
	}

	public String getSetup() {
		return setup;
	}

	public String getRationale() {
		return rationale;
	}

	public String getLessons() {
		return lessons;
	}

	public UUID getTopicId() {
		return topicId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version == null ? 0 : version;
	}

	/** The derived result, percentage, initial risk and R-multiple. */
	public TradeResultCalculator.Result result() {
		return TradeResultCalculator.calculate(direction, entryPrice, exitPrice, quantity, stopPrice, fees);
	}

	public void edit(Values values, Instant now) {
		apply(values);
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.mode = values.mode();
		this.instrument = values.instrument();
		this.direction = values.direction();
		this.openedOn = values.openedOn();
		this.closedOn = values.closedOn();
		this.entryPrice = values.entryPrice();
		this.exitPrice = values.exitPrice();
		this.quantity = values.quantity();
		this.stopPrice = values.stopPrice();
		this.fees = values.fees();
		this.currency = values.currency();
		this.setup = values.setup();
		this.rationale = values.rationale();
		this.lessons = values.lessons();
		this.topicId = values.topicId();
	}

	/** The editable state of a trade. */
	public record Values(TradeMode mode, String instrument, TradeDirection direction, LocalDate openedOn,
			LocalDate closedOn, BigDecimal entryPrice, BigDecimal exitPrice, BigDecimal quantity, BigDecimal stopPrice,
			BigDecimal fees, String currency, String setup, String rationale, String lessons, UUID topicId) {
	}

}
