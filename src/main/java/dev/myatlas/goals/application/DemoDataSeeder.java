package dev.myatlas.goals.application;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.profile.OwnerRegistered;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.time.DatePrecision;
import dev.myatlas.shared.time.PlannedDate;

/**
 * Demo data (PLAN-BACKEND B-11, §20.2): with {@code atlas.demo-data.enabled=true}, every newly registered owner gets
 * exactly one sample goal (a Master's degree plan), created through the normal use cases. Demo data exists only on the
 * local stage: {@code application-local.yaml} turns it on, it is off everywhere else, and the application refuses to
 * start with it unless the {@code local} profile is active and no deployed profile ({@code test}, {@code prod}) is.
 * <p>
 * Seeding runs after the owner's registration commits, in its own transaction, so a failure leaves the owner without
 * the sample but never fails the request. One deviation from the frontend sample: the optional thesis keeps the
 * default progress weight, because weights must be positive (API-CONTRACT §9.6).
 */
@Component
@ConditionalOnBooleanProperty(DemoDataSeeder.PROPERTY)
class DemoDataSeeder {

	static final String PROPERTY = "atlas.demo-data.enabled";

	static final String LOCAL_PROFILE = "local";

	/** Deployed stages ({@code test}, {@code prod}) and the retired {@code dev}/{@code staging} names. */
	static final List<String> FORBIDDEN_PROFILES = List.of("test", "prod", "dev", "staging");

	static final String TITLE = "Complete an online Master’s degree in Computer Science / AI";

	private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

	private static final String ANY = "*";

	private final GoalService goals;

	private final NodeService nodes;

	private final RewardService rewards;

	private final TransactionTemplate newTransaction;

	DemoDataSeeder(GoalService goals, NodeService nodes, RewardService rewards,
			PlatformTransactionManager transactionManager, Environment environment) {
		check(environment);
		this.goals = goals;
		this.nodes = nodes;
		this.rewards = rewards;
		this.newTransaction = new TransactionTemplate(transactionManager);
		this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		log.warn("{} is true: every new owner gets the sample goal (local demo mode, B-11)", PROPERTY);
	}

	static void check(Environment environment) {
		List<String> profiles = Arrays.asList(environment.getActiveProfiles());
		List<String> forbidden = profiles.stream().filter(FORBIDDEN_PROFILES::contains).toList();
		if (!profiles.contains(LOCAL_PROFILE) || !forbidden.isEmpty()) {
			throw new IllegalStateException(PROPERTY + " must only be true with the '" + LOCAL_PROFILE
					+ "' profile (active: " + profiles + "); demo data is never seeded on a deployed stage.");
		}
	}

	@TransactionalEventListener
	void on(OwnerRegistered event) {
		try {
			newTransaction.executeWithoutResult(status -> seed(event.owner()));
		}
		catch (RuntimeException ex) {
			log.warn("Could not seed the demo goal for a new owner", ex);
		}
	}

	void seed(OwnerId owner) {
		UUID goal = goals.create(owner, new GoalCreateRequest(TITLE, null, null, IkigaiAreaKey.CAREER, null, null,
				SettableGoalStatus.ACTIVE, null, year(2030), null, null, null))
			.id();
		rewards.putGoalReward(owner, goal, ANY, new RewardRequest("Graduation celebration"));

		UUID application = milestone(owner, goal, "Submit application", new PlannedDate(LocalDate.of(2026, 12, 1),
				DatePrecision.MONTH),
				"Application submitted and confirmation saved. Refine this outcome for your own programme and "
						+ "application.");
		UUID requirements = task(owner, goal, application, "Confirm programme requirements", null, null);
		UUID records = task(owner, goal, application, "Gather academic records", null, null);
		UUID statement = task(owner, goal, application, "Draft personal statement",
				"Prepare a first draft that explains your interests in Computer Science / AI and why this "
						+ "destination matters to you.",
				"""
						1. I have explained my motivation for studying Computer Science / AI.
						2. I have connected relevant experience to my learning goals.
						3. I have reviewed the draft for clarity and saved a version to revisit.""");
		UUID checklist = task(owner, goal, application, "Review application checklist", null, null);
		UUID submit = task(owner, goal, application, "Submit the application", null, null);
		nodes.addDependency(owner, goal, new DependencyRequest(checklist, submit));
		nodes.complete(owner, goal, requirements, ANY);
		nodes.complete(owner, goal, records, ANY);
		NodePatch inProgress = new NodePatch();
		inProgress.setStatus(SettableNodeStatus.IN_PROGRESS);
		nodes.patch(owner, goal, statement, ANY, inProgress);

		milestone(owner, goal, "Receive admission decision", null, null);
		milestone(owner, goal, "Start studying", year(2027), null);
		milestone(owner, goal, "Complete foundational coursework", null, null);
		milestone(owner, goal, "Complete elective coursework", null, null);
		milestone(owner, goal, "Complete thesis/capstone", null, null);
		milestone(owner, goal, "Graduate", year(2030), null);
	}

	private UUID milestone(OwnerId owner, UUID goal, String title, PlannedDate due, String outcome) {
		return node(owner, goal, null, NodeType.MILESTONE, title, null, outcome, due);
	}

	private UUID task(OwnerId owner, UUID goal, UUID parent, String title, String description, String outcome) {
		return node(owner, goal, parent, NodeType.TASK, title, description, outcome, null);
	}

	private UUID node(OwnerId owner, UUID goal, UUID parent, NodeType type, String title, String description,
			String outcome, PlannedDate due) {
		return nodes.create(owner, goal, new NodeCreateRequest(parent, type, title, outcome, description, null, due,
				null, null, null, null))
			.id();
	}

	private static PlannedDate year(int year) {
		return new PlannedDate(LocalDate.of(year, 1, 1), DatePrecision.YEAR);
	}

}
