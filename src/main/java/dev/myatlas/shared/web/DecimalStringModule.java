package dev.myatlas.shared.web;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Decimals (money amounts, weights, measurements) travel as JSON strings in plain notation, e.g.
 * {@code "1250.00"}; JSON numbers are rejected (API-CONTRACT §5). Boot registers this module on its mapper.
 */
@Component
public class DecimalStringModule extends SimpleModule {

	public DecimalStringModule() {
		super("atlas-decimal-strings");
		addSerializer(BigDecimal.class, new Serializer());
		addDeserializer(BigDecimal.class, new Deserializer());
	}

	static final class Serializer extends ValueSerializer<BigDecimal> {

		@Override
		public void serialize(BigDecimal value, JsonGenerator gen, SerializationContext ctxt) {
			gen.writeString(value.toPlainString());
		}

	}

	static final class Deserializer extends ValueDeserializer<BigDecimal> {

		@Override
		public BigDecimal deserialize(JsonParser p, DeserializationContext ctxt) {
			if (p.currentToken() != JsonToken.VALUE_STRING) {
				return (BigDecimal) ctxt.handleUnexpectedToken(BigDecimal.class, p);
			}
			String text = p.getString().trim();
			try {
				if (text.isEmpty() || text.indexOf('e') >= 0 || text.indexOf('E') >= 0) {
					throw new NumberFormatException();
				}
				return new BigDecimal(text);
			}
			catch (NumberFormatException ex) {
				return (BigDecimal) ctxt.handleWeirdStringValue(BigDecimal.class, text, "not a plain decimal");
			}
		}

	}

}
