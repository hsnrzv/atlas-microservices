package dev.myatlas.hobbies.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyPracticeSession;
import dev.myatlas.hobbies.domain.HobbyPracticeSessionRepository;
import dev.myatlas.hobbies.domain.HobbyStatus;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** The practice-session log of a hobby (BE-8.13): actual time, never fed into capacity. */
@Service
@Transactional
public class PracticeSessionService {

	static final Map<String, String> SORT_FIELDS = Map.of("occurredOn", "occurredOn", "durationMinutes",
			"durationMinutes", "createdAt", "createdAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("occurredOn"), Sort.Order.desc("createdAt"));

	private final HobbyPracticeSessionRepository sessions;

	private final HobbyService hobbies;

	private final Clock clock;

	PracticeSessionService(HobbyPracticeSessionRepository sessions, HobbyService hobbies, Clock clock) {
		this.sessions = sessions;
		this.hobbies = hobbies;
		this.clock = clock;
	}

	/** Logs a session; only an {@code ACTIVE} or {@code PAUSED} hobby takes new sessions ({@code 422}). */
	public HobbyPracticeSessionView create(OwnerId owner, UUID hobbyId, HobbyPracticeSessionRequest request) {
		Hobby hobby = hobbies.load(owner, hobbyId);
		HobbyPracticeSession.Values values = values(request);
		if (hobby.getStatus() == HobbyStatus.STOPPED) {
			throw AtlasException.rule("A stopped hobby takes no new practice sessions; set it ACTIVE or PAUSED first.");
		}
		HobbyPracticeSession session = new HobbyPracticeSession(owner.value(), hobby.getId(), values,
				clock.instant());
		sessions.saveAndFlush(session);
		return HobbyPracticeSessionView.of(session);
	}

	/** {@code GET /hobbies/{hobbyId}/sessions}: newest first; {@code from}/{@code to} are inclusive. */
	@Transactional(readOnly = true)
	public PageResponse<HobbyPracticeSessionView> list(OwnerId owner, UUID hobbyId, LocalDate from, LocalDate to,
			Integer page, Integer size, List<String> sort) {
		if (from != null && to != null && to.isBefore(from)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
		hobbies.load(owner, hobbyId);
		return PageResponse.of(sessions.findAll(specification(owner, hobbyId, from, to),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), HobbyPracticeSessionView::of);
	}

	@Transactional(readOnly = true)
	public HobbyPracticeSessionView get(OwnerId owner, UUID hobbyId, UUID sessionId) {
		return HobbyPracticeSessionView.of(load(owner, hobbyId, sessionId));
	}

	/** {@code PUT} ({@code If-Match} of the session required); also allowed for a stopped hobby (corrections). */
	public HobbyPracticeSessionView replace(OwnerId owner, UUID hobbyId, UUID sessionId, String ifMatch,
			HobbyPracticeSessionRequest request) {
		HobbyPracticeSession session = load(owner, hobbyId, sessionId);
		ETags.requireMatch(ifMatch, session.getVersion());
		session.edit(values(request), clock.instant());
		sessions.flush();
		return HobbyPracticeSessionView.of(session);
	}

	/** {@code DELETE} ({@code If-Match} of the session required). */
	public void delete(OwnerId owner, UUID hobbyId, UUID sessionId, String ifMatch) {
		HobbyPracticeSession session = load(owner, hobbyId, sessionId);
		ETags.requireMatch(ifMatch, session.getVersion());
		sessions.delete(session);
		sessions.flush();
	}

	private HobbyPracticeSession load(OwnerId owner, UUID hobbyId, UUID sessionId) {
		return sessions.findByIdAndOwnerIdAndHobbyId(sessionId, owner.value(), hobbyId)
			.orElseThrow(() -> AtlasException.notFound("Practice session"));
	}

	private HobbyPracticeSession.Values values(HobbyPracticeSessionRequest request) {
		FieldViolation future = Today.notInFuture("occurredOn", request.occurredOn(), clock);
		if (future != null) {
			throw AtlasException.validation(List.of(future));
		}
		return new HobbyPracticeSession.Values(request.occurredOn(), request.durationMinutes(),
				GoalLinks.text(request.note()));
	}

	private static Specification<HobbyPracticeSession> specification(OwnerId owner, UUID hobbyId, LocalDate from,
			LocalDate to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			predicates.add(cb.equal(root.get("hobbyId"), hobbyId));
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("occurredOn"), from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("occurredOn"), to));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
