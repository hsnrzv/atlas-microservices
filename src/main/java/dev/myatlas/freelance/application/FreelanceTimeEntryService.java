package dev.myatlas.freelance.application;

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

import dev.myatlas.freelance.domain.FreelanceProject;
import dev.myatlas.freelance.domain.FreelanceProjectRepository;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.freelance.domain.FreelanceTimeEntry;
import dev.myatlas.freelance.domain.FreelanceTimeEntryRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Time logged on a project (BE-8.33). */
@Service
@Transactional
public class FreelanceTimeEntryService {

	static final Map<String, String> SORT_FIELDS = Map.of("occurredOn", "occurredOn", "durationMinutes",
			"durationMinutes", "createdAt", "createdAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("occurredOn"), Sort.Order.desc("createdAt"));

	private final FreelanceProjectRepository projects;

	private final FreelanceTimeEntryRepository entries;

	private final Clock clock;

	FreelanceTimeEntryService(FreelanceProjectRepository projects, FreelanceTimeEntryRepository entries,
			Clock clock) {
		this.projects = projects;
		this.entries = entries;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<FreelanceTimeEntryView> list(OwnerId owner, UUID projectId, LocalDate from, LocalDate to,
			Integer page, Integer size, List<String> sort) {
		if (from != null && to != null && from.isAfter(to)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
		project(owner, projectId);
		return PageResponse.of(entries.findAll(specification(owner, projectId, from, to),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), FreelanceTimeEntryView::of);
	}

	public FreelanceTimeEntryView create(OwnerId owner, UUID projectId, FreelanceTimeEntryRequest request) {
		FreelanceProject project = openProject(owner, projectId);
		check(request);
		FreelanceTimeEntry entry = new FreelanceTimeEntry(owner.value(), project.getId(), request.occurredOn(),
				request.durationMinutes(), GoalLinks.text(request.note()), clock.instant());
		entries.saveAndFlush(entry);
		return FreelanceTimeEntryView.of(entry);
	}

	@Transactional(readOnly = true)
	public FreelanceTimeEntryView get(OwnerId owner, UUID projectId, UUID entryId) {
		return FreelanceTimeEntryView.of(load(owner, projectId, entryId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public FreelanceTimeEntryView replace(OwnerId owner, UUID projectId, UUID entryId, String ifMatch,
			FreelanceTimeEntryRequest request) {
		FreelanceTimeEntry entry = load(owner, projectId, entryId);
		ETags.requireMatch(ifMatch, entry.getVersion());
		openProject(owner, projectId);
		check(request);
		entry.edit(request.occurredOn(), request.durationMinutes(), GoalLinks.text(request.note()), clock.instant());
		entries.flush();
		return FreelanceTimeEntryView.of(entry);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID projectId, UUID entryId, String ifMatch) {
		FreelanceTimeEntry entry = load(owner, projectId, entryId);
		ETags.requireMatch(ifMatch, entry.getVersion());
		entries.delete(entry);
		entries.flush();
	}

	private FreelanceProject project(OwnerId owner, UUID projectId) {
		return projects.findByIdAndOwnerId(projectId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Freelance project"));
	}

	private FreelanceProject openProject(OwnerId owner, UUID projectId) {
		FreelanceProject project = project(owner, projectId);
		if (project.getStage() == FreelanceProjectStage.LOST) {
			throw AtlasException.rule("Time cannot be logged on a lost project.");
		}
		return project;
	}

	private FreelanceTimeEntry load(OwnerId owner, UUID projectId, UUID entryId) {
		project(owner, projectId);
		return entries.findByIdAndProjectIdAndOwnerId(entryId, projectId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Time entry"));
	}

	private void check(FreelanceTimeEntryRequest request) {
		if (request.occurredOn().isAfter(LocalDate.now(clock))) {
			throw AtlasException.validation("occurredOn", "PastOrPresent", "must not be in the future");
		}
	}

	private static Specification<FreelanceTimeEntry> specification(OwnerId owner, UUID projectId, LocalDate from,
			LocalDate to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			predicates.add(cb.equal(root.get("projectId"), projectId));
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
