package com.inflationshield.ecosystem;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A region; work requests are routed to organizations inside the investor's network. */
@Entity
@Table(name = "network")
public class Network {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ecosystem_id")
    private EcoSystem ecosystem;

    @OneToMany(mappedBy = "network", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Enterprise> enterprises = new ArrayList<>();

    protected Network() {
        // for JPA
    }

    Network(String name, EcoSystem ecosystem) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Network name is required");
        }
        this.name = name;
        this.ecosystem = ecosystem;
    }

    public Enterprise addEnterprise(EnterpriseType type, String enterpriseName) {
        Enterprise enterprise = Enterprise.create(type, enterpriseName, this);
        enterprises.add(enterprise);
        return enterprise;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public EcoSystem getEcosystem() {
        return ecosystem;
    }

    public List<Enterprise> getEnterprises() {
        return Collections.unmodifiableList(enterprises);
    }
}
