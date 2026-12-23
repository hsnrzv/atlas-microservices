package dev.myatlas.hobbies.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.hobbies.domain.GoalLink;
import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyRepository;
import dev.myatlas.hobbies.domain.HobbyStatus;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Hobbies (BE-8.11) and their level self-assessments (BE-8.12). */
@Service
@Transactional
public class HobbyService {

	/** Filters of {@code GET /hobbies}; {@code null} or empty means any. */
	public record HobbyFilter(List<HobbyStatus> statuses, UUID goalId) {
	}

	static final int MAX_ASSESSMENTS = 200;

	static final Map<String, String> SORT_FIELDS = Map.of("priority", "priority", "name", "name", "createdAt",
			"createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("priority"), Sort.Order.asc("name").ignoreCase());

	private final HobbyRepository hobbies;

	private final GoalLinks links;

	private final Clock clock;

	HobbyService(HobbyRepository hobbies, GoalLinks links, Clock clock) {
		this.hobbies = hobbies;
		this.links = links;
		this.clock = clock;
	}

	public HobbyView create(OwnerId owner, HobbyRequest request) {
		Hobby hobby = new Hobby(owner.value(), values(owner, null, request, GoalLink.NONE), clock.instant());
		hobbies.saveAndFlush(hobby);
		return HobbyView.of(hobby);
	}

	@Transactional(readOnly = true)
	public PageResponse<HobbyView> list(OwnerId owner, HobbyFilter filter, Integer page, Integer size,
			List<String> sort) {
		return PageResponse.of(hobbies.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), HobbyView::of);
	}

	@Transactional(readOnly = true)
	public HobbyView get(OwnerId owner, UUID hobbyId) {
		return HobbyView.of(load(owner, hobbyId));
	}

	/** {@code PUT} ({@code If-Match} required): replaces everything but the assessments and sessions. */
	public HobbyView replace(OwnerId owner, UUID hobbyId, String ifMatch, HobbyRequest request) {
		Hobby hobby = load(owner, hobbyId);
		ETags.requireMatch(ifMatch, hobby.getVersion());
		hobby.edit(values(owner, hobby.getId(), request, hobby.getGoalLink()), clock.instant());
		hobbies.flush();
		return HobbyView.of(hobby);
	}

	/** {@code DELETE} ({@code If-Match} required); the database cascades to its assessments and sessions. */
	public void delete(OwnerId owner, UUID hobbyId, String ifMatch) {
		Hobby hobby = load(owner, hobbyId);
		ETags.requireMatch(ifMatch, hobby.getVersion());
		hobbies.delete(hobby);
		hobbies.flush();
	}

	/** Records a self-assessment; no {@code If-Match} needed since it only adds history. */
	public HobbyView assess(OwnerId owner, UUID hobbyId, HobbyLevelAssessmentRequest request) {
		FieldViolation future = Today.notInFuture("assessedOn", request.assessedOn(), clock);
		if (future != null) {
			throw AtlasException.validation(List.of(future));
		}
		Hobby hobby = load(owner, hobbyId);
		if (hobby.assessmentCount() >= MAX_ASSESSMENTS) {
			throw AtlasException
				.rule("A hobby keeps at most " + MAX_ASSESSMENTS + " assessments; delete old ones first.");
		}
		hobby.assess(request.level(), request.assessedOn(), GoalLinks.text(request.note()), clock.instant());
		hobbies.flush();
		return HobbyView.of(hobby);
	}

	/** Removes a self-assessment ({@code If-Match} of the hobby required). */
	public void deleteAssessment(OwnerId owner, UUID hobbyId, UUID assessmentId, String ifMatch) {
		Hobby hobby = load(owner, hobbyId);
		ETags.requireMatch(ifMatch, hobby.getVersion());
		if (!hobby.removeAssessment(assessmentId, clock.instant())) {
			throw AtlasException.notFound("Hobby assessment");
		}
		hobbies.flush();
	}

	Hobby load(OwnerId owner, UUID hobbyId) {
		return hobbies.findByIdAndOwnerId(hobbyId, owner.value()).orElseThrow(() -> AtlasException.notFound("Hobby"));
	}

	private Hobby.Values values(OwnerId owner, UUID hobbyId, HobbyRequest request, GoalLink current) {
		String name = request.name().strip();
		if (hobbies.existsByOwnerIdAndNameIgnoreCaseAndIdNot(owner.value(), name,
				hobbyId == null ? new UUID(0, 0) : hobbyId)) {
			throw AtlasException.rule("A hobby named \"" + name + "\" already exists.");
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		HobbyStatus status = request.status() == null ? HobbyStatus.ACTIVE : request.status();
		return new Hobby.Values(name, request.priority(), status, GoalLinks.text(request.desiredOutcome()),
				request.targetLevel(), request.targetSessionsPerWeek(), GoalLinks.text(request.timeWindows()), link,
				GoalLinks.text(request.notes()));
	}

	private static Specification<Hobby> specification(OwnerId owner, HobbyFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.statuses() != null && !filter.statuses().isEmpty()) {
				predicates.add(root.get("status").in(filter.statuses()));
			}
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
