package dev.myatlas.shared.web;

import java.util.HashSet;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * Base of JSON merge-patch request bodies ({@code PATCH}, RFC 7396): every setter calls {@link #mark}, so a
 * service can tell an absent property ({@code !has}) from an explicit {@code null} (clear).
 */
public abstract class MergePatch {

	@JsonIgnore
	private final Set<String> present = new HashSet<>();

	protected final void mark(String property) {
		present.add(property);
	}

	public final boolean has(String property) {
		return present.contains(property);
	}

	@JsonIgnore
	public final boolean isEmpty() {
		return present.isEmpty();
	}

}
