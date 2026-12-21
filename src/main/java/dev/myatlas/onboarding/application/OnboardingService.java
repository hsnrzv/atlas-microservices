package dev.myatlas.onboarding.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.PropertyBindingException;
import tools.jackson.databind.json.JsonMapper;

import dev.myatlas.finance.FinanceOnboarding;
import dev.myatlas.finance.FinancialBaselineRequest;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.ikigai.LifeDimensions;
import dev.myatlas.onboarding.domain.OnboardingProgress;
import dev.myatlas.onboarding.domain.OnboardingProgressRepository;
import dev.myatlas.onboarding.domain.OnboardingStatus;
import dev.myatlas.onboarding.domain.OnboardingStepState;
import dev.myatlas.onboarding.domain.OnboardingStepStateRepository;
import dev.myatlas.onboarding.domain.StepKey;
import dev.myatlas.onboarding.domain.StepStatus;
import dev.myatlas.profile.BaselineReason;
import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;
import dev.myatlas.profile.ProfileOnboarding;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;

/**
 * The setup wizard (BE-3.12). A {@code COMPLETED} step applies its payload through the owning module; a
 * {@code null} payload confirms the current data, and {@code SKIPPED} leaves it unchanged (API-CONTRACT §9.3).
 */
@Service
@Transactional
public class OnboardingService {

	private final OnboardingProgressRepository progress;

	private final OnboardingStepStateRepository steps;

	private final ProfileOnboarding profile;

	private final LifeDimensions lifeDimensions;

	private final FinanceOnboarding finance;

	private final JsonMapper jsonMapper;

	private final Validator validator;

	private final Clock clock;

	OnboardingService(OnboardingProgressRepository progress, OnboardingStepStateRepository steps,
			ProfileOnboarding profile, LifeDimensions lifeDimensions, FinanceOnboarding finance, JsonMapper jsonMapper,
			Validator validator, Clock clock) {
		this.progress = progress;
		this.steps = steps;
		this.profile = profile;
		this.lifeDimensions = lifeDimensions;
		this.finance = finance;
		this.jsonMapper = jsonMapper;
		this.validator = validator;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public OnboardingView get(OwnerId owner) {
		return view(owner);
	}

	public OnboardingView saveStep(OwnerId owner, String stepKey, StepOutcome outcome, JsonNode payload) {
		StepKey step = StepKey.fromKey(stepKey).orElseThrow(() -> AtlasException.notFound("onboarding step"));
		if (outcome == StepOutcome.COMPLETED) {
			apply(owner, step, payload == null || payload.isNull() ? null : payload);
		}
		Instant now = clock.instant();
		OnboardingProgress state = progressOf(owner, now);
		StepStatus status = outcome == StepOutcome.COMPLETED ? StepStatus.COMPLETED : StepStatus.SKIPPED;
		steps.findById(new OnboardingStepState.Key(owner.value(), step.key()))
			.ifPresentOrElse(saved -> saved.record(status, now),
					() -> steps.save(new OnboardingStepState(owner.value(), step, status, now)));
		state.stepSaved(now);
		return view(owner);
	}

	/** Marks the wizard complete; open steps count as skipped. Repeating it changes nothing. */
	public OnboardingView complete(OwnerId owner) {
		Instant now = clock.instant();
		OnboardingProgress state = progressOf(owner, now);
		if (state.complete(now)) {
			Map<String, OnboardingStepState> saved = savedSteps(owner);
			for (StepKey step : StepKey.values()) {
				if (!saved.containsKey(step.key())) {
					steps.save(new OnboardingStepState(owner.value(), step, StepStatus.SKIPPED, now));
				}
				else if (saved.get(step.key()).getStatus() == StepStatus.NOT_STARTED) {
					saved.get(step.key()).record(StepStatus.SKIPPED, now);
				}
			}
			profile.captureBaseline(owner, BaselineReason.ONBOARDING_COMPLETED);
		}
		return view(owner);
	}

	/** Reopens the wizard from Settings; saved steps keep their status. */
	public OnboardingView reopen(OwnerId owner) {
		Instant now = clock.instant();
		progressOf(owner, now).reopen(now);
		return view(owner);
	}

	private void apply(OwnerId owner, StepKey step, JsonNode payload) {
		switch (step) {
			case AREAS -> {
				if (payload != null) {
					AreasPayload areas = convert(payload, AreasPayload.class);
					Set<IkigaiAreaKey> keys = areas.areaKeys().isEmpty() ? EnumSet.noneOf(IkigaiAreaKey.class)
							: EnumSet.copyOf(areas.areaKeys());
					lifeDimensions.setFocused(owner, keys);
				}
			}
			case PREFERENCES -> {
				if (payload != null) {
					profile.replacePreferences(owner, convert(payload, Preferences.class));
				}
			}
			case PERSONAL_CONTEXT -> {
				if (payload != null) {
					profile.replacePersonalContext(owner, convert(payload, PersonalContext.class));
				}
			}
			case FINANCIAL_BASELINE -> {
				if (payload != null) {
					FinancialBaselineRequest baseline = convert(payload, FinancialBaselineRequest.class);
					try {
						finance.replaceBaseline(owner, baseline);
					}
					catch (AtlasException ex) {
						// Field paths are relative to the step payload, as for Bean Validation errors.
						throw ex.errors().isEmpty() ? ex
								: new AtlasException(ex.code(), ex.getMessage(),
										ex.errors().stream().map(error -> error.prefixed("payload")).toList(),
										ex.etag());
					}
				}
			}
		}
	}

	private <T> T convert(JsonNode payload, Class<T> type) {
		T value;
		try {
			value = jsonMapper.treeToValue(payload, type);
		}
		catch (JacksonException ex) {
			throw AtlasException.validation(List.of(payloadError(ex)));
		}
		Set<ConstraintViolation<T>> violations = validator.validate(value);
		if (!violations.isEmpty()) {
			throw AtlasException.validation(violations.stream()
				.map(v -> FieldViolation.of(fieldPath(v.getPropertyPath().toString()),
						v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(), v.getMessage()))
				.sorted((a, b) -> a.field().compareTo(b.field()))
				.toList());
		}
		return value;
	}

	private static String fieldPath(String propertyPath) {
		String path = propertyPath.replaceAll("\\.<[^>]+>", "");
		return path.isEmpty() ? "payload" : "payload." + path;
	}

	private static FieldViolation payloadError(JacksonException ex) {
		StringBuilder path = new StringBuilder("payload");
		for (JacksonException.Reference reference : ex.getPath()) {
			if (reference.getPropertyName() != null) {
				path.append('.').append(reference.getPropertyName());
			}
			else if (reference.getIndex() >= 0) {
				path.append('[').append(reference.getIndex()).append(']');
			}
		}
		if (ex instanceof PropertyBindingException) {
			return FieldViolation.of(path.toString(), "Unknown", "is not a known property");
		}
		if (ex instanceof InvalidFormatException invalid && invalid.getTargetType() != null
				&& invalid.getTargetType().isEnum()) {
			return FieldViolation.of(path.toString(), "InvalidEnum", "must be one of "
					+ List.of(invalid.getTargetType().getEnumConstants()));
		}
		return FieldViolation.of(path.toString(), "InvalidFormat", "has an invalid format");
	}

	private OnboardingProgress progressOf(OwnerId owner, Instant now) {
		return progress.findById(owner.value())
			.orElseGet(() -> progress.saveAndFlush(new OnboardingProgress(owner.value(), now)));
	}

	private Map<String, OnboardingStepState> savedSteps(OwnerId owner) {
		return steps.findByOwnerId(owner.value())
			.stream()
			.collect(Collectors.toMap(OnboardingStepState::getStepKey, Function.identity()));
	}

	private OnboardingView view(OwnerId owner) {
		var state = progress.findById(owner.value());
		Map<String, OnboardingStepState> saved = savedSteps(owner);
		List<OnboardingView.Step> list = new ArrayList<>();
		for (StepKey step : StepKey.values()) {
			OnboardingStepState stepState = saved.get(step.key());
			list.add(new OnboardingView.Step(step.key(),
					stepState == null ? StepStatus.NOT_STARTED : stepState.getStatus()));
		}
		return new OnboardingView(state.map(OnboardingProgress::getStatus).orElse(OnboardingStatus.NOT_STARTED), list,
				state.map(OnboardingProgress::getCompletedAt).orElse(null));
	}

}
