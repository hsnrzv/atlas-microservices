package dev.myatlas.finance.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.domain.GoalImpactRepository;
import dev.myatlas.finance.domain.Scenario;
import dev.myatlas.finance.domain.ScenarioRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Projection scenarios (BE-6.04): named selections of the owner's goal impacts. */
@Service
@Transactional
public class ScenarioService {

	static final Map<String, String> SORT_FIELDS = Map.of("name", "name", "createdAt", "createdAt", "updatedAt",
			"updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("name").ignoreCase());

	private final ScenarioRepository scenarios;

	private final GoalImpactRepository impacts;

	private final Clock clock;

	ScenarioService(ScenarioRepository scenarios, GoalImpactRepository impacts, Clock clock) {
		this.scenarios = scenarios;
		this.impacts = impacts;
		this.clock = clock;
	}

	public ScenarioView create(OwnerId owner, ScenarioRequest request) {
		Instant now = clock.instant();
		Scenario scenario = new Scenario(UUID.randomUUID(), owner.value(), now);
		apply(owner, scenario, request, now);
		scenarios.saveAndFlush(scenario);
		return ScenarioView.of(scenario);
	}

	@Transactional(readOnly = true)
	public PageResponse<ScenarioView> list(OwnerId owner, Integer page, Integer size, List<String> sort) {
		return PageResponse.of(scenarios.findByOwnerId(owner.value(),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), ScenarioView::of);
	}

	@Transactional(readOnly = true)
	public ScenarioView get(OwnerId owner, UUID scenarioId) {
		return ScenarioView.of(load(owner, scenarioId));
	}

	/** {@code PUT} ({@code If-Match} required): replaces name, notes and selection. */
	public ScenarioView replace(OwnerId owner, UUID scenarioId, String ifMatch, ScenarioRequest request) {
		Scenario scenario = load(owner, scenarioId);
		ETags.requireMatch(ifMatch, scenario.getVersion());
		apply(owner, scenario, request, clock.instant());
		scenarios.flush();
		return ScenarioView.of(scenario);
	}

	/** {@code DELETE} ({@code If-Match} required); projection snapshots of the scenario keep their copy. */
	public void delete(OwnerId owner, UUID scenarioId, String ifMatch) {
		Scenario scenario = load(owner, scenarioId);
		ETags.requireMatch(ifMatch, scenario.getVersion());
		scenarios.delete(scenario);
		scenarios.flush();
	}

	/** The owner's scenario or {@code 404}. */
	@Transactional(readOnly = true)
	public Scenario load(OwnerId owner, UUID scenarioId) {
		return scenarios.findByIdAndOwnerId(scenarioId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Scenario"));
	}

	private void apply(OwnerId owner, Scenario scenario, ScenarioRequest request, Instant now) {
		List<UUID> impactIds = request.impactIds() == null ? List.of() : request.impactIds();
		List<FieldViolation> errors = new ArrayList<>();
		Set<UUID> seen = new HashSet<>();
		for (int i = 0; i < impactIds.size(); i++) {
			if (!seen.add(impactIds.get(i))) {
				errors.add(FieldViolation.of("impactIds[" + i + "]", "Duplicate", "is listed more than once"));
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		String name = request.name().strip();
		if (scenarios.existsByOwnerIdAndNameIgnoreCaseAndIdNot(owner.value(), name, scenario.getId())) {
			throw AtlasException.rule("A scenario named \"" + name + "\" already exists.");
		}
		if (!seen.isEmpty() && impacts.countByOwnerIdAndIdIn(owner.value(), seen) != seen.size()) {
			throw AtlasException.notFound("Goal impact");
		}
		String notes = request.assumptionNotes() == null || request.assumptionNotes().isBlank() ? null
				: request.assumptionNotes().strip();
		scenario.update(name, notes, seen, now);
	}

}
