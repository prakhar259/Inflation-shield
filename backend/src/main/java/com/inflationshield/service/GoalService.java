package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.Goal;
import com.inflationshield.domain.Investor;
import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.GoalDtos.GoalAllocationResponse;
import com.inflationshield.dto.GoalDtos.GoalRequest;
import com.inflationshield.dto.GoalDtos.GoalResponse;
import com.inflationshield.repository.GoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** The logged-in investor's goals and the mix each implies. */
@Service
public class GoalService {

    private final GoalRepository goals;
    private final CurrentUserService currentUser;
    private final RiskProfiler riskProfiler;
    private final PortfolioService portfolioService;
    private final Clock clock;

    public GoalService(GoalRepository goals, CurrentUserService currentUser, RiskProfiler riskProfiler,
                       PortfolioService portfolioService, Clock clock) {
        this.goals = goals;
        this.currentUser = currentUser;
        this.riskProfiler = riskProfiler;
        this.portfolioService = portfolioService;
        this.clock = clock;
    }

    /** Goals ordered by target date; the one driving the portfolio mix is flagged primary. */
    @Transactional(readOnly = true)
    public List<GoalResponse> list() {
        Investor investor = currentUser.currentInvestor();
        LocalDate today = LocalDate.now(clock);
        Long primaryId = portfolioService.primaryGoal(investor, today).map(Goal::getId).orElse(null);
        return goals.findByInvestorIdOrderByTargetDateAsc(investor.getId()).stream()
                .map(g -> toDto(g, today, Objects.equals(g.getId(), primaryId)))
                .toList();
    }

    @Transactional
    public GoalResponse create(GoalRequest request) {
        Investor investor = currentUser.currentInvestor();
        Goal goal = goals.save(new Goal(investor, request.name().trim(), request.targetAmount(), request.targetDate()));
        LocalDate today = LocalDate.now(clock);
        Long primaryId = portfolioService.primaryGoal(investor, today).map(Goal::getId).orElse(null);
        return toDto(goal, today, Objects.equals(goal.getId(), primaryId));
    }

    @Transactional
    public void delete(Long goalId) {
        goals.delete(ownGoal(goalId));
    }

    /** Age mix, goal mix and final mix for one goal, and which of the two decided the final mix. */
    @Transactional(readOnly = true)
    public GoalAllocationResponse allocation(Long goalId) {
        Goal goal = ownGoal(goalId);
        LocalDate today = LocalDate.now(clock);
        int age = goal.getInvestor().ageOn(today);
        Allocation ageMix = riskProfiler.ageMix(age);
        Allocation goalMix = riskProfiler.goalMix(goal.yearsRemaining(today));
        Allocation finalMix = Allocation.saferOf(ageMix, goalMix);
        String decidedBy = finalMix == ageMix ? "AGE" : "GOAL";
        return new GoalAllocationResponse(goal.getId(), goal.getName(), age, goal.yearsRemaining(today),
                AllocationDto.of(ageMix), AllocationDto.of(goalMix), AllocationDto.of(finalMix), decidedBy,
                portfolioService.returns(finalMix));
    }

    private Goal ownGoal(Long goalId) {
        Investor investor = currentUser.currentInvestor();
        Goal goal = goals.findById(goalId).orElseThrow(() -> new NotFoundException("Goal " + goalId + " not found"));
        if (!goal.getInvestor().getId().equals(investor.getId())) {
            throw new NotFoundException("Goal " + goalId + " not found");
        }
        return goal;
    }

    private static GoalResponse toDto(Goal g, LocalDate today, boolean primary) {
        return new GoalResponse(g.getId(), g.getName(), g.getTargetAmount(), g.getTargetDate(),
                g.yearsRemaining(today), primary);
    }
}
