package com.inflationshield.controller;

import com.inflationshield.dto.GoalDtos.GoalAllocationResponse;
import com.inflationshield.dto.GoalDtos.GoalRequest;
import com.inflationshield.dto.GoalDtos.GoalResponse;
import com.inflationshield.service.GoalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
@PreAuthorize("hasRole('INVESTOR')")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @GetMapping
    public List<GoalResponse> list() {
        return goalService.list();
    }

    @PostMapping
    public ResponseEntity<GoalResponse> create(@Valid @RequestBody GoalRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(goalService.create(body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        goalService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/allocation")
    public GoalAllocationResponse allocation(@PathVariable Long id) {
        return goalService.allocation(id);
    }
}
