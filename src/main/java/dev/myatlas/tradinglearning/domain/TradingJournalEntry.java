package dev.myatlas.tradinglearning.domain;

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
 * A study note, reflection or rule change, optionally with the minutes studied and the topic it belongs to. Deleting
 * the topic clears {@code topicId} in the database (without a version increase; the reference is informational).
 */
@Entity
@Table(name = "trading_journal_entry")
public class TradingJournalEntry {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false)
	private LocalDate occurredOn;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private JournalEntryKind kind;

	@Column(nullable = false)
	private String title;

	private String body;

	private Integer studyMinutes;

	private UUID topicId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected TradingJournalEntry() {
	}

	public TradingJournalEntry(UUID ownerId, Values values, Instant now) {
		this.id = Ids.newId();
		this.ownerId = ownerId;
		this.createdAt = now;
		this.updatedAt = now;
		apply(values);
	}

	public UUID getId() {
		return id;
	}

	public LocalDate getOccurredOn() {
		return occurredOn;
	}

	public JournalEntryKind getKind() {
		return kind;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public Integer getStudyMinutes() {
		return studyMinutes;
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

	public void edit(Values values, Instant now) {
		apply(values);
		this.updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
	}

	private void apply(Values values) {
		this.occurredOn = values.occurredOn();
		this.kind = values.kind();
		this.title = values.title();
		this.body = values.body();
		this.studyMinutes = values.studyMinutes();
		this.topicId = values.topicId();
	}

	/** The editable state of a journal entry. */
	public record Values(LocalDate occurredOn, JournalEntryKind kind, String title, String body, Integer studyMinutes,
			UUID topicId) {
	}

}
