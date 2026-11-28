package dev.myatlas.goals.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.ExcludedNode;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.goals.ProgressPolicy;

class GoalTreeTest {

	private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

	private Goal goal;

	private final List<GoalNode> nodes = new ArrayList<>();

	private final List<NodeDependency> dependencies = new ArrayList<>();

	private final List<LockOverride> overrides = new ArrayList<>();

	@BeforeEach
	void setUp() {
		goal = new Goal(UUID.randomUUID(), "Run a marathon", GoalStatus.ACTIVE, NOW);
	}

	private GoalNode node(GoalNode parent, NodeType type, String title) {
		int order = (int) nodes.stream()
			.filter(n -> parent == null ? n.getParentId() == null : parent.getId().equals(n.getParentId()))
			.count();
		GoalNode node = new GoalNode(goal.getId(), parent == null ? null : parent.getId(), type, title, order, NOW);
		nodes.add(node);
		return node;
	}

	private void dependency(GoalNode prerequisite, GoalNode dependent) {
		dependencies.add(new NodeDependency(goal.getId(), prerequisite.getId(), dependent.getId(), NOW));
	}

	private GoalTree tree() {
		return new GoalTree(goal, nodes, dependencies, overrides);
	}

	private static BigDecimal dec(String value) {
		return new BigDecimal(value);
	}

	@Test
	void emptyGoalHasNoProgressAndNoNextNode() {
		GoalTree tree = tree();

		assertThat(tree.goalProgress()).isNull();
		assertThat(tree.nextAvailable()).isEmpty();
		assertThat(tree.achievedWaypoints()).isZero();
		assertThat(tree.size()).isZero();
		assertThat(tree.goal()).isSameAs(goal);
	}

	@Test
	void completedGoalWithoutNodesIsAtHundredPercent() {
		goal.changeStatus(GoalStatus.COMPLETED);

		assertThat(tree().goalProgress().percent()).isEqualByComparingTo("100.0");
	}

	@Test
	void goalProgressIsWeightedAverageOfTopLevel() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.MILESTONE, "B");
		node(a, NodeType.TASK, "a1").changeStatus(NodeStatus.COMPLETED, NOW);
		node(a, NodeType.TASK, "a2");
		b.setProgressWeight(dec("3"));

		Progress progress = tree().goalProgress();

		// A = 0.5 (weight 1), B = 0 (weight 3) → 0.5 / 4 = 12.5 %
		assertThat(progress.percent()).isEqualByComparingTo("12.5");
		assertThat(progress.policy()).isEqualTo(ProgressPolicy.DERIVED);
		assertThat(progress.countedWeight()).isEqualByComparingTo("0.5");
		assertThat(progress.totalWeight()).isEqualByComparingTo("4");
		assertThat(progress.excludedNodes()).isEmpty();
	}

	/** The three-level tree that {@code GoalPersistenceIT} stores and reloads; both must give the same result. */
	@Test
	void threeLevelTreeWithWeightsExclusionsAndManualNodes() {
		GoalNode m1 = node(null, NodeType.MILESTONE, "M1");
		m1.setProgressWeight(dec("2"));
		GoalNode c1 = node(m1, NodeType.CHECKPOINT, "C1");
		node(c1, NodeType.TASK, "t1").changeStatus(NodeStatus.COMPLETED, NOW);
		node(c1, NodeType.TASK, "t2");
		node(c1, NodeType.TASK, "t3").changeStatus(NodeStatus.SKIPPED, NOW);
		node(m1, NodeType.CHECKPOINT, "C2").setProgress(ProgressPolicy.MANUAL, dec("40"));
		node(m1, NodeType.TASK, "t4").changeStatus(NodeStatus.CANCELLED, NOW);
		GoalNode m2 = node(null, NodeType.MILESTONE, "M2");
		GoalNode t5 = node(m2, NodeType.TASK, "t5");
		t5.setProgressWeight(dec("3"));
		t5.changeStatus(NodeStatus.COMPLETED, NOW);
		node(m2, NodeType.TASK, "t6");
		GoalNode m3 = node(null, NodeType.MILESTONE, "M3");
		node(m3, NodeType.TASK, "t7").changeStatus(NodeStatus.CANCELLED, NOW);

		GoalTree tree = tree();
		Progress progress = tree.goalProgress();

		// C1 = 1/2, C2 = 40 %, M1 = (0.5 + 0.4) / 2 = 0.45; M2 = 3/4; M3 excluded → (2 × 0.45 + 0.75) / 3 = 55 %
		assertThat(tree.nodeProgress(c1).percent()).isEqualByComparingTo("50.0");
		assertThat(tree.nodeProgress(m1).percent()).isEqualByComparingTo("45.0");
		assertThat(tree.nodeProgress(m2).percent()).isEqualByComparingTo("75.0");
		assertThat(tree.nodeProgress(m3)).isNull();
		assertThat(progress.percent()).isEqualByComparingTo("55.0");
		assertThat(progress.countedWeight()).isEqualByComparingTo("1.65");
		assertThat(progress.totalWeight()).isEqualByComparingTo("3");
		assertThat(progress.excludedNodes()).extracting(ExcludedNode::title).containsExactly("t3", "t4", "t7");
	}

	@Test
	void percentRoundsHalfEvenToOneDecimal() {
		assertThat(GoalTree.percent(BigDecimal.ONE, dec("3"))).isEqualByComparingTo("33.3");
		assertThat(GoalTree.percent(dec("2"), dec("3"))).isEqualByComparingTo("66.7");
		assertThat(GoalTree.percent(dec("0.00125"), BigDecimal.ONE)).isEqualByComparingTo("0.1");
		assertThat(GoalTree.percent(dec("0.00075"), BigDecimal.ONE)).isEqualByComparingTo("0.1");
		assertThat(GoalTree.percent(dec("0.00025"), BigDecimal.ONE)).isEqualByComparingTo("0.0");
	}

	@Test
	void skippedAndCancelledNodesAreExcluded() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.MILESTONE, "B");
		GoalNode c = node(null, NodeType.MILESTONE, "C");
		a.changeStatus(NodeStatus.COMPLETED, NOW);
		b.changeStatus(NodeStatus.SKIPPED, NOW);
		node(c, NodeType.TASK, "c1").changeStatus(NodeStatus.CANCELLED, NOW);
		node(c, NodeType.TASK, "c2");

		GoalTree tree = tree();
		Progress progress = tree.goalProgress();

		assertThat(progress.percent()).isEqualByComparingTo("50.0");
		assertThat(progress.excludedNodes()).extracting(ExcludedNode::title).containsExactly("B", "c1");
		assertThat(tree.contribution(b)).isEmpty();
		assertThat(tree.nodeProgress(c).excludedNodes()).extracting(ExcludedNode::title).containsExactly("c1");
	}

	@Test
	void parentWhoseChildrenAreAllExcludedIsExcludedItself() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.MILESTONE, "B");
		node(a, NodeType.TASK, "a1").changeStatus(NodeStatus.SKIPPED, NOW);
		b.changeStatus(NodeStatus.COMPLETED, NOW);

		GoalTree tree = tree();

		assertThat(tree.contribution(a)).isEmpty();
		assertThat(tree.nodeProgress(a)).isNull();
		assertThat(tree.goalProgress().percent()).isEqualByComparingTo("100.0");
	}

	@Test
	void everythingExcludedMeansNoGoalProgress() {
		node(null, NodeType.MILESTONE, "A").changeStatus(NodeStatus.CANCELLED, NOW);

		assertThat(tree().goalProgress()).isNull();
	}

	@Test
	void derivedLeafHasNoProgressObject() {
		GoalNode leaf = node(null, NodeType.TASK, "t");

		GoalTree tree = tree();

		assertThat(tree.nodeProgress(leaf)).isNull();
		assertThat(tree.contribution(leaf)).contains(BigDecimal.ZERO);
	}

	@Test
	void manualNodeUsesItsPercentage() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.TASK, "B");
		a.setProgress(ProgressPolicy.MANUAL, dec("40"));
		node(a, NodeType.TASK, "ignored").changeStatus(NodeStatus.COMPLETED, NOW);
		b.setProgress(ProgressPolicy.MANUAL, null);

		GoalTree tree = tree();

		assertThat(tree.nodeProgress(a).percent()).isEqualByComparingTo("40.0");
		assertThat(tree.nodeProgress(a).policy()).isEqualTo(ProgressPolicy.MANUAL);
		assertThat(tree.nodeProgress(b).percent()).isEqualByComparingTo("0.0");
		assertThat(tree.goalProgress().percent()).isEqualByComparingTo("20.0");
	}

	@Test
	void completedManualNodeCountsAsFull() {
		GoalNode a = node(null, NodeType.TASK, "A");
		a.setProgress(ProgressPolicy.MANUAL, dec("10"));
		a.changeStatus(NodeStatus.COMPLETED, NOW);

		GoalTree tree = tree();

		assertThat(tree.nodeProgress(a).percent()).isEqualByComparingTo("100.0");
		assertThat(tree.goalProgress().percent()).isEqualByComparingTo("100.0");
	}

	@Test
	void manualGoalPolicyOverridesTheTree() {
		node(null, NodeType.TASK, "A").changeStatus(NodeStatus.COMPLETED, NOW);
		goal.setProgress(ProgressPolicy.MANUAL, dec("33.33"));

		Progress progress = tree().goalProgress();

		assertThat(progress.percent()).isEqualByComparingTo("33.3");
		assertThat(progress.policy()).isEqualTo(ProgressPolicy.MANUAL);
		assertThat(progress.countedWeight()).isNull();
	}

	@Test
	void treeOrderDepthAndStructure() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.MILESTONE, "B");
		GoalNode a1 = node(a, NodeType.CHECKPOINT, "a1");
		GoalNode a1x = node(a1, NodeType.TASK, "a1x");
		GoalNode a2 = node(a, NodeType.TASK, "a2");

		GoalTree tree = tree();

		assertThat(tree.nodesInTreeOrder()).containsExactly(a, a1, a1x, a2, b);
		assertThat(tree.depth(a.getId())).isEqualTo(1);
		assertThat(tree.depth(a1x.getId())).isEqualTo(3);
		assertThat(tree.depth(UUID.randomUUID())).isZero();
		assertThat(tree.height(a.getId())).isEqualTo(3);
		assertThat(tree.height(b.getId())).isEqualTo(1);
		assertThat(tree.subtree(a1.getId())).containsExactly(a1, a1x);
		assertThat(tree.subtree(UUID.randomUUID())).isEmpty();
		assertThat(tree.isInSubtree(a1x.getId(), a.getId())).isTrue();
		assertThat(tree.isInSubtree(b.getId(), a.getId())).isFalse();
		assertThat(tree.ancestors(a1x.getId())).containsExactly(a, a1);
		assertThat(tree.ancestors(a.getId())).isEmpty();
		assertThat(tree.find(a2.getId())).contains(a2);
		assertThat(tree.find(null)).isEmpty();
		assertThat(tree.children(a.getId())).containsExactly(a1, a2);
	}

	@Test
	void dependencyCycles() {
		GoalNode a = node(null, NodeType.TASK, "A");
		GoalNode b = node(null, NodeType.TASK, "B");
		GoalNode c = node(null, NodeType.TASK, "C");
		dependency(a, b);
		dependency(b, c);
		dependency(a, c);

		GoalTree tree = tree();

		assertThat(tree.wouldCreateCycle(c.getId(), a.getId())).isTrue();
		assertThat(tree.wouldCreateCycle(a.getId(), a.getId())).isTrue();
		assertThat(tree.wouldCreateCycle(a.getId(), c.getId())).isFalse();
		assertThat(tree.dependencies()).hasSize(3);
	}

	@Test
	void allConditionLocksUntilEveryPrerequisiteIsSatisfied() {
		GoalNode a = node(null, NodeType.TASK, "A");
		GoalNode b = node(null, NodeType.TASK, "B");
		GoalNode c = node(null, NodeType.TASK, "C");
		dependency(a, c);
		dependency(b, c);
		a.changeStatus(NodeStatus.COMPLETED, NOW);

		GoalTree.Availability locked = tree().availability(c);
		assertThat(locked.state()).isEqualTo(AvailabilityState.LOCKED);
		assertThat(locked.blockers()).containsExactly(b);

		b.changeStatus(NodeStatus.SKIPPED, NOW);
		assertThat(tree().availability(c).state()).isEqualTo(AvailabilityState.AVAILABLE);
		assertThat(tree().availability(c).blockers()).isEmpty();
	}

	@Test
	void anyConditionNeedsOneSatisfiedPrerequisite() {
		GoalNode a = node(null, NodeType.TASK, "A");
		GoalNode b = node(null, NodeType.TASK, "B");
		GoalNode c = node(null, NodeType.TASK, "C");
		c.setUnlockCondition(UnlockCondition.ANY);
		dependency(a, c);
		dependency(b, c);

		assertThat(tree().availability(c).blockers()).containsExactly(a, b);
		assertThat(tree().isLocked(c)).isTrue();

		a.changeStatus(NodeStatus.COMPLETED, NOW);
		assertThat(tree().isLocked(c)).isFalse();
		assertThat(tree().availability(a).state()).isEqualTo(AvailabilityState.AVAILABLE);
	}

	@Test
	void activeOverrideUnlocks() {
		GoalNode a = node(null, NodeType.TASK, "A");
		GoalNode b = node(null, NodeType.TASK, "B");
		dependency(a, b);
		LockOverride override = new LockOverride(goal.getId(), b.getId(), "Did it elsewhere", NOW);
		overrides.add(override);

		GoalTree.Availability availability = tree().availability(b);
		assertThat(availability.state()).isEqualTo(AvailabilityState.OVERRIDDEN);
		assertThat(availability.override()).isSameAs(override);
		assertThat(tree().activeOverride(b.getId())).contains(override);

		override.revoke(NOW);
		assertThat(tree().availability(b).state()).isEqualTo(AvailabilityState.LOCKED);
		assertThat(tree().activeOverride(b.getId())).isEmpty();
	}

	@Test
	void nextAvailablePrefersFirstUnlockedOpenWaypoint() {
		GoalNode done = node(null, NodeType.MILESTONE, "Done");
		GoalNode locked = node(null, NodeType.MILESTONE, "Locked");
		GoalNode open = node(null, NodeType.CHECKPOINT, "Open");
		node(null, NodeType.TASK, "Loose step");
		done.changeStatus(NodeStatus.COMPLETED, NOW);
		dependency(node(open, NodeType.TASK, "Blocker"), locked);

		GoalTree tree = tree();

		assertThat(tree.nextAvailable()).contains(open);
		assertThat(tree.achievedWaypoints()).isEqualTo(1);
	}

	@Test
	void nextAvailableFallsBackToLockedWaypointAndToSteps() {
		GoalNode a = node(null, NodeType.MILESTONE, "A");
		GoalNode b = node(null, NodeType.MILESTONE, "B");
		dependency(b, a);
		dependency(node(b, NodeType.TASK, "x"), b);

		assertThat(tree().nextAvailable()).contains(a);

		nodes.clear();
		dependencies.clear();
		GoalNode step = node(null, NodeType.TASK, "Only step");
		assertThat(tree().nextAvailable()).contains(step);
	}

	@Test
	void waypointsFollowTheirSteps() {
		GoalNode m = node(null, NodeType.MILESTONE, "M");
		GoalNode c = node(m, NodeType.CHECKPOINT, "C");
		GoalNode t1 = node(c, NodeType.TASK, "t1");
		GoalNode t2 = node(c, NodeType.TASK, "t2");
		node(m, NodeType.TASK, "t3").changeStatus(NodeStatus.CANCELLED, NOW);

		t1.changeStatus(NodeStatus.IN_PROGRESS, NOW);
		List<GoalTree.StatusChange> started = tree().deriveWaypointStatuses(NOW);
		assertThat(started).extracting(GoalTree.StatusChange::node).containsExactly(c, m);
		assertThat(c.getStatus()).isEqualTo(NodeStatus.IN_PROGRESS);
		assertThat(m.getStatus()).isEqualTo(NodeStatus.IN_PROGRESS);

		t1.changeStatus(NodeStatus.COMPLETED, NOW);
		t2.changeStatus(NodeStatus.SKIPPED, NOW);
		GoalTree tree = tree();
		assertThat(tree.goalProgress().percent()).isEqualByComparingTo("100.0");
		List<GoalTree.StatusChange> completed = tree.deriveWaypointStatuses(NOW);
		assertThat(completed).extracting(GoalTree.StatusChange::to)
			.containsExactly(NodeStatus.COMPLETED, NodeStatus.COMPLETED);
		assertThat(m.getCompletedAt()).isEqualTo(NOW);
		assertThat(tree.goalProgress().percent()).isEqualByComparingTo("100.0");
		assertThat(tree.hasOpenCountedDescendants(m.getId())).isFalse();

		t1.changeStatus(NodeStatus.NOT_STARTED, NOW);
		List<GoalTree.StatusChange> reopened = tree().deriveWaypointStatuses(NOW);
		assertThat(reopened).extracting(GoalTree.StatusChange::from)
			.containsExactly(NodeStatus.COMPLETED, NodeStatus.COMPLETED);
		assertThat(c.getStatus()).isEqualTo(NodeStatus.NOT_STARTED);
		assertThat(m.getCompletedAt()).isNull();
		assertThat(tree().hasOpenCountedDescendants(m.getId())).isTrue();
		assertThat(tree().deriveWaypointStatuses(NOW)).isEmpty();
	}

	@Test
	void waypointsWithoutCountedChildrenKeepTheirStatus() {
		GoalNode empty = node(null, NodeType.MILESTONE, "Empty");
		empty.changeStatus(NodeStatus.IN_PROGRESS, NOW);
		GoalNode skipped = node(null, NodeType.CHECKPOINT, "Skipped");
		node(skipped, NodeType.TASK, "t").changeStatus(NodeStatus.COMPLETED, NOW);
		skipped.changeStatus(NodeStatus.SKIPPED, NOW);
		GoalNode onlyExcluded = node(null, NodeType.CHECKPOINT, "Only excluded");
		node(onlyExcluded, NodeType.TASK, "x").changeStatus(NodeStatus.CANCELLED, NOW);
		GoalNode step = node(null, NodeType.TASK, "Step");
		node(step, NodeType.TASK, "sub").changeStatus(NodeStatus.COMPLETED, NOW);

		GoalTree tree = tree();

		assertThat(tree.deriveWaypointStatuses(NOW)).isEmpty();
		assertThat(tree.derivedStatus(empty)).isEqualTo(NodeStatus.IN_PROGRESS);
		assertThat(tree.derivedStatus(skipped)).isEqualTo(NodeStatus.SKIPPED);
		assertThat(tree.derivedStatus(onlyExcluded)).isEqualTo(NodeStatus.NOT_STARTED);
		assertThat(tree.derivedStatus(step)).isEqualTo(NodeStatus.NOT_STARTED);
	}

	@Test
	void danglingParentsEdgesAndOverridesAreIgnored() {
		GoalNode orphan = new GoalNode(goal.getId(), UUID.randomUUID(), NodeType.TASK, "Orphan", 0, NOW);
		nodes.add(orphan);
		dependencies.add(new NodeDependency(goal.getId(), UUID.randomUUID(), orphan.getId(), NOW));
		overrides.add(new LockOverride(goal.getId(), UUID.randomUUID(), "gone", NOW));

		GoalTree tree = tree();

		assertThat(tree.children(null)).containsExactly(orphan);
		assertThat(tree.depth(orphan.getId())).isEqualTo(1);
		assertThat(tree.dependencies()).isEmpty();
		assertThat(tree.availability(orphan).state()).isEqualTo(AvailabilityState.AVAILABLE);
	}

}
