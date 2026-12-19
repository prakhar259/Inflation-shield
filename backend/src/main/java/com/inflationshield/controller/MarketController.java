package com.inflationshield.controller;

import com.inflationshield.dto.MarketDtos.NavUpdateRequest;
import com.inflationshield.dto.MarketDtos.PricesResponse;
import com.inflationshield.dto.MarketDtos.QuoteDto;
import com.inflationshield.service.MarketService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/market")
public class MarketController {

    private final MarketService marketService;

    public MarketController(MarketService marketService) {
        this.marketService = marketService;
    }

    @GetMapping("/prices")
    @PreAuthorize("isAuthenticated()")
    public PricesResponse prices() {
        return marketService.prices();
    }

    @PutMapping("/nav/{scheme}")
    @PreAuthorize("hasRole('FUND_MANAGER')")
    public QuoteDto updateNav(@PathVariable String scheme, @Valid @RequestBody NavUpdateRequest body) {
        return marketService.updateNav(scheme, body.nav());
    }

    @PostMapping("/refresh")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public PricesResponse refresh() {
        marketService.refreshAndSync();
        return marketService.prices();
    }
}
