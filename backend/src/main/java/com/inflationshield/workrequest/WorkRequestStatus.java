package com.inflationshield.workrequest;

public enum WorkRequestStatus {
    /** Waiting for the receiver to act. */
    PENDING,
    /** Accepted by the investor; child requests are being executed. Rebalance only. */
    APPROVED,
    REJECTED,
    COMPLETED,
    CANCELLED;

    public boolean isOpen() {
        return this == PENDING || this == APPROVED;
    }
}
