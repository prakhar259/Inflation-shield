package com.inflationshield.workrequest;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.Portfolio;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Asks a bank officer to open a fixed deposit. */
@Entity
@DiscriminatorValue("FD_OPEN")
public class FDOpenRequest extends WorkRequest {

    @Column(name = "amount", precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "rate_percent", precision = 5, scale = 2)
    private BigDecimal ratePercent;

    @Column(name = "tenure_months")
    private Integer tenureMonths;

    @Column(name = "compounding_per_year")
    private Integer compoundingPerYear;

    protected FDOpenRequest() {
        // for JPA
    }

    public FDOpenRequest(UserAccount sender, Portfolio portfolio, BigDecimal amount, BigDecimal ratePercent,
                         int tenureMonths, int compoundingPerYear, String message, LocalDateTime createdAt) {
        super(WorkRequestType.FD_OPEN, sender, portfolio, message, createdAt);
        this.amount = Money.money(Money.requirePositive(amount, "FD amount"));
        this.ratePercent = Money.percent(Money.requireNonNegative(ratePercent, "FD rate"));
        if (tenureMonths <= 0) {
            throw new IllegalArgumentException("Tenure must be at least one month");
        }
        this.tenureMonths = tenureMonths;
        this.compoundingPerYear = compoundingPerYear;
    }

    @Override
    public String summary() {
        return "Open FD of " + amount.toPlainString() + " at " + ratePercent.toPlainString() + "% for "
                + tenureMonths + " months";
    }

    @Override
    public Map<String, String> details() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("amount", amount.toPlainString());
        d.put("ratePercent", ratePercent.toPlainString());
        d.put("tenureMonths", String.valueOf(tenureMonths));
        d.put("compoundingPerYear", String.valueOf(compoundingPerYear));
        return d;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getRatePercent() {
        return ratePercent;
    }

    public int getTenureMonths() {
        return tenureMonths;
    }

    public int getCompoundingPerYear() {
        return compoundingPerYear;
    }
}
