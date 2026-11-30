package dev.myatlas.goals.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.goals.application.RewardRequest;
import dev.myatlas.goals.application.RewardService;
import dev.myatlas.goals.application.RewardView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/**
 * Rewards (UI: Milestone Awards) of goals and nodes (API-CONTRACT §9.6, FQ-10). The {@code ETag} is the version of
 * the goal or node that owns the reward.
 */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/goals/{goalId}")
@Tag(name = "Goal rewards")
class RewardController {

	private final RewardService rewards;

	private final CurrentOwner currentOwner;

	RewardController(RewardService rewards, CurrentOwner currentOwner) {
		this.rewards = rewards;
		this.currentOwner = currentOwner;
	}

	@PutMapping("/reward")
	@Operation(operationId = "putGoalReward", summary = "Set the goal's reward (If-Match: the goal's ETag)")
	ResponseEntity<RewardView> putGoalReward(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody RewardRequest request) {
		return respond(rewards.putGoalReward(currentOwner.get(), goalId, ifMatch, request));
	}

	@DeleteMapping("/reward")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalReward", summary = "Remove the goal's reward")
	void deleteGoalReward(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		rewards.deleteGoalReward(currentOwner.get(), goalId, ifMatch);
	}

	@PostMapping("/reward/redeem")
	@Operation(operationId = "redeemGoalReward", summary = "Mark the earned goal reward as redeemed")
	ResponseEntity<RewardView> redeemGoalReward(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		return respond(rewards.redeemGoalReward(currentOwner.get(), goalId, ifMatch));
	}

	@PutMapping("/nodes/{nodeId}/reward")
	@Operation(operationId = "putGoalNodeReward", summary = "Set the node's reward (If-Match: the node's ETag)")
	ResponseEntity<RewardView> putNodeReward(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody RewardRequest request) {
		return respond(rewards.putNodeReward(currentOwner.get(), goalId, nodeId, ifMatch, request));
	}

	@DeleteMapping("/nodes/{nodeId}/reward")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalNodeReward", summary = "Remove the node's reward")
	void deleteNodeReward(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		rewards.deleteNodeReward(currentOwner.get(), goalId, nodeId, ifMatch);
	}

	@PostMapping("/nodes/{nodeId}/reward/redeem")
	@Operation(operationId = "redeemGoalNodeReward", summary = "Mark the earned node reward as redeemed")
	ResponseEntity<RewardView> redeemNodeReward(@PathVariable UUID goalId, @PathVariable UUID nodeId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		return respond(rewards.redeemNodeReward(currentOwner.get(), goalId, nodeId, ifMatch));
	}

	private static ResponseEntity<RewardView> respond(RewardView.Versioned versioned) {
		return Locations.ok(versioned.ownerVersion(), versioned.reward());
	}

}
