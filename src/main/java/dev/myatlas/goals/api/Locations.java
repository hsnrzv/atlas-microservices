package dev.myatlas.goals.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import dev.myatlas.shared.web.ETags;

/** {@code 201 Created} with {@code Location} and {@code ETag}, or {@code 200} for a resource that existed. */
final class Locations {

	private Locations() {
	}

	static <T> ResponseEntity<T> created(UUID id, long version, T body) {
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(id).toUri();
		return ResponseEntity.created(location).header(HttpHeaders.ETAG, ETags.of(version)).body(body);
	}

	/** For resources without a version: {@code 201} with {@code Location}, or {@code 200} if it existed. */
	static <T> ResponseEntity<T> createdOrExisting(boolean created, UUID id, T body) {
		if (!created) {
			return ResponseEntity.ok(body);
		}
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(id).toUri();
		return ResponseEntity.created(location).body(body);
	}

	static <T> ResponseEntity<T> createdOrExisting(boolean created, UUID id, long version, T body) {
		return created ? created(id, version, body) : ok(version, body);
	}

	static <T> ResponseEntity<T> ok(long version, T body) {
		return ResponseEntity.status(HttpStatus.OK).header(HttpHeaders.ETAG, ETags.of(version)).body(body);
	}

}
