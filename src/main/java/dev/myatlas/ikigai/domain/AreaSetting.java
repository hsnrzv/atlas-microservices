package dev.myatlas.ikigai.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import dev.myatlas.ikigai.IkigaiArea;
import dev.myatlas.ikigai.IkigaiAreaKey;

/** The owner's settings of one Life Dimension; {@code null} label or colour means the canonical default. */
@Entity
@Table(name = "ikigai_area")
@IdClass(AreaSetting.Key.class)
public class AreaSetting {

	@Id
	private UUID ownerId;

	@Id
	@Enumerated(EnumType.STRING)
	private IkigaiAreaKey areaKey;

	private String label;

	private String colorToken;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private int sortOrder;

	private boolean hidden;

	private boolean focused;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private Long version;

	protected AreaSetting() {
	}

	public IkigaiAreaKey getAreaKey() {
		return areaKey;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public boolean isFocused() {
		return focused;
	}

	public long getVersion() {
		return version;
	}

	public void rename(String label, Instant now) {
		this.label = label;
		touch(now);
	}

	public void recolour(String colorToken, Instant now) {
		this.colorToken = colorToken;
		touch(now);
	}

	public void moveTo(int sortOrder, Instant now) {
		this.sortOrder = sortOrder;
		touch(now);
	}

	public void hide(boolean hidden, Instant now) {
		this.hidden = hidden;
		touch(now);
	}

	public void focus(boolean focused, Instant now) {
		if (this.focused != focused) {
			this.focused = focused;
			touch(now);
		}
	}

	private void touch(Instant now) {
		this.updatedAt = now;
	}

	public IkigaiArea toArea() {
		return new IkigaiArea(areaKey, label == null ? areaKey.defaultLabel() : label,
				colorToken == null ? areaKey.defaultColorToken() : colorToken, sortOrder, hidden, focused, version);
	}

	/** Composite primary key. */
	public static class Key implements Serializable {

		private UUID ownerId;

		private IkigaiAreaKey areaKey;

		protected Key() {
		}

		public Key(UUID ownerId, IkigaiAreaKey areaKey) {
			this.ownerId = ownerId;
			this.areaKey = areaKey;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Key key && Objects.equals(ownerId, key.ownerId) && areaKey == key.areaKey;
		}

		@Override
		public int hashCode() {
			return Objects.hash(ownerId, areaKey);
		}

	}

}
