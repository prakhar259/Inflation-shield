package com.inflationshield.controller;

import com.inflationshield.dto.PortfolioDtos.PortfolioResponse;
import com.inflationshield.dto.WorkRequestDtos.ClientSummary;
import com.inflationshield.dto.WorkRequestDtos.RebalancePreview;
import com.inflationshield.service.AdvisorService;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/advisor")
@PreAuthorize("hasRole('ADVISOR')")
public class AdvisorController {

    private final AdvisorService advisorService;

    public AdvisorController(AdvisorService advisorService) {
        this.advisorService = advisorService;
    }

    @GetMapping("/clients")
    public List<ClientSummary> clients() {
        return advisorService.clients();
    }

    @GetMapping("/clients/{investorId}/portfolio")
    public PortfolioResponse clientPortfolio(@PathVariable Long investorId) {
        return advisorService.clientPortfolio(investorId);
    }

    @GetMapping("/clients/{investorId}/rebalance-preview")
    public RebalancePreview preview(@PathVariable Long investorId,
                                    @RequestParam(required = false)
                                    @DecimalMin(value = "0.00", message = "Contribution cannot be negative")
                                    BigDecimal contribution) {
        return advisorService.preview(investorId, contribution);
    }
}
