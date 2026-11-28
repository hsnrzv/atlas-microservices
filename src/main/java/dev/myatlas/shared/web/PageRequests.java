package dev.myatlas.shared.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Builds a {@link Pageable} from {@code page}, {@code size} and {@code sort} (API-CONTRACT §6): 0-based page,
 * default size 20, max 100, sort fields from an allow-list. Spring splits {@code sort=targetDate,asc} into list
 * items, so a {@code asc}/{@code desc} item applies to the field before it.
 */
public final class PageRequests {

	public static final int DEFAULT_SIZE = 20;

	public static final int MAX_SIZE = 100;

	private PageRequests() {
	}

	/**
	 * @param allowed API sort field → entity property
	 * @param fallback sort used when the request has none; always followed by {@code id} for a stable order
	 */
	public static Pageable of(Integer page, Integer size, List<String> sort, Map<String, String> allowed,
			Sort fallback) {
		List<FieldViolation> errors = new ArrayList<>();
		int number = page == null ? 0 : page;
		int pageSize = size == null ? DEFAULT_SIZE : size;
		if (number < 0) {
			errors.add(FieldViolation.of("page", "Min", "must be greater than or equal to 0"));
		}
		if (pageSize < 1 || pageSize > MAX_SIZE) {
			errors.add(FieldViolation.of("size", "Range", "must be between 1 and " + MAX_SIZE));
		}
		List<Sort.Order> orders = new ArrayList<>();
		if (sort != null) {
			for (String raw : sort) {
				for (String token : raw.split(",")) {
					String item = token.trim();
					if (item.isEmpty()) {
						continue;
					}
					if (item.equalsIgnoreCase("asc") || item.equalsIgnoreCase("desc")) {
						if (orders.isEmpty()) {
							errors.add(FieldViolation.of("sort", "InvalidFormat", "direction without a field"));
						}
						else {
							Sort.Order last = orders.removeLast();
							orders.add(last.with(Sort.Direction.fromString(item)));
						}
					}
					else if (allowed.containsKey(item)) {
						orders.add(Sort.Order.asc(allowed.get(item)));
					}
					else {
						errors.add(FieldViolation.of("sort", "InvalidEnum",
								"must be one of " + String.join(", ", allowed.keySet())));
					}
				}
			}
		}
		if (!errors.isEmpty()) {
			throw AtlasException.validation(errors);
		}
		Sort result = orders.isEmpty() ? fallback : Sort.by(orders);
		return PageRequest.of(number, pageSize, result.and(Sort.by("id")));
	}

}
