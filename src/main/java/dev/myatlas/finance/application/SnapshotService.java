package dev.myatlas.finance.application;

import java.sql.Types;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.finance.application.ProjectionView.CurrencyProjection;
import dev.myatlas.finance.application.ProjectionView.ProjectionInput;
import dev.myatlas.finance.application.ProjectionView.ScenarioRef;
import dev.myatlas.finance.domain.ProjectionSnapshot;
import dev.myatlas.finance.domain.ProjectionSnapshotRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/**
 * Projection snapshots (BE-6.06, §12.4): a projection stored with the inputs, assumptions and calculation version it
 * was generated with. Only the latest {@value #KEEP} per owner and scenario are kept (PLAN-DATABASE §13).
 */
@Service
@Transactional
public class SnapshotService {

	static final int KEEP = 12;

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("generatedAt"));

	/** The stored provenance: everything the result was calculated from. */
	record Inputs(long baselineVersion, ScenarioRef scenario, List<ProjectionInput> inputs, List<String> assumptions) {
	}

	/** The stored result. */
	record Result(List<CurrencyProjection> currencies) {
	}

	private final ProjectionSnapshotRepository snapshots;

	private final ProjectionService projections;

	private final JdbcClient jdbc;

	private final JsonMapper json;

	private final Clock clock;

	SnapshotService(ProjectionSnapshotRepository snapshots, ProjectionService projections, JdbcClient jdbc,
			JsonMapper json, Clock clock) {
		this.snapshots = snapshots;
		this.projections = projections;
		this.jdbc = jdbc;
		this.json = json;
		this.clock = clock;
	}

	public ProjectionSnapshotView create(OwnerId owner, ProjectionSnapshotRequest request) {
		ProjectionView projection = projections.project(owner, request.scenarioId(), request.from(),
				request.months());
		String label = request.label() == null || request.label().isBlank() ? null : request.label().strip();
		ScenarioRef scenario = projection.scenario();
		ProjectionSnapshot snapshot = new ProjectionSnapshot(UUID.randomUUID(), owner.value(), label,
				scenario == null ? null : scenario.id(), scenario == null ? null : scenario.name(),
				YearMonth.parse(projection.from()).atDay(1), projection.months(), projection.calculationVersion(),
				json.writeValueAsString(new Inputs(projection.baselineVersion(), scenario, projection.inputs(),
						projection.assumptions())),
				json.writeValueAsString(new Result(projection.currencies())), clock.instant());
		snapshots.saveAndFlush(snapshot);
		prune(owner, snapshot);
		return view(snapshot, projection);
	}

	@Transactional(readOnly = true)
	public PageResponse<ProjectionSnapshotView> list(OwnerId owner, UUID scenarioId, Integer page, Integer size) {
		Pageable pageable = PageRequests.of(page, size, null, Map.of(), NEWEST_FIRST);
		return PageResponse.of(scenarioId == null ? snapshots.findByOwnerId(owner.value(), pageable)
				: snapshots.findByOwnerIdAndScenarioId(owner.value(), scenarioId, pageable),
				snapshot -> view(snapshot, null));
	}

	@Transactional(readOnly = true)
	public ProjectionSnapshotView get(OwnerId owner, UUID snapshotId) {
		ProjectionSnapshot snapshot = load(owner, snapshotId);
		Inputs inputs = json.readValue(snapshot.getInputs(), Inputs.class);
		Result result = json.readValue(snapshot.getResult(), Result.class);
		return view(snapshot, new ProjectionView(YearMonth.from(snapshot.getPeriodFrom()).toString(),
				snapshot.getMonths(), inputs.scenario(), inputs.baselineVersion(), snapshot.getCalculationVersion(),
				result.currencies(), inputs.inputs(), inputs.assumptions()));
	}

	/** Snapshots are a cache: deleting needs no version. */
	public void delete(OwnerId owner, UUID snapshotId) {
		snapshots.delete(load(owner, snapshotId));
		snapshots.flush();
	}

	private ProjectionSnapshot load(OwnerId owner, UUID snapshotId) {
		return snapshots.findByIdAndOwnerId(snapshotId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Projection snapshot"));
	}

	/** Keeps the new snapshot and the {@code KEEP - 1} newest others of the same scenario (or of none). */
	private void prune(OwnerId owner, ProjectionSnapshot created) {
		jdbc.sql("""
				delete from finance_projection_snapshot
				where owner_id = :owner and scenario_id is not distinct from :scenario and id <> :created
				  and id not in (
				    select id from finance_projection_snapshot
				    where owner_id = :owner and scenario_id is not distinct from :scenario and id <> :created
				    order by generated_at desc, id desc
				    limit :keep)""")
			.param("owner", owner.value())
			.param("scenario", created.getScenarioId(), Types.OTHER)
			.param("created", created.getId())
			.param("keep", KEEP - 1)
			.update();
	}

	private static ProjectionSnapshotView view(ProjectionSnapshot snapshot, ProjectionView projection) {
		return new ProjectionSnapshotView(snapshot.getId(), snapshot.getLabel(), snapshot.getScenarioId(),
				snapshot.getScenarioName(), YearMonth.from(snapshot.getPeriodFrom()).toString(),
				snapshot.getMonths(), snapshot.getCalculationVersion(), snapshot.getGeneratedAt(), projection);
	}

}
