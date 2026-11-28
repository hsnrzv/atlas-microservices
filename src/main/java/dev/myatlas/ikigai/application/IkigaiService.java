package dev.myatlas.ikigai.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.ikigai.IkigaiArea;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.LifeDimensions;
import dev.myatlas.ikigai.domain.AreaSetting;
import dev.myatlas.ikigai.domain.AreaSettingRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;

/** Life Dimension settings (BE-3.20). The seven rows of an owner are created on first access. */
@Service
@Transactional
public class IkigaiService implements LifeDimensions {

	private final AreaSettingRepository settings;

	private final JdbcClient jdbc;

	private final Clock clock;

	IkigaiService(AreaSettingRepository settings, JdbcClient jdbc, Clock clock) {
		this.settings = settings;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	public List<IkigaiArea> areas(OwnerId owner) {
		return rows(owner).stream().map(AreaSetting::toArea).toList();
	}

	@Override
	public void setFocused(OwnerId owner, Set<IkigaiAreaKey> keys) {
		Instant now = clock.instant();
		rows(owner).forEach(row -> row.focus(keys.contains(row.getAreaKey()), now));
	}

	/** {@code PATCH /ikigai/areas/{areaKey}} ({@code If-Match} required). */
	public IkigaiArea patch(OwnerId owner, IkigaiAreaKey key, String ifMatch, AreaPatch patch) {
		ensureRows(owner);
		AreaSetting row = settings.findByOwnerIdAndAreaKey(owner.value(), key)
			.orElseThrow(() -> AtlasException.notFound("Life Dimension"));
		ETags.requireMatch(ifMatch, row.getVersion());
		List<FieldViolation> errors = new ArrayList<>();
		requirePresentNotNull(patch, "sortOrder", patch.getSortOrder(), errors);
		requirePresentNotNull(patch, "hidden", patch.getHidden(), errors);
		requirePresentNotNull(patch, "focused", patch.getFocused(), errors);
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		Instant now = clock.instant();
		if (patch.has("label")) {
			row.rename(patch.getLabel() == null ? null : patch.getLabel().strip(), now);
		}
		if (patch.has("colorToken")) {
			row.recolour(patch.getColorToken(), now);
		}
		if (patch.has("sortOrder")) {
			row.moveTo(patch.getSortOrder(), now);
		}
		if (patch.has("hidden")) {
			row.hide(patch.getHidden(), now);
		}
		if (patch.has("focused")) {
			row.focus(patch.getFocused(), now);
		}
		settings.flush();
		return row.toArea();
	}

	private static void requirePresentNotNull(AreaPatch patch, String field, Object value,
			List<FieldViolation> errors) {
		if (patch.has(field) && value == null) {
			errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
		}
	}

	private List<AreaSetting> rows(OwnerId owner) {
		List<AreaSetting> rows = settings.findByOwnerIdOrderBySortOrderAscAreaKeyAsc(owner.value());
		if (rows.size() == IkigaiAreaKey.values().length) {
			return rows;
		}
		ensureRows(owner);
		return settings.findByOwnerIdOrderBySortOrderAscAreaKeyAsc(owner.value());
	}

	private void ensureRows(OwnerId owner) {
		Timestamp now = Timestamp.from(clock.instant());
		for (IkigaiAreaKey key : IkigaiAreaKey.values()) {
			jdbc.sql("""
					insert into ikigai_area (owner_id, area_key, sort_order, hidden, focused, created_at, updated_at, version)
					values (:owner, :key, :sortOrder, false, false, :now, :now, 0)
					on conflict (owner_id, area_key) do nothing""")
				.param("owner", owner.value())
				.param("key", key.name())
				.param("sortOrder", key.defaultSortOrder())
				.param("now", now)
				.update();
		}
	}

}
