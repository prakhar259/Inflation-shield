package com.inflationshield.workrequest;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.Portfolio;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An advisor's proposal to move a portfolio back to its target mix. Amounts are signed: positive
 * buys, negative sells. Once the investor approves, it spawns FD, SIP and trade orders.
 */
@Entity
@DiscriminatorValue("REBALANCE")
public class RebalanceRequest extends WorkRequest {

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "fdPercent", column = @Column(name = "target_fd_percent", precision = 5, scale = 2)),
            @AttributeOverride(name = "mfPercent", column = @Column(name = "target_mf_percent", precision = 5, scale = 2)),
            @AttributeOverride(name = "stockPercent", column = @Column(name = "target_stock_percent", precision = 5, scale = 2))
    })
    private Allocation target;

    @Column(name = "fd_delta", precision = 19, scale = 2)
    private BigDecimal fdDelta;

    @Column(name = "mf_delta", precision = 19, scale = 2)
    private BigDecimal mfDelta;

    @Column(name = "stock_delta", precision = 19, scale = 2)
    private BigDecimal stockDelta;

    @Column(name = "contribution", precision = 19, scale = 2)
    private BigDecimal contribution;

    /** Free cash already in the portfolio that this rebalance invests. */
    @Column(name = "cash_used", precision = 19, scale = 2)
    private BigDecimal cashUsed;

    @Column(name = "drift_percent", precision = 5, scale = 2)
    private BigDecimal driftPercent;

    @Column(name = "rebalance_mode", length = 30)
    private String mode;

    protected RebalanceRequest() {
        // for JPA
    }

    public RebalanceRequest(UserAccount advisor, Portfolio portfolio, Allocation target, AllocationSplit deltas,
                            BigDecimal contribution, BigDecimal cashUsed, BigDecimal driftPercent, String mode,
                            String message,
                            LocalDateTime createdAt) {
        super(WorkRequestType.REBALANCE, advisor, portfolio, message, createdAt);
        if (target == null || deltas == null) {
            throw new IllegalArgumentException("Target mix and amounts are required");
        }
        this.target = target;
        this.fdDelta = deltas.fixedDeposit();
        this.mfDelta = deltas.mutualFund();
        this.stockDelta = deltas.stock();
        this.contribution = contribution;
        this.cashUsed = cashUsed;
        this.driftPercent = driftPercent;
        this.mode = mode;
    }

    public AllocationSplit getDeltas() {
        return new AllocationSplit(fdDelta, mfDelta, stockDelta);
    }

    @Override
    public String summary() {
        return "Rebalance to " + target + " (FD " + signed(fdDelta) + ", MF " + signed(mfDelta)
                + ", Stocks " + signed(stockDelta) + ")";
    }

    @Override
    public Map<String, String> details() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("targetFdPercent", target.getFdPercent().toPlainString());
        d.put("targetMfPercent", target.getMfPercent().toPlainString());
        d.put("targetStockPercent", target.getStockPercent().toPlainString());
        d.put("fdDelta", fdDelta.toPlainString());
        d.put("mfDelta", mfDelta.toPlainString());
        d.put("stockDelta", stockDelta.toPlainString());
        d.put("contribution", contribution.toPlainString());
        d.put("cashUsed", getCashUsed().toPlainString());
        d.put("driftPercent", driftPercent.toPlainString());
        d.put("mode", mode);
        return d;
    }

    private static String signed(BigDecimal v) {
        return (v.signum() > 0 ? "+" : "") + v.toPlainString();
    }

    public Allocation getTarget() {
        return target;
    }

    public BigDecimal getContribution() {
        return contribution;
    }

    public BigDecimal getCashUsed() {
        return cashUsed == null ? Money.ZERO : cashUsed;
    }

    public BigDecimal getDriftPercent() {
        return driftPercent;
    }

    public String getMode() {
        return mode;
    }
}
