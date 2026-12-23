package dev.myatlas.fitness.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.fitness.domain.FitnessProfile;
import dev.myatlas.fitness.domain.FitnessProfileRepository;
import dev.myatlas.fitness.domain.GoalLink;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.web.ETags;

/** The fitness profile (BE-8.21). The row is created on the first write. */
@Service
@Transactional
public class FitnessProfileService {

	private final FitnessProfileRepository profiles;

	private final FitnessGoalLinks links;

	private final JdbcClient jdbc;

	private final Clock clock;

	FitnessProfileService(FitnessProfileRepository profiles, FitnessGoalLinks links, JdbcClient jdbc,
			Clock clock) {
		this.profiles = profiles;
		this.links = links;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public FitnessProfileView get(OwnerId owner) {
		return profiles.findByOwnerId(owner.value()).map(FitnessProfileView::of).orElse(FitnessProfileView.EMPTY);
	}

	/** {@code PUT /fitness/profile} ({@code If-Match} required; {@code "0"} before the first write). */
	public FitnessProfileView replace(OwnerId owner, String ifMatch, FitnessProfileRequest request) {
		Instant now = clock.instant();
		ensureRow(owner, now);
		FitnessProfile profile = profiles.findByOwnerId(owner.value()).orElseThrow();
		ETags.requireMatch(ifMatch, profile.getVersion());
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), profile.getGoalLink());
		profile.edit(new FitnessProfile.Values(request.currentSessionsPerWeek(), request.targetSessionsPerWeek(),
				request.selfAssessedStrength(), Inputs.text(request.restDays()), link, Inputs.text(request.notes())),
				now);
		profiles.flush();
		return FitnessProfileView.of(profile);
	}

	private void ensureRow(OwnerId owner, Instant now) {
		jdbc.sql("""
				insert into fitness_profile (id, owner_id, created_at, updated_at, version)
				values (:id, :owner, :now, :now, 0)
				on conflict (owner_id) do nothing""")
			.param("id", Ids.newId())
			.param("owner", owner.value())
			.param("now", Timestamp.from(now))
			.update();
	}

}
