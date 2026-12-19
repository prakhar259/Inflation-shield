package com.inflationshield.controller;

import com.inflationshield.dto.PortfolioDtos.AmountRequest;
import com.inflationshield.dto.PortfolioDtos.ContributionResponse;
import com.inflationshield.dto.PortfolioDtos.InstallmentDto;
import com.inflationshield.dto.PortfolioDtos.MonthlyContributionRequest;
import com.inflationshield.dto.PortfolioDtos.PortfolioResponse;
import com.inflationshield.dto.PortfolioDtos.ProjectionResponse;
import com.inflationshield.service.PortfolioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('INVESTOR')")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping("/portfolio")
    public PortfolioResponse portfolio() {
        return portfolioService.currentPortfolio();
    }

    @PostMapping("/portfolio/contributions")
    public ContributionResponse contribute(@Valid @RequestBody AmountRequest body) {
        return portfolioService.contribute(body.amount());
    }

    @PutMapping("/portfolio/monthly-contribution")
    public Map<String, BigDecimal> setMonthlyContribution(@Valid @RequestBody MonthlyContributionRequest body) {
        return Map.of("monthlyContribution", portfolioService.setMonthlyContribution(body.amount()));
    }

    @GetMapping("/portfolio/lump-sum")
    public List<InstallmentDto> lumpSumPlan() {
        return portfolioService.lumpSumPlan();
    }

    @PostMapping("/portfolio/lump-sum")
    public List<InstallmentDto> investLumpSum(@Valid @RequestBody AmountRequest body) {
        return portfolioService.investLumpSum(body.amount());
    }

    @GetMapping("/projections")
    public ProjectionResponse projections(
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Years must be at least 1")
            @Max(value = 60, message = "Years must be at most 60") int years,
            @RequestParam(required = false) @DecimalMin(value = "0.00", message = "Monthly amount cannot be negative")
            BigDecimal monthly) {
        return portfolioService.projection(years, monthly);
    }
}
