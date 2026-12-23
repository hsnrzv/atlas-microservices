package dev.myatlas.freelance.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.freelance.domain.FreelanceProject;
import dev.myatlas.freelance.domain.FreelanceProjectRepository;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.freelance.domain.FreelanceTimeEntryRepository;
import dev.myatlas.freelance.domain.FreelanceTimeEntryRepository.ProjectTime;
import dev.myatlas.freelance.domain.GoalLink;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.money.Money;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Side-business projects (BE-8.32): the pipeline with stages, filters and goal links. */
@Service
@Transactional
public class FreelanceProjectService {

	/** Filters of {@code GET /freelance/projects}; {@code null} or empty means any. */
	public record ProjectFilter(List<FreelanceProjectStage> stages, UUID goalId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("stage", "stageOrder", "name", "name", "expectedStart",
			"expectedStart", "createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("stageOrder"), Sort.Order.asc("name").ignoreCase());

	private final FreelanceProjectRepository projects;

	private final FreelanceTimeEntryRepository entries;

	private final GoalLinks links;

	private final Clock clock;

	FreelanceProjectService(FreelanceProjectRepository projects, FreelanceTimeEntryRepository entries, GoalLinks links,
			Clock clock) {
		this.projects = projects;
		this.entries = entries;
		this.links = links;
		this.clock = clock;
	}

	public FreelanceProjectView create(OwnerId owner, FreelanceProjectRequest request) {
		FreelanceProject project = new FreelanceProject(owner.value(), values(owner, request, GoalLink.NONE),
				clock.instant());
		projects.saveAndFlush(project);
		return view(owner, project);
	}

	@Transactional(readOnly = true)
	public PageResponse<FreelanceProjectView> list(OwnerId owner, ProjectFilter filter, Integer page, Integer size,
			List<String> sort) {
		Page<FreelanceProject> found = projects.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT));
		Map<UUID, ProjectTime> times = times(owner, found.map(FreelanceProject::getId).getContent());
		return PageResponse.of(found, project -> FreelanceProjectView.of(project, times.get(project.getId())));
	}

	@Transactional(readOnly = true)
	public FreelanceProjectView get(OwnerId owner, UUID projectId) {
		return view(owner, load(owner, projectId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public FreelanceProjectView replace(OwnerId owner, UUID projectId, String ifMatch,
			FreelanceProjectRequest request) {
		FreelanceProject project = load(owner, projectId);
		ETags.requireMatch(ifMatch, project.getVersion());
		project.edit(values(owner, request, project.getGoalLink()), clock.instant());
		projects.flush();
		return view(owner, project);
	}

	/** {@code DELETE} ({@code If-Match} required); its time entries are removed with it. */
	public void delete(OwnerId owner, UUID projectId, String ifMatch) {
		FreelanceProject project = load(owner, projectId);
		ETags.requireMatch(ifMatch, project.getVersion());
		projects.delete(project);
		projects.flush();
	}

	private FreelanceProjectView view(OwnerId owner, FreelanceProject project) {
		return FreelanceProjectView.of(project, times(owner, List.of(project.getId())).get(project.getId()));
	}

	private Map<UUID, ProjectTime> times(OwnerId owner, Collection<UUID> projectIds) {
		if (projectIds.isEmpty()) {
			return Map.of();
		}
		return entries.totals(owner.value(), projectIds)
			.stream()
			.collect(Collectors.toMap(ProjectTime::getProjectId, Function.identity()));
	}

	FreelanceProject load(OwnerId owner, UUID projectId) {
		return projects.findByIdAndOwnerId(projectId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Freelance project"));
	}

	private FreelanceProject.Values values(OwnerId owner, FreelanceProjectRequest request, GoalLink current) {
		FreelanceProjectStage stage = request.stage() == null ? FreelanceProjectStage.LEAD : request.stage();
		List<FieldViolation> errors = new ArrayList<>();
		if (stage.isClosed() && request.closedOn() == null) {
			errors.add(FieldViolation.of("closedOn", "NotNull", "must not be null when stage is COMPLETED or LOST"));
		}
		if (!stage.isClosed() && request.closedOn() != null) {
			errors.add(FieldViolation.of("closedOn", "Null", "must be null unless stage is COMPLETED or LOST"));
		}
		if (request.closedOn() != null && request.closedOn().isAfter(LocalDate.now(clock))) {
			errors.add(FieldViolation.of("closedOn", "PastOrPresent", "must not be in the future"));
		}
		if (request.expectedStart() != null && request.expectedEnd() != null
				&& request.expectedEnd().isBefore(request.expectedStart())) {
			errors.add(FieldViolation.of("expectedEnd", "InvalidRange", "must not be before expectedStart"));
		}
		if (request.estimatedValue() != null) {
			errors.addAll(request.estimatedValue().inputViolations("estimatedValue"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		Money estimatedValue = request.estimatedValue() == null ? null : request.estimatedValue().toMoney();
		return new FreelanceProject.Values(request.name().strip(), GoalLinks.text(request.clientLabel()),
				GoalLinks.text(request.kind()), stage, request.closedOn(), estimatedValue, request.expectedStart(),
				request.expectedEnd(), link, GoalLinks.text(request.notes()));
	}

	private static Specification<FreelanceProject> specification(OwnerId owner, ProjectFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			if (filter.stages() != null && !filter.stages().isEmpty()) {
				predicates.add(root.get("stage").in(filter.stages()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
