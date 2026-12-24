package dev.myatlas.profile.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import dev.myatlas.profile.OwnerRegistered;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.domain.AppUserRepository;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.Ids;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.security.AuthenticatedSubject;
import dev.myatlas.shared.security.CurrentSubject;

/**
 * Maps the authenticated {@code (iss, subject claim)} to the owner and creates the owner with default preferences on the
 * first request (ADR-0005 §5). Creation runs in its own transaction with {@code ON CONFLICT DO NOTHING}, so two
 * concurrent first requests end with one owner.
 */
@Component
class JustInTimeCurrentOwner implements CurrentOwner {

	private final AppUserRepository users;

	private final JdbcClient jdbc;

	private final TransactionTemplate newTransaction;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final CurrentSubject currentSubject;

	JustInTimeCurrentOwner(AppUserRepository users, JdbcClient jdbc, PlatformTransactionManager transactionManager,
			ApplicationEventPublisher events, Clock clock, CurrentSubject currentSubject) {
		this.users = users;
		this.currentSubject = currentSubject;
		this.jdbc = jdbc;
		this.events = events;
		this.clock = clock;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@Override
	public OwnerId get() {
		AuthenticatedSubject subject = currentSubject.get();
		return users.findIdByIssuerAndSubject(subject.issuer(), subject.subject())
			.map(OwnerId::of)
			.orElseGet(() -> register(subject));
	}

	private OwnerId register(AuthenticatedSubject subject) {
		return newTransaction.execute(status -> {
			Timestamp now = Timestamp.from(clock.instant());
			UUID id = Ids.newId();
			int inserted = jdbc.sql("""
					insert into profile_app_user (id, issuer, subject, created_at, updated_at, version)
					values (:id, :issuer, :subject, :now, :now, 0)
					on conflict (issuer, subject) do nothing""")
				.param("id", id)
				.param("issuer", subject.issuer())
				.param("subject", subject.subject())
				.param("now", now)
				.update();
			if (inserted == 0) {
				return OwnerId.of(jdbc.sql("select id from profile_app_user where issuer = :issuer and subject = :subject")
					.param("issuer", subject.issuer())
					.param("subject", subject.subject())
					.query(UUID.class)
					.single());
			}
			Preferences defaults = Preferences.DEFAULTS;
			jdbc.sql("""
					insert into profile_preferences (owner_id, locale, timezone, currency, week_start, measurement_system, theme)
					values (:id, :locale, :timezone, :currency, :weekStart, :measurementSystem, :theme)""")
				.param("id", id)
				.param("locale", defaults.locale())
				.param("timezone", defaults.timezone())
				.param("currency", defaults.currency())
				.param("weekStart", defaults.weekStart().name())
				.param("measurementSystem", defaults.measurementSystem().name())
				.param("theme", defaults.theme().name())
				.update();
			OwnerId owner = OwnerId.of(id);
			events.publishEvent(new OwnerRegistered(owner));
			return owner;
		});
	}

}
