package com.inflationshield.workrequest;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.ecosystem.Organization;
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

import java.time.LocalDateTime;
import java.util.Map;

/**
 * A unit of work passed between organizations. It is addressed either to an organization (any
 * member may act) or to one account (the investor approving a rebalance).
 */
@Entity
@Table(name = "work_request")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "request_kind")
public abstract class WorkRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 20)
    private WorkRequestType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkRequestStatus status = WorkRequestStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id")
    private UserAccount sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_organization_id")
    private Organization receiverOrganization;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_account_id")
    private UserAccount receiverAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handled_by_id")
    private UserAccount handledBy;

    /** The portfolio the request is about. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portfolio_id")
    private Portfolio portfolio;

    /** The rebalance request this order was created from, if any. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private WorkRequest parent;

    @Column(length = 1000)
    private String message;

    @Column(length = 1000)
    private String resolutionNote;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt;

    protected WorkRequest() {
        // for JPA
    }

    protected WorkRequest(WorkRequestType type, UserAccount sender, Portfolio portfolio, String message,
                          LocalDateTime createdAt) {
        if (sender == null) {
            throw new IllegalArgumentException("Sender is required");
        }
        this.type = type;
        this.sender = sender;
        this.portfolio = portfolio;
        this.message = message;
        this.createdAt = createdAt;
    }

    /** Short human-readable description, e.g. "BUY INR 5,000.00 of NIFTYBEES". */
    public abstract String summary();

    /** Type-specific fields for display, values already formatted as strings. */
    public abstract Map<String, String> details();

    public void routeTo(Organization organization) {
        if (organization == null) {
            throw new IllegalArgumentException("No organization is available to handle " + type + " requests");
        }
        if (organization.getSupportedRole() != type.getHandlerRole()) {
            throw new IllegalArgumentException(type + " requests cannot be sent to " + organization.getName());
        }
        this.receiverOrganization = organization;
    }

    public void routeTo(UserAccount account) {
        if (account == null || account.getRole() != type.getHandlerRole()) {
            throw new IllegalArgumentException(type + " requests must go to a " + type.getHandlerRole());
        }
        this.receiverAccount = account;
    }

    public void attachTo(WorkRequest parentRequest) {
        this.parent = parentRequest;
    }

    public void approve(UserAccount by, LocalDateTime when) {
        requireStatus(WorkRequestStatus.PENDING, "approved");
        this.status = WorkRequestStatus.APPROVED;
        this.handledBy = by;
    }

    public void reject(UserAccount by, String note, LocalDateTime when) {
        requireStatus(WorkRequestStatus.PENDING, "rejected");
        this.status = WorkRequestStatus.REJECTED;
        resolve(by, note, when);
    }

    public void complete(UserAccount by, String note, LocalDateTime when) {
        if (!status.isOpen()) {
            throw new IllegalStateException("Request #" + id + " is already " + status);
        }
        this.status = WorkRequestStatus.COMPLETED;
        resolve(by, note, when);
    }

    public void cancel(UserAccount by, String note, LocalDateTime when) {
        if (!status.isOpen()) {
            throw new IllegalStateException("Request #" + id + " is already " + status);
        }
        this.status = WorkRequestStatus.CANCELLED;
        resolve(by, note, when);
    }

    private void resolve(UserAccount by, String note, LocalDateTime when) {
        this.handledBy = by;
        this.resolutionNote = note;
        this.resolvedAt = when;
    }

    private void requireStatus(WorkRequestStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("Request #" + id + " is " + status + " and cannot be " + action);
        }
    }

    public Long getId() {
        return id;
    }

    public WorkRequestType getType() {
        return type;
    }

    public WorkRequestStatus getStatus() {
        return status;
    }

    public UserAccount getSender() {
        return sender;
    }

    public Organization getReceiverOrganization() {
        return receiverOrganization;
    }

    public UserAccount getReceiverAccount() {
        return receiverAccount;
    }

    public UserAccount getHandledBy() {
        return handledBy;
    }

    public Portfolio getPortfolio() {
        return portfolio;
    }

    public WorkRequest getParent() {
        return parent;
    }

    public String getMessage() {
        return message;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}
