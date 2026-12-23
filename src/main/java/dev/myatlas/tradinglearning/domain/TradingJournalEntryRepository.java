package dev.myatlas.tradinglearning.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradingJournalEntryRepository
		extends JpaRepository<TradingJournalEntry, UUID>, JpaSpecificationExecutor<TradingJournalEntry> {

	Optional<TradingJournalEntry> findByIdAndOwnerId(UUID id, UUID ownerId);

	/** The study minutes of the owner's journal entries per topic, for the given topics. */
	@Query("""
			select e.topicId as topicId, sum(e.studyMinutes) as minutes
			from TradingJournalEntry e
			where e.ownerId = :ownerId and e.topicId in :topicIds and e.studyMinutes is not null
			group by e.topicId""")
	List<TopicMinutes> studyMinutesByTopic(@Param("ownerId") UUID ownerId,
			@Param("topicIds") Collection<UUID> topicIds);

	/** Study minutes of one topic. */
	interface TopicMinutes {

		UUID getTopicId();

		Long getMinutes();

	}

}
