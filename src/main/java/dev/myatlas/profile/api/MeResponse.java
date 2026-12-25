package dev.myatlas.profile.api;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/**
 * The signed-in user (bff-session.md §3.2).
 *
 * @param displayName the provider's {@code name} claim, at most 200 characters; {@code null} when the token has none
 */
@Schema(name = "Me")
record MeResponse(@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, maxLength = 200) String displayName) {
}
