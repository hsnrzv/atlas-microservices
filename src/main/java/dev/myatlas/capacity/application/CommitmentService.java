package dev.myatlas.capacity.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.domain.CommitmentRecurrence;
import dev.myatlas.capacity.domain.TimeCommitment;
import dev.myatlas.capacity.domain.TimeCommitmentRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Fixed time commitments (BE-6.11). */
@Service
@Transactional
public class CommitmentService {

	static final int MAX_WEEK_MINUTES = 10080;

	static final int MAX_DAY_MINUTES = 1440;

	static final Map<String, String> SORT_FIELDS = Map.of("title", "title", "effectiveFrom", "effectiveFrom",
			"createdAt", "createdAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("effectiveFrom"));

	private final TimeCommitmentRepository commitments;

	private final Clock clock;

	CommitmentService(TimeCommitmentRepository commitments, Clock clock) {
		this.commitments = commitments;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<CommitmentView> list(OwnerId owner, Integer page, Integer size, List<String> sort) {
		Pageable pageable = PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
		return PageResponse.of(commitments.findByOwnerId(owner.value(), pageable), CommitmentView::of);
	}

	@Transactional(readOnly = true)
	public CommitmentView get(OwnerId owner, UUID commitmentId) {
		return CommitmentView.of(commitment(owner, commitmentId));
	}

	public CommitmentView create(OwnerId owner, CommitmentCreateRequest request) {
		TimeCommitment.Values values = new TimeCommitment.Values(request.title(), request.recurrence(),
				request.dayOfWeek(), request.minutes(), request.effectiveFrom(), request.effectiveTo(),
				request.notes());
		validate(values);
		return CommitmentView.of(commitments.saveAndFlush(new TimeCommitment(owner.value(), values, clock.instant())));
	}

	public CommitmentView patch(OwnerId owner, UUID commitmentId, String ifMatch, CommitmentPatch patch) {
		TimeCommitment commitment = commitment(owner, commitmentId);
		ETags.requireMatch(ifMatch, commitment.getVersion());
		List<FieldViolation> errors = new ArrayList<>();
		requireValue(patch, "title", patch.getTitle(), errors);
		requireValue(patch, "recurrence", patch.getRecurrence(), errors);
		requireValue(patch, "minutes", patch.getMinutes(), errors);
		requireValue(patch, "effectiveFrom", patch.getEffectiveFrom(), errors);
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		if (patch.isEmpty()) {
			return CommitmentView.of(commitment);
		}
		TimeCommitment.Values current = commitment.values();
		TimeCommitment.Values values = new TimeCommitment.Values(
				patch.has("title") ? patch.getTitle() : current.title(),
				patch.has("recurrence") ? patch.getRecurrence() : current.recurrence(),
				patch.has("dayOfWeek") ? patch.getDayOfWeek() : current.dayOfWeek(),
				patch.has("minutes") ? patch.getMinutes() : current.minutes(),
				patch.has("effectiveFrom") ? patch.getEffectiveFrom() : current.effectiveFrom(),
				patch.has("effectiveTo") ? patch.getEffectiveTo() : current.effectiveTo(),
				patch.has("notes") ? patch.getNotes() : current.notes());
		validate(values);
		commitment.edit(values, clock.instant());
		commitments.flush();
		return CommitmentView.of(commitment);
	}

	public void delete(OwnerId owner, UUID commitmentId, String ifMatch) {
		TimeCommitment commitment = commitment(owner, commitmentId);
		ETags.requireMatch(ifMatch, commitment.getVersion());
		commitments.delete(commitment);
	}

	private static void requireValue(CommitmentPatch patch, String field, Object value, List<FieldViolation> errors) {
		if (patch.has(field) && value == null) {
			errors.add(FieldViolation.of(field, "NotNull", "must not be null"));
		}
	}

	/** The rules across fields, checked on the resulting state (the request's own bounds are bean validation). */
	private static void validate(TimeCommitment.Values values) {
		List<FieldViolation> errors = new ArrayList<>();
		boolean oneTime = values.recurrence() == CommitmentRecurrence.ONE_TIME;
		if (oneTime && values.dayOfWeek() != null) {
			errors.add(FieldViolation.of("dayOfWeek", "Null", "must be null for recurrence ONE_TIME"));
		}
		if (oneTime && values.effectiveTo() != null) {
			errors.add(FieldViolation.of("effectiveTo", "Null", "must be null for recurrence ONE_TIME"));
		}
		if ((oneTime || values.dayOfWeek() != null) && values.minutes() > MAX_DAY_MINUTES) {
			errors.add(FieldViolation.of("minutes", "Max",
					"must be less than or equal to " + MAX_DAY_MINUTES + " for a single day"));
		}
		if (values.effectiveTo() != null && values.effectiveTo().isBefore(values.effectiveFrom())) {
			errors.add(FieldViolation.of("effectiveTo", "InvalidRange", "must not be before effectiveFrom"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
	}

	private TimeCommitment commitment(OwnerId owner, UUID commitmentId) {
		return commitments.findByIdAndOwnerId(commitmentId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Commitment"));
	}

}
