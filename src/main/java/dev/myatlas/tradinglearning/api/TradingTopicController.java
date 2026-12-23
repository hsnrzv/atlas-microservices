package dev.myatlas.tradinglearning.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;
import dev.myatlas.tradinglearning.application.TradingTopicRequest;
import dev.myatlas.tradinglearning.application.TradingTopicService;
import dev.myatlas.tradinglearning.application.TradingTopicService.TopicFilter;
import dev.myatlas.tradinglearning.application.TradingTopicView;
import dev.myatlas.tradinglearning.domain.TradingTopicArea;
import dev.myatlas.tradinglearning.domain.TradingTopicStatus;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/trading/topics")
@Tag(name = "Trading learning")
class TradingTopicController {

	private final TradingTopicService topics;

	private final CurrentOwner currentOwner;

	TradingTopicController(TradingTopicService topics, CurrentOwner currentOwner) {
		this.topics = topics;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listTradingTopics", summary = "The owner's trading topics (default sort: area, name)")
	PageResponse<TradingTopicView> list(@RequestParam(required = false) List<TradingTopicStatus> status,
			@RequestParam(required = false) List<TradingTopicArea> area,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return topics.list(currentOwner.get(), new TopicFilter(status, area, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createTradingTopic", summary = "Add a trading topic to study")
	ResponseEntity<TradingTopicView> create(@Valid @RequestBody TradingTopicRequest request) {
		TradingTopicView topic = topics.create(currentOwner.get(), request);
		return Locations.created(topic.id(), topic.version(), topic);
	}

	@GetMapping("/{tradingTopicId}")
	@Operation(operationId = "getTradingTopic", summary = "A trading topic")
	ResponseEntity<TradingTopicView> get(@PathVariable UUID tradingTopicId) {
		TradingTopicView topic = topics.get(currentOwner.get(), tradingTopicId);
		return Locations.ok(topic.version(), topic);
	}

	@PutMapping("/{tradingTopicId}")
	@Operation(operationId = "replaceTradingTopic", summary = "Replace a trading topic")
	ResponseEntity<TradingTopicView> replace(@PathVariable UUID tradingTopicId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody TradingTopicRequest request) {
		TradingTopicView topic = topics.replace(currentOwner.get(), tradingTopicId, ifMatch, request);
		return Locations.ok(topic.version(), topic);
	}

	@DeleteMapping("/{tradingTopicId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteTradingTopic",
			summary = "Delete a trading topic; its journal entries and trades stay without the topic")
	void delete(@PathVariable UUID tradingTopicId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		topics.delete(currentOwner.get(), tradingTopicId, ifMatch);
	}

}
