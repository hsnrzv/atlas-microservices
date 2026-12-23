package dev.myatlas.freelance.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.finance.FinanceQueries;
import dev.myatlas.freelance.application.FreelanceSummaryCalculator.Project;
import dev.myatlas.freelance.application.FreelanceSummaryCalculator.Target;
import dev.myatlas.freelance.domain.FreelanceProfileRepository;
import dev.myatlas.freelance.domain.FreelanceProjectRepository;
import dev.myatlas.freelance.domain.FreelanceTimeEntryRepository;
import dev.myatlas.freelance.domain.FreelanceTimeEntryRepository.ProjectTime;
import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;

/** {@code GET /freelance/summary} (BE-8.36). */
@Service
@Transactional(readOnly = true)
public class FreelanceSummaryService {

	private final FreelanceProfileRepository profiles;

	private final FreelanceProjectRepository projects;

	private final FreelanceTimeEntryRepository entries;

	private final FinanceQueries finance;

	private final Clock clock;

	FreelanceSummaryService(FreelanceProfileRepository profiles, FreelanceProjectRepository projects,
			FreelanceTimeEntryRepository entries, FinanceQueries finance, Clock clock) {
		this.profiles = profiles;
		this.projects = projects;
		this.entries = entries;
		this.finance = finance;
		this.clock = clock;
	}

	/** The period defaults to the current calendar month. */
	public FreelanceSummary summary(OwnerId owner, LocalDate from, LocalDate to) {
		YearMonth month = YearMonth.now(clock);
		LocalDate start = from == null ? month.atDay(1) : from;
		LocalDate end = to == null ? month.atEndOfMonth() : to;
		if (start.isAfter(end)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
		Target target = profiles.findByOwnerId(owner.value())
			.map(profile -> new Target(profile.getTargetMonthlyIncome(), profile.getTargetDate(),
					profile.getDesiredProjectCount(), profile.getGoalLink().goalId()))
			.orElse(Target.NONE);
		List<Project> all = projects.findByOwnerId(owner.value())
			.stream()
			.map(project -> new Project(project.getId(), project.getName(), project.getStage(),
					project.getGoalLink().goalId(), project.getIncomeImpactIds()))
			.toList();
		Map<UUID, Long> minutes = entries.totalsBetween(owner.value(), start, end)
			.stream()
			.collect(Collectors.toMap(ProjectTime::getProjectId, ProjectTime::getMinutes));
		return FreelanceSummaryCalculator.summarise(start, end, target, all, minutes, finance.goalImpacts(owner));
	}

}
