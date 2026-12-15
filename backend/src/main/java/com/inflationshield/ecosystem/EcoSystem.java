package com.inflationshield.ecosystem;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Root of the hierarchy: EcoSystem -> Network -> Enterprise -> Organization -> UserAccount. */
@Entity
@Table(name = "ecosystem")
public class EcoSystem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @OneToMany(mappedBy = "ecosystem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Network> networks = new ArrayList<>();

    protected EcoSystem() {
        // for JPA
    }

    public EcoSystem(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Ecosystem name is required");
        }
        this.name = name;
    }

    public Network addNetwork(String networkName) {
        boolean exists = networks.stream().anyMatch(n -> n.getName().equalsIgnoreCase(networkName));
        if (exists) {
            throw new IllegalArgumentException("A network named '" + networkName + "' already exists");
        }
        Network network = new Network(networkName, this);
        networks.add(network);
        return network;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<Network> getNetworks() {
        return Collections.unmodifiableList(networks);
    }
}
