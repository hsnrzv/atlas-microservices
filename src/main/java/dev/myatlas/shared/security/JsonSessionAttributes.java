package dev.myatlas.shared.security;

import java.net.URL;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.jackson.SecurityJacksonModules;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

/**
 * Session attributes as JSON (BFF-4): Jackson with Spring Security's modules, whose type information only names
 * allow-listed classes, so a database row can never instantiate arbitrary types. An attribute that cannot be read
 * (for example after an upgrade changed a type) is treated as absent: the user is signed out instead of getting a
 * {@code 500} (bff-session.md §2.4).
 */
final class JsonSessionAttributes {

	private static final Logger log = LoggerFactory.getLogger(JsonSessionAttributes.class);

	private final JsonMapper mapper;

	JsonSessionAttributes(ClassLoader classLoader) {
		// Value types missing from Spring Security's allow-list: the ID token's `iss` claim is a URL
		// (OidcIdTokenDecoderFactory), and claims built with List.of/Map.of are JDK immutable collections.
		BasicPolymorphicTypeValidator.Builder types = BasicPolymorphicTypeValidator.builder()
			.allowIfSubType(URL.class)
			.allowIfSubType("java.util.ImmutableCollections$");
		this.mapper = JsonMapper.builder().addModules(SecurityJacksonModules.getModules(classLoader, types)).build();
	}

	byte[] write(Object attribute) {
		return mapper.writeValueAsBytes(attribute);
	}

	@Nullable Object read(byte[] json) {
		try {
			return mapper.readValue(json, Object.class);
		}
		catch (JacksonException | IllegalArgumentException ex) {
			// The message may quote the stored value (an ID token), so only the type is logged.
			log.warn("A session attribute could not be read and is treated as absent ({})",
					ex.getClass().getSimpleName());
			return null;
		}
	}

}
