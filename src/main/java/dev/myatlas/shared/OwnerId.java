package dev.myatlas.shared;

import java.util.Objects;
import java.util.UUID;

/** The internal owner of all data (`profile_app_user.id`); never taken from a request body or path. */
public record OwnerId(UUID value) {

	public OwnerId {
		Objects.requireNonNull(value, "value");
	}

	public static OwnerId of(UUID value) {
		return new OwnerId(value);
	}

	@Override
	public String toString() {
		return value.toString();
	}

}
