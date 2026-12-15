package com.inflationshield.account;

import com.inflationshield.domain.Investor;
import com.inflationshield.ecosystem.Enterprise;
import com.inflationshield.ecosystem.Network;
import com.inflationshield.ecosystem.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * A login. System admins sit above the hierarchy, enterprise admins belong to an enterprise, and
 * every other role belongs to an organization whose type matches the role.
 */
@Entity
@Table(name = "user_account")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    private boolean enabled = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enterprise_id")
    private Enterprise enterprise;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investor_id", unique = true)
    private Investor investor;

    protected UserAccount() {
        // for JPA
    }

    private UserAccount(String username, String passwordHash, String fullName, Role role) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }
        this.username = username.trim().toLowerCase();
        this.passwordHash = passwordHash;
        this.fullName = fullName.trim();
        this.role = role;
    }

    public static UserAccount systemAdmin(String username, String passwordHash, String fullName) {
        return new UserAccount(username, passwordHash, fullName, Role.SYSTEM_ADMIN);
    }

    public static UserAccount enterpriseAdmin(String username, String passwordHash, String fullName,
                                              Enterprise enterprise) {
        if (enterprise == null) {
            throw new IllegalArgumentException("An enterprise admin needs an enterprise");
        }
        UserAccount account = new UserAccount(username, passwordHash, fullName, Role.ENTERPRISE_ADMIN);
        account.enterprise = enterprise;
        return account;
    }

    /**
     * Creates an account inside an organization. The role is the organization's role.
     *
     * @param investor required for (and only for) investor organizations
     */
    public static UserAccount member(String username, String passwordHash, String fullName,
                                     Organization organization, Investor investor) {
        if (organization == null) {
            throw new IllegalArgumentException("Organization is required");
        }
        Role role = organization.getSupportedRole();
        if (role == Role.INVESTOR && investor == null) {
            throw new IllegalArgumentException("Investor accounts need investor details");
        }
        if (role != Role.INVESTOR && investor != null) {
            throw new IllegalArgumentException("Only investor accounts can have investor details");
        }
        UserAccount account = new UserAccount(username, passwordHash, fullName, role);
        account.organization = organization;
        account.enterprise = organization.getEnterprise();
        account.investor = investor;
        return account;
    }

    /** The network this account works in, or null for the system admin. */
    public Network getNetwork() {
        return enterprise == null ? null : enterprise.getNetwork();
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Enterprise getEnterprise() {
        return enterprise;
    }

    public Organization getOrganization() {
        return organization;
    }

    public Investor getInvestor() {
        return investor;
    }
}
