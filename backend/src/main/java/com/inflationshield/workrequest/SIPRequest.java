package com.inflationshield.workrequest;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.Portfolio;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Asks a fund manager to invest in (BUY) or redeem from (SELL) a mutual fund scheme. */
@Entity
@DiscriminatorValue("SIP")
public class SIPRequest extends WorkRequest {

    @Column(name = "instrument_code", length = 30)
    private String schemeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", length = 10)
    private OrderSide side;

    @Column(name = "amount", precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "executed_quantity", precision = 19, scale = 4)
    private BigDecimal executedUnits;

    @Column(name = "executed_price", precision = 19, scale = 4)
    private BigDecimal executedNav;

    @Column(name = "executed_amount", precision = 19, scale = 2)
    private BigDecimal executedAmount;

    protected SIPRequest() {
        // for JPA
    }

    public SIPRequest(UserAccount sender, Portfolio portfolio, String schemeCode, OrderSide side,
                      BigDecimal amount, String message, LocalDateTime createdAt) {
        super(WorkRequestType.SIP, sender, portfolio, message, createdAt);
        if (schemeCode == null || schemeCode.isBlank()) {
            throw new IllegalArgumentException("Scheme code is required");
        }
        if (side == null) {
            throw new IllegalArgumentException("Order side is required");
        }
        this.schemeCode = schemeCode.toUpperCase();
        this.side = side;
        this.amount = Money.money(Money.requirePositive(amount, "SIP amount"));
    }

    public void recordExecution(BigDecimal units, BigDecimal nav, BigDecimal total) {
        this.executedUnits = units;
        this.executedNav = nav;
        this.executedAmount = total;
    }

    @Override
    public String summary() {
        return (side == OrderSide.BUY ? "Invest " : "Redeem ") + amount.toPlainString() + " in " + schemeCode;
    }

    @Override
    public Map<String, String> details() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("schemeCode", schemeCode);
        d.put("side", side == OrderSide.BUY ? "INVEST" : "REDEEM");
        d.put("amount", amount.toPlainString());
        if (executedUnits != null) {
            d.put("executedUnits", executedUnits.toPlainString());
            d.put("executedNav", executedNav.toPlainString());
            d.put("executedAmount", executedAmount.toPlainString());
        }
        return d;
    }

    public String getSchemeCode() {
        return schemeCode;
    }

    public OrderSide getSide() {
        return side;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
