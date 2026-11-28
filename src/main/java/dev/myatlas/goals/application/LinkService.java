package dev.myatlas.goals.application;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalLink;
import dev.myatlas.goals.domain.GoalLinkRepository;
import dev.myatlas.goals.domain.LinkType;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.ErrorCode;
import dev.myatlas.shared.web.ETags;

/** Typed links between goals of one owner (BE-3.34). {@code DEPENDS_ON} links must not form a cycle. */
@Service
@Transactional
public class LinkService {

	private final GoalLinkRepository links;

	private final GoalStateLoader loader;

	private final Clock clock;

	LinkService(GoalLinkRepository links, GoalStateLoader loader, Clock clock) {
		this.links = links;
		this.loader = loader;
		this.clock = clock;
	}

	/** A link and whether this request created it ({@code false}: it existed, {@code 200}). */
	public record LinkResult(GoalLinkView link, boolean created) {
	}

	@Transactional(readOnly = true)
	public List<GoalLinkView> list(OwnerId owner, UUID goalId) {
		loader.goal(owner, goalId);
		return links.findInvolving(owner.value(), goalId).stream().map(GoalLinkView::of).toList();
	}

	public LinkResult create(OwnerId owner, UUID goalId, GoalLinkRequest request) {
		Goal source = loader.goal(owner, goalId);
		UUID targetId = request.targetGoalId();
		if (targetId.equals(source.getId())) {
			throw AtlasException.rule("A goal cannot be linked to itself.");
		}
		loader.goal(owner, targetId);
		if (request.effectiveFrom() != null && request.effectiveTo() != null
				&& request.effectiveFrom().isAfter(request.effectiveTo())) {
			throw AtlasException.rule("effectiveTo must not be before effectiveFrom.");
		}
		Optional<GoalLink> existing = links.findBySourceGoalIdAndTargetGoalIdAndLinkType(goalId, targetId,
				request.linkType());
		if (existing.isPresent()) {
			return new LinkResult(GoalLinkView.of(existing.get()), false);
		}
		if (request.linkType() == LinkType.DEPENDS_ON && reaches(owner, targetId, goalId)) {
			throw AtlasException.of(ErrorCode.DEPENDENCY_CYCLE,
					"The link would make a goal depend on itself, directly or indirectly.");
		}
		GoalLink link = links.saveAndFlush(new GoalLink(owner.value(), goalId, targetId, request.linkType(),
				request.description(), request.effectiveFrom(), request.effectiveTo(), clock.instant()));
		return new LinkResult(GoalLinkView.of(link), true);
	}

	public void delete(OwnerId owner, UUID goalId, UUID linkId, String ifMatch) {
		loader.goal(owner, goalId);
		GoalLink link = links.findById(linkId)
			.filter(candidate -> candidate.getSourceGoalId().equals(goalId)
					|| candidate.getTargetGoalId().equals(goalId))
			.orElseThrow(() -> AtlasException.notFound("Link"));
		ETags.checkIfPresent(ifMatch, link.getVersion());
		links.delete(link);
	}

	/** Whether {@code DEPENDS_ON} links lead from {@code from} to {@code to}. */
	private boolean reaches(OwnerId owner, UUID from, UUID to) {
		Map<UUID, List<UUID>> edges = new HashMap<>();
		for (GoalLink link : links.findByOwnerIdAndLinkType(owner.value(), LinkType.DEPENDS_ON)) {
			edges.computeIfAbsent(link.getSourceGoalId(), key -> new ArrayList<>())
				.add(link.getTargetGoalId());
		}
		Set<UUID> seen = new HashSet<>();
		Deque<UUID> queue = new ArrayDeque<>(List.of(from));
		while (!queue.isEmpty()) {
			UUID current = queue.pop();
			if (current.equals(to)) {
				return true;
			}
			if (seen.add(current)) {
				queue.addAll(edges.getOrDefault(current, List.of()));
			}
		}
		return false;
	}

}
