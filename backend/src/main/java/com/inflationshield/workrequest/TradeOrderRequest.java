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

/** Asks a broker to buy or sell a stock for a given amount of money. */
@Entity
@DiscriminatorValue("TRADE_ORDER")
public class TradeOrderRequest extends WorkRequest {

    @Column(name = "instrument_code", length = 30)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", length = 10)
    private OrderSide side;

    @Column(name = "amount", precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "executed_quantity", precision = 19, scale = 4)
    private BigDecimal executedQuantity;

    @Column(name = "executed_price", precision = 19, scale = 4)
    private BigDecimal executedPrice;

    @Column(name = "executed_amount", precision = 19, scale = 2)
    private BigDecimal executedAmount;

    protected TradeOrderRequest() {
        // for JPA
    }

    public TradeOrderRequest(UserAccount sender, Portfolio portfolio, String symbol, OrderSide side,
                             BigDecimal amount, String message, LocalDateTime createdAt) {
        super(WorkRequestType.TRADE_ORDER, sender, portfolio, message, createdAt);
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Symbol is required");
        }
        if (side == null) {
            throw new IllegalArgumentException("Order side is required");
        }
        this.symbol = symbol.toUpperCase();
        this.side = side;
        this.amount = Money.money(Money.requirePositive(amount, "Order amount"));
    }

    /** Records the fill once the broker has executed the order. */
    public void recordExecution(long quantity, BigDecimal price, BigDecimal total) {
        this.executedQuantity = BigDecimal.valueOf(quantity);
        this.executedPrice = price;
        this.executedAmount = total;
    }

    @Override
    public String summary() {
        return side + " " + amount.toPlainString() + " of " + symbol;
    }

    @Override
    public Map<String, String> details() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("symbol", symbol);
        d.put("side", side.name());
        d.put("amount", amount.toPlainString());
        if (executedQuantity != null) {
            d.put("executedQuantity", executedQuantity.stripTrailingZeros().toPlainString());
            d.put("executedPrice", executedPrice.toPlainString());
            d.put("executedAmount", executedAmount.toPlainString());
        }
        return d;
    }

    public String getSymbol() {
        return symbol;
    }

    public OrderSide getSide() {
        return side;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
