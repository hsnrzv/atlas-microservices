package dev.myatlas.capacity.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.AvailabilityMode;
import dev.myatlas.capacity.domain.Availability;
import dev.myatlas.capacity.domain.AvailabilityRepository;
import dev.myatlas.capacity.domain.WeeklyAvailability;
import dev.myatlas.capacity.domain.WeeklyAvailabilityRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;

/** Weekly availability (BE-6.10). The root row is created on the first write; a {@code PUT} replaces all entries. */
@Service
@Transactional
public class AvailabilityService {

	static final int MAX_ENTRIES = 50;

	static final int MAX_DAY_MINUTES = 1440;

	private final AvailabilityRepository roots;

	private final WeeklyAvailabilityRepository entries;

	private final JdbcClient jdbc;

	private final Clock clock;

	AvailabilityService(AvailabilityRepository roots, WeeklyAvailabilityRepository entries, JdbcClient jdbc,
			Clock clock) {
		this.roots = roots;
		this.entries = entries;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AvailabilityView get(OwnerId owner) {
		long version = roots.findById(owner.value()).map(Availability::getVersion).orElse(0L);
		return view(owner, version);
	}

	/** {@code PUT /capacity/availability} ({@code If-Match} required; {@code "0"} before the first write). */
	public AvailabilityView replace(OwnerId owner, String ifMatch, AvailabilityRequest request) {
		ensureRoot(owner);
		Availability root = roots.findById(owner.value()).orElseThrow();
		ETags.requireMatch(ifMatch, root.getVersion());
		validate(request.entries());
		entries.deleteByOwnerId(owner.value());
		entries.saveAll(request.entries()
			.stream()
			.map(entry -> new WeeklyAvailability(owner.value(), entry.effectiveFrom(), entry.mode(),
					entry.totalMinutes(), entry.weekdayMinutes()))
			.toList());
		root.touch(clock.instant());
		roots.flush();
		return view(owner, root.getVersion());
	}

	private AvailabilityView view(OwnerId owner, long version) {
		return new AvailabilityView(entries.findByOwnerIdOrderByEffectiveFromAsc(owner.value())
			.stream()
			.map(AvailabilityView.Entry::of)
			.toList(), version);
	}

	static void validate(List<AvailabilityEntryRequest> requested) {
		List<FieldViolation> errors = new ArrayList<>();
		Set<LocalDate> seen = new HashSet<>();
		for (int i = 0; i < requested.size(); i++) {
			AvailabilityEntryRequest entry = requested.get(i);
			String path = "entries[" + i + "]";
			if (!seen.add(entry.effectiveFrom())) {
				errors.add(FieldViolation.of(path + ".effectiveFrom", "Unique", "must be unique within entries"));
			}
			if (entry.mode() == AvailabilityMode.WEEKLY_TOTAL) {
				if (entry.totalMinutes() == null) {
					errors.add(FieldViolation.of(path + ".totalMinutes", "NotNull", "must not be null"));
				}
				if (entry.weekdayMinutes() != null) {
					errors.add(FieldViolation.of(path + ".weekdayMinutes", "Null",
							"must be null for mode WEEKLY_TOTAL"));
				}
			}
			else {
				if (entry.totalMinutes() != null) {
					errors.add(FieldViolation.of(path + ".totalMinutes", "Null", "must be null for mode PER_WEEKDAY"));
				}
				if (entry.weekdayMinutes() == null) {
					errors.add(FieldViolation.of(path + ".weekdayMinutes", "NotNull", "must not be null"));
				}
				else {
					for (DayOfWeek day : DayOfWeek.values()) {
						Integer minutes = entry.weekdayMinutes().get(day);
						String field = path + ".weekdayMinutes." + day;
						if (minutes == null) {
							errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
						}
						else if (minutes < 0 || minutes > MAX_DAY_MINUTES) {
							errors.add(FieldViolation.of(field, "Range", "must be between 0 and " + MAX_DAY_MINUTES));
						}
					}
				}
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
	}

	private void ensureRoot(OwnerId owner) {
		Timestamp now = Timestamp.from(clock.instant());
		jdbc.sql("""
				insert into capacity_availability (owner_id, created_at, updated_at, version)
				values (:owner, :now, :now, 0)
				on conflict (owner_id) do nothing""")
			.param("owner", owner.value())
			.param("now", now)
			.update();
	}

}
