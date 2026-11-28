package dev.myatlas.shared.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import dev.myatlas.shared.measurement.Measurement;
import dev.myatlas.shared.measurement.MeasurementUnit;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class RangeValidatorTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	record Weight(@Range(min = "0", minInclusive = false, max = "1", maxScale = 3) BigDecimal value) {
	}

	record Height(@Range(min = "0", max = "10", maxInclusive = false) BigDecimal value) {
	}

	@ParameterizedTest
	@CsvSource({ "0.001,true", "1,true", "1.000,true", "0,false", "1.001,false", "0.0005,false", "-1,false" })
	void exclusiveMinimumAndScale(String value, boolean valid) {
		assertThat(validator.validate(new Weight(new BigDecimal(value))).isEmpty()).isEqualTo(valid);
	}

	@Test
	void inclusiveMinimumExclusiveMaximumAndNull() {
		assertThat(validator.validate(new Height(BigDecimal.ZERO))).isEmpty();
		assertThat(validator.validate(new Height(BigDecimal.TEN))).hasSize(1);
		assertThat(validator.validate(new Height(null))).isEmpty();
	}

	@Test
	void measurementDimension() {
		Measurement kg = Measurement.of("72.5", MeasurementUnit.KG);
		assertThat(kg.hasDimension(MeasurementUnit.Dimension.MASS)).isTrue();
		assertThat(kg.hasDimension(MeasurementUnit.Dimension.LENGTH)).isFalse();
		assertThat(new Measurement(BigDecimal.ONE, null).hasDimension(MeasurementUnit.Dimension.MASS)).isFalse();
	}

}
