package dev.myatlas.hobbies.application;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.CapacityQueries;
import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyPracticeSessionRepository;
import dev.myatlas.hobbies.domain.HobbyRepository;
import dev.myatlas.hobbies.domain.HobbyStatus;
import dev.myatlas.shared.OwnerId;

/** {@code GET /hobbies/week} (BE-8.15): reads hobbies, sessions and the capacity summary; writes nothing. */
@Service
@Transactional(readOnly = true)
public class HobbyWeekService {

	private static final Sort ORDER = Sort.by(Sort.Order.asc("priority"), Sort.Order.asc("name").ignoreCase(),
			Sort.Order.asc("id"));

	private final HobbyRepository hobbies;

	private final HobbyPracticeSessionRepository sessions;

	private final CapacityQueries capacity;

	private final Clock clock;

	HobbyWeekService(HobbyRepository hobbies, HobbyPracticeSessionRepository sessions, CapacityQueries capacity,
			Clock clock) {
		this.hobbies = hobbies;
		this.sessions = sessions;
		this.capacity = capacity;
		this.clock = clock;
	}

	/** The ISO week (Monday–Sunday) containing {@code weekOf}; without it, the current week in UTC. */
	public HobbyWeek week(OwnerId owner, LocalDate weekOf) {
		LocalDate day = weekOf != null ? weekOf : LocalDate.now(clock);
		LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		List<Hobby> active = hobbies.findByOwnerIdAndStatus(owner.value(), HobbyStatus.ACTIVE, ORDER);
		return HobbyWeekCalculator.week(monday, active,
				sessions.findByOwnerIdAndOccurredOnBetween(owner.value(), monday, monday.plusDays(6)),
				capacity.weekSummary(owner, monday));
	}

}
