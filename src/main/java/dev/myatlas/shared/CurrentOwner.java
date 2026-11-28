package dev.myatlas.shared;

/**
 * The owner of the current request. Implemented by the {@code profile} module, which maps the authenticated
 * principal ({@code iss}, {@code sub}) to an {@link OwnerId} and creates the owner just in time (ADR-0005).
 */
public interface CurrentOwner {

	/** The owner of the authenticated request; fails with {@code 401} when there is none. */
	OwnerId get();

}
