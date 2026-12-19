package com.inflationshield.controller;

import com.inflationshield.dto.AdminDtos.AccountDto;
import com.inflationshield.dto.AdminDtos.CreateAccountRequest;
import com.inflationshield.dto.AdminDtos.CreateEnterpriseRequest;
import com.inflationshield.dto.AdminDtos.CreateNetworkRequest;
import com.inflationshield.dto.AdminDtos.CreateOrganizationRequest;
import com.inflationshield.dto.AdminDtos.EnabledRequest;
import com.inflationshield.dto.AdminDtos.EnterpriseDto;
import com.inflationshield.dto.AdminDtos.NetworkDto;
import com.inflationshield.dto.AdminDtos.OrganizationDto;
import com.inflationshield.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','ENTERPRISE_ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/networks")
    public List<NetworkDto> networks() {
        return adminService.networks();
    }

    @PostMapping("/networks")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<NetworkDto> createNetwork(@Valid @RequestBody CreateNetworkRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createNetwork(body.name()));
    }

    @GetMapping("/enterprises")
    public List<EnterpriseDto> enterprises() {
        return adminService.enterprises();
    }

    @PostMapping("/enterprises")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<EnterpriseDto> createEnterprise(@Valid @RequestBody CreateEnterpriseRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createEnterprise(body));
    }

    @GetMapping("/organizations")
    public List<OrganizationDto> organizations() {
        return adminService.organizations();
    }

    @PostMapping("/organizations")
    public ResponseEntity<OrganizationDto> createOrganization(@Valid @RequestBody CreateOrganizationRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createOrganization(body));
    }

    @GetMapping("/accounts")
    public List<AccountDto> accounts() {
        return adminService.accounts();
    }

    @PostMapping("/accounts")
    public ResponseEntity<AccountDto> createAccount(@Valid @RequestBody CreateAccountRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createAccount(body));
    }

    @PutMapping("/accounts/{id}/enabled")
    public AccountDto setEnabled(@PathVariable Long id, @Valid @RequestBody EnabledRequest body) {
        return adminService.setEnabled(id, body.enabled());
    }
}
