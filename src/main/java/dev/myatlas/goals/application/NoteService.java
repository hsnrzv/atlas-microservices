package dev.myatlas.goals.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.domain.Goal;
import dev.myatlas.goals.domain.GoalNodeRepository;
import dev.myatlas.goals.domain.Note;
import dev.myatlas.goals.domain.NoteFormat;
import dev.myatlas.goals.domain.NoteRepository;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Notes on goals and nodes (API-CONTRACT §9.7a, FQ-9). Notes have their own versions; the goal's does not change. */
@Service
@Transactional
public class NoteService {

	static final Map<String, String> SORT_FIELDS = Map.of("createdAt", "createdAt", "updatedAt", "updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("createdAt"));

	private final NoteRepository notes;

	private final GoalNodeRepository nodes;

	private final GoalStateLoader loader;

	private final Clock clock;

	NoteService(NoteRepository notes, GoalNodeRepository nodes, GoalStateLoader loader, Clock clock) {
		this.notes = notes;
		this.nodes = nodes;
		this.loader = loader;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<NoteView> list(OwnerId owner, UUID goalId, UUID nodeId, Integer page, Integer size,
			List<String> sort) {
		Goal goal = loader.goal(owner, goalId);
		Pageable pageable = PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
		var result = nodeId == null ? notes.findByGoalId(goal.getId(), pageable)
				: notes.findByGoalIdAndNodeId(goal.getId(), nodeId, pageable);
		return PageResponse.of(result, NoteView::of);
	}

	@Transactional(readOnly = true)
	public NoteView get(OwnerId owner, UUID goalId, UUID noteId) {
		loader.goal(owner, goalId);
		return NoteView.of(note(goalId, noteId));
	}

	public NoteView create(OwnerId owner, UUID goalId, NoteCreateRequest request) {
		loader.goal(owner, goalId);
		if (request.nodeId() != null && !nodes.existsByIdAndGoalId(request.nodeId(), goalId)) {
			throw AtlasException.notFound("Node");
		}
		NoteFormat format = request.format() == null ? NoteFormat.PLAIN : request.format();
		Note note = notes.saveAndFlush(new Note(goalId, request.nodeId(), request.body(), format, clock.instant()));
		return NoteView.of(note);
	}

	public NoteView patch(OwnerId owner, UUID goalId, UUID noteId, String ifMatch, NotePatch patch) {
		loader.goal(owner, goalId);
		Note note = note(goalId, noteId);
		ETags.requireMatch(ifMatch, note.getVersion());
		List<FieldViolation> errors = new ArrayList<>();
		if (patch.has("body") && patch.getBody() == null) {
			errors.add(FieldViolation.of("body", "NotNull", "must not be null"));
		}
		if (patch.has("format") && patch.getFormat() == null) {
			errors.add(FieldViolation.of("format", "NotNull", "must not be null"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		if (patch.isEmpty()) {
			return NoteView.of(note);
		}
		Instant now = clock.instant();
		note.edit(patch.has("body") ? patch.getBody() : note.getBody(),
				patch.has("format") ? patch.getFormat() : note.getFormat(), now);
		notes.flush();
		return NoteView.of(note);
	}

	public void delete(OwnerId owner, UUID goalId, UUID noteId, String ifMatch) {
		loader.goal(owner, goalId);
		Note note = note(goalId, noteId);
		ETags.requireMatch(ifMatch, note.getVersion());
		notes.delete(note);
	}

	private Note note(UUID goalId, UUID noteId) {
		return notes.findByIdAndGoalId(noteId, goalId).orElseThrow(() -> AtlasException.notFound("Note"));
	}

}
