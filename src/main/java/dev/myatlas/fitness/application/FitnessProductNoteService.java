package dev.myatlas.fitness.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.fitness.domain.FitnessProductNote;
import dev.myatlas.fitness.domain.FitnessProductNoteRepository;
import dev.myatlas.fitness.domain.FitnessProductStatus;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageRequests;
import dev.myatlas.shared.web.PageResponse;

/** Product notes (BE-8.25): supplements, equipment and nutrition; the cost never reaches finance (O-4). */
@Service
@Transactional
public class FitnessProductNoteService {

	static final Map<String, String> SORT_FIELDS = Map.of("name", "name", "createdAt", "createdAt", "updatedAt",
			"updatedAt");

	private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("name").ignoreCase());

	private final FitnessProductNoteRepository products;

	private final Clock clock;

	FitnessProductNoteService(FitnessProductNoteRepository products, Clock clock) {
		this.products = products;
		this.clock = clock;
	}

	public FitnessProductNoteView create(OwnerId owner, FitnessProductNoteRequest request) {
		FitnessProductNote product = new FitnessProductNote(owner.value(), values(request), clock.instant());
		products.saveAndFlush(product);
		return FitnessProductNoteView.of(product);
	}

	@Transactional(readOnly = true)
	public PageResponse<FitnessProductNoteView> list(OwnerId owner, List<FitnessProductStatus> statuses, Integer page,
			Integer size, List<String> sort) {
		return PageResponse.of(products.findAll(specification(owner, statuses),
				PageRequests.of(page, size, sort, SORT_FIELDS, DEFAULT_SORT)), FitnessProductNoteView::of);
	}

	@Transactional(readOnly = true)
	public FitnessProductNoteView get(OwnerId owner, UUID productId) {
		return FitnessProductNoteView.of(load(owner, productId));
	}

	/** {@code PUT} ({@code If-Match} required). */
	public FitnessProductNoteView replace(OwnerId owner, UUID productId, String ifMatch,
			FitnessProductNoteRequest request) {
		FitnessProductNote product = load(owner, productId);
		ETags.requireMatch(ifMatch, product.getVersion());
		product.edit(values(request), clock.instant());
		products.flush();
		return FitnessProductNoteView.of(product);
	}

	/** {@code DELETE} ({@code If-Match} required). */
	public void delete(OwnerId owner, UUID productId, String ifMatch) {
		FitnessProductNote product = load(owner, productId);
		ETags.requireMatch(ifMatch, product.getVersion());
		products.delete(product);
		products.flush();
	}

	private FitnessProductNote load(OwnerId owner, UUID productId) {
		return products.findByIdAndOwnerId(productId, owner.value())
			.orElseThrow(() -> AtlasException.notFound("Product note"));
	}

	private static FitnessProductNote.Values values(FitnessProductNoteRequest request) {
		List<FieldViolation> errors = new ArrayList<>();
		if (request.cost() != null) {
			errors.addAll(request.cost().inputViolations("cost"));
			if (request.costFrequency() == null) {
				errors.add(FieldViolation.of("costFrequency", "NotNull", "must not be null when a cost is given"));
			}
		}
		else if (request.costFrequency() != null) {
			errors.add(FieldViolation.of("costFrequency", "Null", "must be null without a cost"));
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		FitnessProductStatus status = request.status() == null ? FitnessProductStatus.USING : request.status();
		return new FitnessProductNote.Values(request.name().strip(), request.kind(), status,
				request.cost() == null ? null : request.cost().toMoney(), request.costFrequency(),
				Inputs.text(request.note()));
	}

	private static Specification<FitnessProductNote> specification(OwnerId owner,
			List<FitnessProductStatus> statuses) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("ownerId"), owner.value()));
			if (statuses != null && !statuses.isEmpty()) {
				predicates.add(root.get("status").in(statuses));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

}
