package dev.myatlas.freelance.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.freelance.domain.FreelanceProfile;
import dev.myatlas.freelance.domain.FreelanceProfileRepository;
import dev.myatlas.freelance.domain.GoalLink;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;

/** The freelance profile (BE-8.31). The row is created on the first write. */
@Service
@Transactional
public class FreelanceProfileService {

	private final FreelanceProfileRepository profiles;

	private final GoalLinks links;

	private final JdbcClient jdbc;

	private final Clock clock;

	FreelanceProfileService(FreelanceProfileRepository profiles, GoalLinks links, JdbcClient jdbc, Clock clock) {
		this.profiles = profiles;
		this.links = links;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public FreelanceProfileView get(OwnerId owner) {
		return profiles.findByOwnerId(owner.value()).map(FreelanceProfileView::of).orElse(FreelanceProfileView.EMPTY);
	}

	/** {@code PUT /freelance/profile} ({@code If-Match} required; {@code "0"} before the first write). */
	public FreelanceProfileView replace(OwnerId owner, String ifMatch, FreelanceProfileRequest request) {
		if (request.targetMonthlyIncome() != null) {
			List<FieldViolation> errors = request.targetMonthlyIncome().inputViolations("targetMonthlyIncome");
			if (!errors.isEmpty()) {
				throw AtlasException.validation(errors);
			}
		}
		Instant now = clock.instant();
		ensureRow(owner, now);
		FreelanceProfile profile = profiles.findByOwnerId(owner.value()).orElseThrow();
		ETags.requireMatch(ifMatch, profile.getVersion());
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), profile.getGoalLink());
		profile.update(new FreelanceProfile.Values(
				request.targetMonthlyIncome() == null ? null : request.targetMonthlyIncome().toMoney(),
				request.targetDate(), request.desiredProjectCount(), GoalLinks.text(request.desiredProjectTypes()),
				link, GoalLinks.text(request.notes())), now);
		profiles.flush();
		return FreelanceProfileView.of(profile);
	}

	private void ensureRow(OwnerId owner, Instant now) {
		jdbc.sql("""
				insert into freelance_profile (id, owner_id, created_at, updated_at, version)
				values (:id, :owner, :now, :now, 0)
				on conflict (owner_id) do nothing""")
			.param("id", Ids.newId())
			.param("owner", owner.value())
			.param("now", Timestamp.from(now))
			.update();
	}

}
