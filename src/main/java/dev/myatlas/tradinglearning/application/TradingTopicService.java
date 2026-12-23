package dev.myatlas.tradinglearning.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.tradinglearning.domain.GoalLink;
import dev.myatlas.tradinglearning.domain.TradingJournalEntryRepository;
import dev.myatlas.tradinglearning.domain.TradingJournalEntryRepository.TopicMinutes;
import dev.myatlas.tradinglearning.domain.TradingTopic;
import dev.myatlas.tradinglearning.domain.TradingTopicArea;
import dev.myatlas.tradinglearning.domain.TradingTopicRepository;
import dev.myatlas.tradinglearning.domain.TradingTopicStatus;

/** Trading topics (BE-8.61): what the owner studies, with one self-assessed level and goal links. */
@Service
@Transactional
public class TradingTopicService {

	/** Filters of {@code GET /trading/topics}; {@code null} or empty means any. */
	public record TopicFilter(List<TradingTopicStatus> statuses, List<TradingTopicArea> areas, UUID goalId) {
	}

	static final Map<String, String> SORT_FIELDS = Map.of("area", "area", "name", "name", "status", "status",
			"createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("area"), Sort.Order.asc("name").ignoreCase());

	private final TradingTopicRepository topics;

	private final TradingJournalEntryRepository journal;

	private final TradingGoalLinks links;

	private final Clock clock;

	TradingTopicService(TradingTopicRepository topics, TradingJournalEntryRepository journal, TradingGoalLinks links,
			Clock clock) {
		this.topics = topics;
		this.journal = journal;
		this.links = links;
		this.clock = clock;
	}

	public TradingTopicView create(OwnerId owner, TradingTopicRequest request) {
		TradingTopic topic = new TradingTopic(owner.value(), values(owner, null, request, GoalLink.NONE),
				clock.instant());
		topics.saveAndFlush(topic);
		return TradingTopicView.of(topic, 0);
	}

	@Transactional(readOnly = true)
	public PageResponse<TradingTopicView> list(OwnerId owner, TopicFilter filter, Integer page, Integer size,
			List<String> sort) {
		Page<TradingTopic> found = topics.findAll(specification(owner, filter),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT));
		Map<UUID, Long> minutes = studyMinutes(owner, found.map(TradingTopic::getId).getContent());
		return PageResponse.of(found, topic -> TradingTopicView.of(topic, minutes.getOrDefault(topic.getId(), 0L)));
	}

	@Transactional(readOnly = true)
	public TradingTopicView get(OwnerId owner, UUID topicId) {
		return view(owner, load(owner, topicId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public TradingTopicView replace(OwnerId owner, UUID topicId, String ifMatch, TradingTopicRequest request) {
		TradingTopic topic = load(owner, topicId);
		ETags.requireMatch(ifMatch, topic.getVersion());
		topic.edit(values(owner, topic.getId(), request, topic.getGoalLink()), clock.instant());
		topics.flush();
		return view(owner, topic);
	}

	/** {@code DELETE} ({@code If-Match} required); journal entries and trades keep existing without the topic. */
	public void delete(OwnerId owner, UUID topicId, String ifMatch) {
		TradingTopic topic = load(owner, topicId);
		ETags.requireMatch(ifMatch, topic.getVersion());
		topics.delete(topic);
		topics.flush();
	}

	private TradingTopic load(OwnerId owner, UUID topicId) {
		return topics.findByIdAndOwnerId(topicId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Trading topic"));
	}

	private TradingTopicView view(OwnerId owner, TradingTopic topic) {
		return TradingTopicView.of(topic, studyMinutes(owner, List.of(topic.getId())).getOrDefault(topic.getId(), 0L));
	}

	private Map<UUID, Long> studyMinutes(OwnerId owner, List<UUID> topicIds) {
		if (topicIds.isEmpty()) {
			return Map.of();
		}
		return journal.studyMinutesByTopic(owner.value(), topicIds)
			.stream()
			.collect(Collectors.toMap(TopicMinutes::getTopicId, TopicMinutes::getMinutes));
	}

	private TradingTopic.Values values(OwnerId owner, UUID topicId, TradingTopicRequest request, GoalLink current) {
		String name = request.name().strip();
		if (topics.existsByOwnerIdAndNameIgnoreCaseAndIdNot(owner.value(), name,
				topicId == null ? new UUID(0, 0) : topicId)) {
			throw AtlasException.rule("A trading topic named \"" + name + "\" already exists.");
		}
		GoalLink link = links.resolve(owner, request.goalId(), request.nodeId(), current);
		TradingTopicStatus status = request.status() == null ? TradingTopicStatus.TO_LEARN : request.status();
		return new TradingTopic.Values(name, request.area(), status, request.selfAssessedLevel(), link,
				Inputs.text(request.notes()));
	}

	private static Specification<TradingTopic> specification(OwnerId owner, TopicFilter filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (filter.statuses() != null && !filter.statuses().isEmpty()) {
				predicates.add(root.get("status").in(filter.statuses()));
			}
			if (filter.areas() != null && !filter.areas().isEmpty()) {
				predicates.add(root.get("area").in(filter.areas()));
			}
			if (filter.goalId() != null) {
				predicates.add(cb.equal(root.get("goalId"), filter.goalId()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
