package dev.myatlas.career.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.career.domain.CareerProfile;
import dev.myatlas.career.domain.CareerProfileRepository;
import dev.myatlas.career.domain.GoalLink;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.web.ETags;

/** The career profile (BE-8.01). The row is created on the first write. */
@Service
@Transactional
public class CareerProfileService {

	private final CareerProfileRepository profiles;

	private final GoalLinks links;

	private final JdbcClient jdbc;

	private final Clock clock;

	CareerProfileService(CareerProfileRepository profiles, GoalLinks links, JdbcClient jdbc, Clock clock) {
		this.profiles = profiles;
		this.links = links;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public CareerProfileView get(OwnerId owner) {
		return profiles.findById(owner.value()).map(CareerProfileView::of).orElse(CareerProfileView.EMPTY);
	}

	/** {@code PUT /career/profile} ({@code If-Match} required; {@code "0"} before the first write). */
	public CareerProfileView replace(OwnerId owner, String ifMatch, CareerProfileRequest request) {
		Instant now = clock.instant();
		ensureRow(owner, now);
		CareerProfile profile = profiles.findById(owner.value()).orElseThrow();
		ETags.requireMatch(ifMatch, profile.getVersion());
		GoalLink link = links.resolve(owner, request.goalId(), null, new GoalLink(profile.getGoalId(), null));
		profile.update(GoalLinks.text(request.currentRole()), GoalLinks.text(request.targetRole()), link.goalId(),
				GoalLinks.text(request.notes()), now);
		profiles.flush();
		return CareerProfileView.of(profile);
	}

	private void ensureRow(OwnerId owner, Instant now) {
		Timestamp at = Timestamp.from(now);
		jdbc.sql("""
				insert into career_profile (owner_id, created_at, updated_at, version)
				values (:owner, :now, :now, 0)
				on conflict (owner_id) do nothing""").param("owner", owner.value()).param("now", at).update();
	}

}
