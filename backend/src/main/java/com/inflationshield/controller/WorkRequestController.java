package com.inflationshield.controller;

import com.inflationshield.dto.WorkRequestDtos.ActionRequest;
import com.inflationshield.dto.WorkRequestDtos.CreateAdvisoryRequest;
import com.inflationshield.dto.WorkRequestDtos.CreateRebalanceRequest;
import com.inflationshield.dto.WorkRequestDtos.WorkRequestDto;
import com.inflationshield.service.WorkRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/work-requests")
public class WorkRequestController {

    private final WorkRequestService service;

    public WorkRequestController(WorkRequestService service) {
        this.service = service;
    }

    @GetMapping("/inbox")
    @PreAuthorize("isAuthenticated()")
    public List<WorkRequestDto> inbox() {
        return service.inbox();
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public WorkRequestDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/children")
    @PreAuthorize("isAuthenticated()")
    public List<WorkRequestDto> children(@PathVariable Long id) {
        return service.children(id);
    }

    @PostMapping("/rebalance")
    @PreAuthorize("hasRole('ADVISOR')")
    public ResponseEntity<WorkRequestDto> createRebalance(@Valid @RequestBody CreateRebalanceRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRebalance(body));
    }

    @PostMapping("/advisory")
    @PreAuthorize("hasRole('INVESTOR')")
    public ResponseEntity<WorkRequestDto> createAdvisory(@Valid @RequestBody CreateAdvisoryRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAdvisory(body));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('INVESTOR')")
    public WorkRequestDto approve(@PathVariable Long id, @Valid @RequestBody(required = false) ActionRequest body) {
        return service.approve(id, note(body));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('INVESTOR','ADVISOR','BANK_OFFICER','BROKER','FUND_MANAGER')")
    public WorkRequestDto reject(@PathVariable Long id, @Valid @RequestBody(required = false) ActionRequest body) {
        return service.reject(id, note(body));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('ADVISOR','BANK_OFFICER','BROKER','FUND_MANAGER')")
    public WorkRequestDto complete(@PathVariable Long id, @Valid @RequestBody(required = false) ActionRequest body) {
        return service.complete(id, note(body));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('INVESTOR','ADVISOR')")
    public WorkRequestDto cancel(@PathVariable Long id, @Valid @RequestBody(required = false) ActionRequest body) {
        return service.cancel(id, note(body));
    }

    private static String note(ActionRequest body) {
        return body == null ? null : body.note();
    }
}
