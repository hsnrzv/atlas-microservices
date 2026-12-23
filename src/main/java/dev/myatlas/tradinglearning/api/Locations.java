package dev.myatlas.tradinglearning.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import dev.myatlas.shared.web.ETags;

/** {@code 201 Created} with {@code Location} and {@code ETag}, or {@code 200} with {@code ETag}. */
final class Locations {

	private Locations() {
	}

	static <T> ResponseEntity<T> created(UUID id, long version, T body) {
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(id).toUri();
		return ResponseEntity.created(location).header(HttpHeaders.ETAG, ETags.of(version)).body(body);
	}

	static <T> ResponseEntity<T> ok(long version, T body) {
		return ResponseEntity.status(HttpStatus.OK).header(HttpHeaders.ETAG, ETags.of(version)).body(body);
	}

}
