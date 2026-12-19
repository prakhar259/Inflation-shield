package com.inflationshield.ecosystem;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A company in a network. Each subclass allows only its own organization types. */
@Entity
@Table(name = "enterprise")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "enterprise_kind")
public abstract class Enterprise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "network_id")
    private Network network;

    @OneToMany(mappedBy = "enterprise", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Organization> organizations = new ArrayList<>();

    protected Enterprise() {
        // for JPA
    }

    protected Enterprise(String name, Network network) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Enterprise name is required");
        }
        this.name = name;
        this.network = network;
    }

    static Enterprise create(EnterpriseType type, String name, Network network) {
        if (type == null) {
            throw new IllegalArgumentException("Enterprise type is required");
        }
        return switch (type) {
            case INVESTMENT_PLATFORM -> new InvestmentPlatformEnterprise(name, network);
            case BANK -> new BankEnterprise(name, network);
            case BROKERAGE -> new BrokerageEnterprise(name, network);
            case FUND_HOUSE -> new FundHouseEnterprise(name, network);
        };
    }

    public abstract EnterpriseType getType();

    /**
     * Adds an organization of a type this enterprise supports.
     *
     * @throws IllegalArgumentException if the type belongs to a different kind of enterprise
     */
    public Organization addOrganization(OrganizationType type, String organizationName) {
        if (type == null) {
            throw new IllegalArgumentException("Organization type is required");
        }
        if (type.getEnterpriseType() != getType()) {
            throw new IllegalArgumentException("A " + getType() + " enterprise cannot host a "
                    + type + " organization");
        }
        Organization organization = Organization.create(type, organizationName, this);
        organizations.add(organization);
        return organization;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Network getNetwork() {
        return network;
    }

    public List<Organization> getOrganizations() {
        return Collections.unmodifiableList(organizations);
    }
}
