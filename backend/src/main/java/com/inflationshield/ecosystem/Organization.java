package com.inflationshield.ecosystem;

import com.inflationshield.account.Role;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A department of an enterprise. Every account in it has the organization's role. */
@Entity
@Table(name = "organization")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "organization_kind")
public abstract class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Stored alongside the discriminator so repositories can query by type. */
    @Enumerated(EnumType.STRING)
    @Column(name = "org_type", nullable = false)
    private OrganizationType type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enterprise_id")
    private Enterprise enterprise;

    protected Organization() {
        // for JPA
    }

    protected Organization(String name, Enterprise enterprise, OrganizationType type) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Organization name is required");
        }
        this.name = name;
        this.enterprise = enterprise;
        this.type = type;
    }

    static Organization create(OrganizationType type, String name, Enterprise enterprise) {
        return switch (type) {
            case INVESTOR -> new InvestorOrganization(name, enterprise);
            case ADVISORY -> new AdvisoryOrganization(name, enterprise);
            case FIXED_DEPOSIT -> new FixedDepositOrganization(name, enterprise);
            case TRADING -> new TradingOrganization(name, enterprise);
            case MUTUAL_FUND -> new MutualFundOrganization(name, enterprise);
        };
    }

    /** The only role an account in this organization may have. */
    public Role getSupportedRole() {
        return type.getRole();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public OrganizationType getType() {
        return type;
    }

    public Enterprise getEnterprise() {
        return enterprise;
    }
}
