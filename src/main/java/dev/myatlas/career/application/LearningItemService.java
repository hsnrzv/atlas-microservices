package dev.myatlas.career.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.career.domain.GoalLink;
import dev.myatlas.career.domain.LearningItem;
import dev.myatlas.career.domain.LearningItemKind;
import dev.myatlas.career.domain.LearningItemRepository;
import dev.myatlas.career.domain.LearningItemStatus;
import dev.myatlas.career.domain.SkillRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Learning items (BE-8.03): books, courses, certifications, practice projects and more. */
@Service
@Transactional
public class LearningItemService {

	/** Filters of {@code GET /career/learning-items}; {@code null} or empty means any. */
	public record ItemFilter(UUID goalId, List<LearningItemKind> kinds, List<LearningItemStatus> statuses,
			UUID skillId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("title", "title", "createdAt", "createdAt", "updatedAt",
			"updatedAt", "targetDate", "targetDate");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));

	private final LearningItemRepository items;

	private final SkillRepository skills;

	private final GoalLinks links;

	private final Clock clock;

	LearningItemService(LearningItemRepository items, SkillRepository skills, GoalLinks links, Clock clock) {
		this.items = items;
		this.skills = skills;
		this.links = links;
		this.clock = clock;
	}

	public LearningItemView create(OwnerId owner, LearningItemRequest request) {
		LearningItem item = new LearningItem(owner.value(), values(owner, request, GoalLink.NONE), clock.instant());
		items.saveAndFlush(item);
		return LearningItemView.of(item);
	}

	@Transactional(readOnly = true)
	public PageResponse<LearningItemView> list(OwnerId owner, ItemFilter filter, Integer page, Integer size,
			List<String> sort) {
		return PageResponse.of(items.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), LearningItemView::of);
	}

	@Transactional(readOnly = true)
	public LearningItemView get(OwnerId owner, UUID itemId) {
		return LearningItemView.of(load(owner, itemId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public LearningItemView replace(OwnerId owner, UUID itemId, String ifMatch, LearningItemRequest request) {
		LearningItem item = load(owner, itemId);
		ETags.requireMatch(ifMatch, item.getVersion());
		item.edit(values(owner, request, item.getGoalLink()), clock.instant());
		items.flush();
		return LearningItemView.of(item);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID itemId, String ifMatch) {
		LearningItem item = load(owner, itemId);
		ETags.requireMatch(ifMatch, item.getVersion());
		items.delete(item);
		items.flush();
	}

	private LearningItem load(OwnerId owner, UUID itemId) {
		return items.findByIdAndOwnerId(itemId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Learning item"));
	}

	private LearningItem.Values values(OwnerId owner, LearningItemRequest request, GoalLink current) {
		LearningItemStatus status = request.status() == null ? LearningItemStatus.PLANNED : request.status();
		List<FieldViolation> errors = new ArrayList<>();
		if (status == LearningItemStatus.COMPLETED && request.completedOn() == null) {
			errors.add(FieldViolation.of("completedOn", "NotNull", "must not be null when status is COMPLETED"));
		}
		if (status != LearningItemStatus.COMPLETED && request.completedOn() != null) {
			errors.add(FieldViolation.of("completedOn", "Null", "must be null unless status is COMPLETED"));
		}
		if (request.cost() != null) {
			errors.addAll(request.cost().inputViolations("cost"));
		}
		List<UUID> skillIds = request.skillIds() == null ? List.of() : request.skillIds();
		Set<UUID> seen = new HashSet<>();
		for (int i = 0; i < skillIds.size(); i++) {
			if (!seen.add(skillIds.get(i))) {
				errors.add(FieldViolation.of("skillIds[" + i + "]", "Duplicate", "is listed more than once"));
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		if (!seen.isEmpty() && skills.countByOwnerIdAndIdIn(owner.value(), seen) != seen.size()) {
			throw AtlasException.notFound("Skill");
		}
		Money cost = request.cost() == null ? null : request.cost().toMoney();
		return new LearningItem.Values(request.kind(), request.title().strip(), GoalLinks.text(request.provider()),
				GoalLinks.text(request.url()), status, link, request.targetDate(), request.completedOn(), cost,
				GoalLinks.text(request.prerequisites()), GoalLinks.text(request.notes()), seen);
	}

	private static Specification<LearningItem> specification(OwnerId owner, ItemFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			if (filter.kinds() != null && !filter.kinds().isEmpty()) {
				predicates.add(root.get("kind").in(filter.kinds()));
			}
			if (filter.statuses() != null && !filter.statuses().isEmpty()) {
				predicates.add(root.get("status").in(filter.statuses()));
			}
			if (filter.skillId() != null) {
				Join<Object, Object> skill = root.join("skills");
				predicates.add(cb.equal(skill.get("skillId"), filter.skillId()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
