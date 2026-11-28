package dev.myatlas.profile.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** The owner: one row per token issuer and subject (ADR-0005). Its version is the profile's {@code ETag}. */
@Entity
@Table(name = "profile_app_user")
public class AppUser {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private String issuer;

	@Column(nullable = false, updatable = false)
	private String subject;

	private String displayName;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected AppUser() {
	}

	public UUID getId() {
		return id;
	}

	public String getDisplayName() {
		return displayName;
	}

	public long getVersion() {
		return version;
	}

	/** Records a change of the profile (any part of it), which also moves the profile's version on. */
	public void changed(String displayName, Instant now) {
		this.displayName = displayName;
		this.updatedAt = now;
	}

}
