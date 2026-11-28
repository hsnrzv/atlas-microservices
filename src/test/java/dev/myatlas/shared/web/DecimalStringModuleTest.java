package dev.myatlas.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

class DecimalStringModuleTest {

	private final JsonMapper mapper = JsonMapper.builder().addModule(new DecimalStringModule()).build();

	record Amount(BigDecimal value) {
	}

	@Test
	void writesPlainStrings() {
		assertThat(mapper.writeValueAsString(new Amount(new BigDecimal("1E+3")))).isEqualTo("{\"value\":\"1000\"}");
		assertThat(mapper.writeValueAsString(new Amount(new BigDecimal("1250.00"))))
			.isEqualTo("{\"value\":\"1250.00\"}");
	}

	@Test
	void readsStringsOnly() {
		assertThat(mapper.readValue("{\"value\":\" 72.5 \"}", Amount.class).value()).isEqualByComparingTo("72.5");
		assertThat(mapper.readValue("{\"value\":null}", Amount.class).value()).isNull();
		assertThatThrownBy(() -> mapper.readValue("{\"value\":72.5}", Amount.class))
			.isInstanceOf(MismatchedInputException.class);
		assertThatThrownBy(() -> mapper.readValue("{\"value\":\"abc\"}", Amount.class))
			.isInstanceOf(InvalidFormatException.class);
		assertThatThrownBy(() -> mapper.readValue("{\"value\":\"\"}", Amount.class))
			.isInstanceOf(InvalidFormatException.class);
	}

}
