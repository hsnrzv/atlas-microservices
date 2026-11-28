package dev.myatlas.profile.domain;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import dev.myatlas.profile.BaselineReason;

/** Immutable snapshot of preferences and personal context (D-7); rows are only ever inserted. */
@Entity
@Table(name = "profile_baseline_snapshot")
public class BaselineSnapshot {

	/** Version of the {@code payload} layout. */
	public static final short SCHEMA_VERSION = 1;

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, updatable = false)
	private Instant capturedAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private BaselineReason reason;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false, updatable = false)
	private short schemaVersion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, updatable = false)
	private String payload;

	protected BaselineSnapshot() {
	}

	public BaselineSnapshot(UUID id, UUID ownerId, Instant capturedAt, BaselineReason reason, String payload) {
		this.id = id;
		this.ownerId = ownerId;
		this.capturedAt = capturedAt;
		this.reason = reason;
		this.schemaVersion = SCHEMA_VERSION;
		this.payload = payload;
	}

	public BaselineReason getReason() {
		return reason;
	}

	public String getPayload() {
		return payload;
	}

	public Instant getCapturedAt() {
		return capturedAt;
	}

}
