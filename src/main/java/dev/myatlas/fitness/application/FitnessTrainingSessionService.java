package dev.myatlas.fitness.application;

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

import dev.myatlas.fitness.domain.FitnessTrainingKind;
import dev.myatlas.fitness.domain.FitnessTrainingSession;
import dev.myatlas.fitness.domain.FitnessTrainingSessionRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Logged training sessions (BE-8.24). */
@Service
@Transactional
public class FitnessTrainingSessionService {

	/** Filters of {@code GET /fitness/sessions}; {@code null} or empty means any. */
	public record SessionFilter(LocalDate from, LocalDate to, List<FitnessTrainingKind> kinds) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("occurredOn", "occurredOn", "durationMinutes",
			"durationMinutes", "title", "title", "createdAt", "createdAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("occurredOn"), Sort.Order.desc("createdAt"));

	private final FitnessTrainingSessionRepository sessions;

	private final Clock clock;

	FitnessTrainingSessionService(FitnessTrainingSessionRepository sessions, Clock clock) {
		this.sessions = sessions;
		this.clock = clock;
	}

	public FitnessTrainingSessionView create(OwnerId owner, FitnessTrainingSessionRequest request) {
		FitnessTrainingSession session = new FitnessTrainingSession(owner.value(), values(request), clock.instant());
		sessions.saveAndFlush(session);
		return FitnessTrainingSessionView.of(session);
	}

	@Transactional(readOnly = true)
	public PageResponse<FitnessTrainingSessionView> list(OwnerId owner, SessionFilter filter, Integer page,
			Integer size, List<String> sort) {
		Inputs.requireRange(filter.from(), filter.to());
		return PageResponse.of(sessions.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), FitnessTrainingSessionView::of);
	}

	@Transactional(readOnly = true)
	public FitnessTrainingSessionView get(OwnerId owner, UUID sessionId) {
		return FitnessTrainingSessionView.of(load(owner, sessionId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public FitnessTrainingSessionView replace(OwnerId owner, UUID sessionId, String ifMatch,
			FitnessTrainingSessionRequest request) {
		FitnessTrainingSession session = load(owner, sessionId);
		ETags.requireMatch(ifMatch, session.getVersion());
		session.edit(values(request), clock.instant());
		sessions.flush();
		return FitnessTrainingSessionView.of(session);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID sessionId, String ifMatch) {
		FitnessTrainingSession session = load(owner, sessionId);
		ETags.requireMatch(ifMatch, session.getVersion());
		sessions.delete(session);
		sessions.flush();
	}

	private FitnessTrainingSession load(OwnerId owner, UUID sessionId) {
		return sessions.findByIdAndOwnerId(sessionId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Training session"));
	}

	private FitnessTrainingSession.Values values(FitnessTrainingSessionRequest request) {
		Inputs.requireNotInFuture("occurredOn", request.occurredOn(), clock);
		return new FitnessTrainingSession.Values(request.occurredOn(), request.kind(), request.title().strip(),
				request.durationMinutes(), request.perceivedEffort(), Inputs.text(request.note()));
	}

	private static Specification<FitnessTrainingSession> specification(OwnerId owner, SessionFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.from() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("occurredOn"), filter.from()));
			}
			if (filter.to() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("occurredOn"), filter.to()));
			}
			if (filter.kinds() != null && !filter.kinds().isEmpty()) {
				predicates.add(root.get("kind").in(filter.kinds()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
