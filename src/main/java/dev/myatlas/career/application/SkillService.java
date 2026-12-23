package dev.myatlas.career.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.career.domain.GoalLink;
import dev.myatlas.career.domain.Skill;
import dev.myatlas.career.domain.SkillRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Skills and their self-assessments (BE-8.02). */
@Service
@Transactional
public class SkillService {

	static final int MAX_ASSESSMENTS = 200;

	static final Map<String, String> SORT_FIELDS = Map.of("name", "name", "createdAt", "createdAt", "updatedAt",
			"updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("name").ignoreCase());

	private final SkillRepository skills;

	private final GoalLinks links;

	private final Clock clock;

	SkillService(SkillRepository skills, GoalLinks links, Clock clock) {
		this.skills = skills;
		this.links = links;
		this.clock = clock;
	}

	public SkillView create(OwnerId owner, SkillRequest request) {
		Skill skill = new Skill(owner.value(), values(owner, null, request, GoalLink.NONE), clock.instant());
		skills.saveAndFlush(skill);
		return SkillView.of(skill);
	}

	@Transactional(readOnly = true)
	public PageResponse<SkillView> list(OwnerId owner, UUID goalId, Integer page, Integer size, List<String> sort) {
		Pageable pageable = PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
		return PageResponse.of(goalId == null ? skills.findByOwnerId(owner.value(), pageable)
				: skills.findByOwnerIdAndGoalId(owner.value(), goalId, pageable), SkillView::of);
	}

	@Transactional(readOnly = true)
	public SkillView get(OwnerId owner, UUID skillId) {
		return SkillView.of(load(owner, skillId));
	}

	/** {@code PUT} ({@code If-Match} required): replaces everything but the assessments. */
	public SkillView replace(OwnerId owner, UUID skillId, String ifMatch, SkillRequest request) {
		Skill skill = load(owner, skillId);
		ETags.requireMatch(ifMatch, skill.getVersion());
		skill.edit(values(owner, skill.getId(), request, skill.getGoalLink()), clock.instant());
		skills.flush();
		return SkillView.of(skill);
	}

	/** {@code DELETE} ({@code If-Match} required); removes its assessments and its links from learning items. */
	public void delete(OwnerId owner, UUID skillId, String ifMatch) {
		Skill skill = load(owner, skillId);
		ETags.requireMatch(ifMatch, skill.getVersion());
		skills.delete(skill);
		skills.flush();
	}

	/** Records a self-assessment; no {@code If-Match} needed since it only adds history. */
	public SkillView assess(OwnerId owner, UUID skillId, SkillAssessmentRequest request) {
		Skill skill = load(owner, skillId);
		if (skill.assessmentCount() >= MAX_ASSESSMENTS) {
			throw AtlasException.rule("A skill keeps at most " + MAX_ASSESSMENTS + " assessments; delete old ones first.");
		}
		skill.assess(request.level(), request.assessedOn(), GoalLinks.text(request.notes()), clock.instant());
		skills.flush();
		return SkillView.of(skill);
	}

	/** Removes a self-assessment ({@code If-Match} of the skill required). */
	public void deleteAssessment(OwnerId owner, UUID skillId, UUID assessmentId, String ifMatch) {
		Skill skill = load(owner, skillId);
		ETags.requireMatch(ifMatch, skill.getVersion());
		if (!skill.removeAssessment(assessmentId, clock.instant())) {
			throw AtlasException.notFound("Skill assessment");
		}
		skills.flush();
	}

	Skill load(OwnerId owner, UUID skillId) {
		return skills.findByIdAndOwnerId(skillId, owner.value()).orElseThrow(() -> AtlasException.notFound("Skill"));
	}

	private Skill.Values values(OwnerId owner, UUID skillId, SkillRequest request, GoalLink current) {
		String name = request.name().strip();
		if (skills.existsByOwnerIdAndNameIgnoreCaseAndIdNot(owner.value(), name,
				skillId == null ? new UUID(0, 0) : skillId)) {
			throw AtlasException.rule("A skill named \"" + name + "\" already exists.");
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		return new Skill.Values(name, GoalLinks.text(request.category()), request.targetLevel(), link,
				GoalLinks.text(request.notes()));
	}

}
