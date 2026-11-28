package dev.myatlas.profile.application;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.profile.BaselineReason;
import dev.myatlas.profile.Height;
import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.PreferencesChanged;
import dev.myatlas.profile.ProfileQueries;
import dev.myatlas.profile.ProfileOnboarding;
import dev.myatlas.profile.Weight;
import dev.myatlas.profile.domain.AppUser;
import dev.myatlas.profile.domain.AppUserRepository;
import dev.myatlas.profile.domain.BaselineSnapshot;
import dev.myatlas.profile.domain.BaselineSnapshotRepository;
import dev.myatlas.profile.domain.StoredPersonalContext;
import dev.myatlas.profile.domain.StoredPersonalContextRepository;
import dev.myatlas.profile.domain.StoredPreferences;
import dev.myatlas.profile.domain.StoredPreferencesRepository;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;

/** Profile use cases (BE-3.10, BE-3.11). Every confirmed change of the baseline data appends a snapshot (D-7). */
@Service
@Transactional
public class ProfileService implements ProfileOnboarding, ProfileQueries {

	private final AppUserRepository users;

	private final StoredPreferencesRepository preferences;

	private final StoredPersonalContextRepository personalContexts;

	private final BaselineSnapshotRepository snapshots;

	private final ApplicationEventPublisher events;

	private final JsonMapper jsonMapper;

	private final Clock clock;

	ProfileService(AppUserRepository users, StoredPreferencesRepository preferences,
			StoredPersonalContextRepository personalContexts, BaselineSnapshotRepository snapshots,
			ApplicationEventPublisher events, JsonMapper jsonMapper, Clock clock) {
		this.users = users;
		this.preferences = preferences;
		this.personalContexts = personalContexts;
		this.snapshots = snapshots;
		this.events = events;
		this.jsonMapper = jsonMapper;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public ProfileView get(OwnerId owner) {
		return view(user(owner));
	}

	/** {@code PUT /profile}: replaces display name, preferences and personal context ({@code If-Match} required). */
	public ProfileView replace(OwnerId owner, String ifMatch, String displayName, Preferences newPreferences,
			PersonalContext newContext) {
		AppUser user = user(owner);
		ETags.requireMatch(ifMatch, user.getVersion());
		boolean preferencesChanged = applyPreferences(owner, newPreferences);
		boolean contextChanged = applyPersonalContext(owner, newContext == null ? PersonalContext.EMPTY : newContext);
		Instant now = clock.instant();
		user.changed(normalise(displayName), now);
		users.flush();
		if (preferencesChanged || contextChanged) {
			capture(owner, BaselineReason.PROFILE_CHANGED, now);
		}
		return view(user);
	}

	@Override
	public void replacePreferences(OwnerId owner, Preferences newPreferences) {
		AppUser user = user(owner);
		if (applyPreferences(owner, newPreferences)) {
			user.changed(user.getDisplayName(), clock.instant());
		}
	}

	@Override
	public void replacePersonalContext(OwnerId owner, PersonalContext newContext) {
		AppUser user = user(owner);
		if (applyPersonalContext(owner, newContext)) {
			user.changed(user.getDisplayName(), clock.instant());
		}
	}

	@Override
	public void captureBaseline(OwnerId owner, BaselineReason reason) {
		user(owner);
		capture(owner, reason, clock.instant());
	}

	private boolean applyPreferences(OwnerId owner, Preferences newPreferences) {
		Objects.requireNonNull(newPreferences, "preferences");
		StoredPreferences stored = preferences.findById(owner.value())
			.orElseGet(() -> preferences.save(new StoredPreferences(owner.value(), newPreferences)));
		if (stored.toPreferences().equals(newPreferences)) {
			return false;
		}
		stored.replace(newPreferences);
		events.publishEvent(new PreferencesChanged(owner, newPreferences));
		return true;
	}

	private boolean applyPersonalContext(OwnerId owner, PersonalContext newContext) {
		PersonalContext current = currentContext(owner);
		if (sameContext(current, newContext)) {
			return false;
		}
		var stored = personalContexts.findById(owner.value());
		if (newContext.isEmpty()) {
			stored.ifPresent(personalContexts::delete);
		}
		else if (stored.isPresent()) {
			stored.get().replace(newContext);
		}
		else {
			personalContexts.save(new StoredPersonalContext(owner.value(), newContext));
		}
		return true;
	}

	private static boolean sameContext(PersonalContext a, PersonalContext b) {
		return normalised(a).equals(normalised(b));
	}

	private static PersonalContext normalised(PersonalContext context) {
		return new PersonalContext(
				context.height() == null ? null
						: new Height(context.height().value().stripTrailingZeros(), context.height().unit()),
				context.weight() == null ? null
						: new Weight(context.weight().value().stripTrailingZeros(), context.weight().unit()),
				context.relationshipStatus());
	}

	private void capture(OwnerId owner, BaselineReason reason, Instant now) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("preferences", currentPreferences(owner));
		payload.put("personalContext", currentContext(owner));
		snapshots.save(new BaselineSnapshot(Ids.newId(), owner.value(), now, reason,
				jsonMapper.writeValueAsString(payload)));
	}

	private ProfileView view(AppUser user) {
		OwnerId owner = OwnerId.of(user.getId());
		return new ProfileView(user.getDisplayName(), currentPreferences(owner), currentContext(owner),
				user.getVersion());
	}

	@Override
	@Transactional(readOnly = true)
	public Preferences preferences(OwnerId owner) {
		return currentPreferences(owner);
	}

	private Preferences currentPreferences(OwnerId owner) {
		return preferences.findById(owner.value()).map(StoredPreferences::toPreferences).orElse(Preferences.DEFAULTS);
	}

	private PersonalContext currentContext(OwnerId owner) {
		return personalContexts.findById(owner.value())
			.map(StoredPersonalContext::toPersonalContext)
			.orElse(PersonalContext.EMPTY);
	}

	private AppUser user(OwnerId owner) {
		return users.findById(owner.value()).orElseThrow(() -> AtlasException.notFound("profile"));
	}

	private static String normalise(String displayName) {
		if (displayName == null) {
			return null;
		}
		String trimmed = displayName.strip();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
