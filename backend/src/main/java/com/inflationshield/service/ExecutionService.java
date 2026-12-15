package com.inflationshield.service;

import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.FixedDeposit;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.MutualFund;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.domain.Stock;
import com.inflationshield.domain.Transaction;
import com.inflationshield.repository.TransactionRepository;
import com.inflationshield.workrequest.FDOpenRequest;
import com.inflationshield.workrequest.OrderSide;
import com.inflationshield.workrequest.SIPRequest;
import com.inflationshield.workrequest.TradeOrderRequest;
import com.inflationshield.workrequest.WorkRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Applies a completed FD, SIP or trade order to the portfolio and logs the transaction. */
@Service
public class ExecutionService {

    private final MarketDataService market;
    private final TransactionRepository transactions;
    private final Clock clock;

    public ExecutionService(MarketDataService market, TransactionRepository transactions, Clock clock) {
        this.market = market;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * Executes an order at today's prices.
     *
     * @return a one-line description of what was done, used as the resolution note
     * @throws IllegalArgumentException if the order cannot be filled (e.g. not enough units held)
     */
    public String execute(WorkRequest request) {
        if (request instanceof FDOpenRequest fd) {
            return openFd(fd);
        }
        if (request instanceof TradeOrderRequest trade) {
            return trade.getSide() == OrderSide.BUY ? buyStock(trade) : sellStock(trade);
        }
        if (request instanceof SIPRequest sip) {
            return sip.getSide() == OrderSide.BUY ? investFund(sip) : redeemFund(sip);
        }
        throw new IllegalArgumentException(request.getType() + " requests are not executed as orders");
    }

    private String openFd(FDOpenRequest r) {
        Portfolio p = r.getPortfolio();
        LocalDate today = LocalDate.now(clock);
        String bank = r.getReceiverOrganization().getEnterprise().getName();
        p.withdrawCash(r.getAmount());
        FixedDeposit fd = new FixedDeposit("FD - " + bank, r.getAmount(), r.getRatePercent(),
                r.getCompoundingPerYear(), today, r.getTenureMonths());
        p.addAsset(fd);
        log(p, Transaction.Type.FD_OPEN, AssetType.FIXED_DEPOSIT, r.getAmount(),
                "Opened FD at " + r.getRatePercent().toPlainString() + "% (request #" + r.getId() + ")");
        return "Opened FD of " + r.getAmount().toPlainString() + ", matures " + fd.getMaturityDate();
    }

    private String buyStock(TradeOrderRequest r) {
        Portfolio p = r.getPortfolio();
        BigDecimal price = market.stockPrice(r.getSymbol());
        long shares = r.getAmount().divide(price, 0, RoundingMode.DOWN).longValueExact();
        if (shares == 0) {
            throw new IllegalArgumentException("Amount " + r.getAmount().toPlainString()
                    + " is less than one share of " + r.getSymbol() + " at " + price.toPlainString());
        }
        BigDecimal expectedCost = Money.money(price.multiply(BigDecimal.valueOf(shares)));
        p.withdrawCash(expectedCost);
        Stock stock = p.findStock(r.getSymbol()).orElseGet(() -> {
            Stock s = new Stock(market.instrumentName(r.getSymbol()), r.getSymbol(), 0, price);
            p.addAsset(s);
            return s;
        });
        stock.updatePrice(price);
        BigDecimal cost = stock.buy(shares);
        r.recordExecution(shares, price, cost);
        log(p, Transaction.Type.BUY, AssetType.STOCK, cost,
                "Bought " + shares + " " + r.getSymbol() + " @ " + price.toPlainString() + " (request #" + r.getId() + ")");
        return "Bought " + shares + " shares at " + price.toPlainString() + " for " + cost.toPlainString();
    }

    private String sellStock(TradeOrderRequest r) {
        Portfolio p = r.getPortfolio();
        Stock stock = p.findStock(r.getSymbol())
                .orElseThrow(() -> new IllegalArgumentException("Investor holds no " + r.getSymbol()));
        BigDecimal price = market.stockPrice(r.getSymbol());
        stock.updatePrice(price);
        long shares = Math.min(r.getAmount().divide(price, 0, RoundingMode.CEILING).longValueExact(),
                stock.getQuantity());
        if (shares == 0) {
            throw new IllegalArgumentException("Investor holds no shares of " + r.getSymbol() + " to sell");
        }
        BigDecimal proceeds = stock.sell(shares);
        p.deposit(proceeds);
        if (stock.getQuantity() == 0) {
            p.removeAsset(stock);
        }
        r.recordExecution(shares, price, proceeds);
        log(p, Transaction.Type.SELL, AssetType.STOCK, proceeds,
                "Sold " + shares + " " + r.getSymbol() + " @ " + price.toPlainString() + " (request #" + r.getId() + ")");
        return "Sold " + shares + " shares at " + price.toPlainString() + " for " + proceeds.toPlainString();
    }

    private String investFund(SIPRequest r) {
        Portfolio p = r.getPortfolio();
        BigDecimal nav = market.nav(r.getSchemeCode());
        BigDecimal expectedUnits = r.getAmount().divide(nav, Money.UNITS_SCALE, RoundingMode.DOWN);
        if (expectedUnits.signum() == 0) {
            throw new IllegalArgumentException("Amount " + r.getAmount().toPlainString() + " buys no units of "
                    + r.getSchemeCode() + " at NAV " + nav.toPlainString());
        }
        p.withdrawCash(Money.money(expectedUnits.multiply(nav)));
        MutualFund fund = p.findFund(r.getSchemeCode()).orElseGet(() -> {
            MutualFund f = new MutualFund(market.instrumentName(r.getSchemeCode()), r.getSchemeCode(),
                    BigDecimal.ZERO, nav);
            p.addAsset(f);
            return f;
        });
        fund.updateNav(nav);
        BigDecimal units = fund.invest(r.getAmount());
        BigDecimal invested = Money.money(units.multiply(nav));
        r.recordExecution(units, nav, invested);
        log(p, Transaction.Type.BUY, AssetType.MUTUAL_FUND, invested,
                "Allotted " + units.toPlainString() + " units of " + r.getSchemeCode() + " @ " + nav.toPlainString()
                        + " (request #" + r.getId() + ")");
        return "Allotted " + units.toPlainString() + " units at NAV " + nav.toPlainString();
    }

    private String redeemFund(SIPRequest r) {
        Portfolio p = r.getPortfolio();
        MutualFund fund = p.findFund(r.getSchemeCode())
                .orElseThrow(() -> new IllegalArgumentException("Investor holds no units of " + r.getSchemeCode()));
        BigDecimal nav = market.nav(r.getSchemeCode());
        fund.updateNav(nav);
        BigDecimal units = r.getAmount().divide(nav, Money.UNITS_SCALE, RoundingMode.HALF_UP).min(fund.getUnits());
        if (units.signum() == 0) {
            throw new IllegalArgumentException("Investor holds no units of " + r.getSchemeCode() + " to redeem");
        }
        BigDecimal proceeds = fund.redeem(units);
        p.deposit(proceeds);
        if (fund.getUnits().signum() == 0) {
            p.removeAsset(fund);
        }
        r.recordExecution(units, nav, proceeds);
        log(p, Transaction.Type.SELL, AssetType.MUTUAL_FUND, proceeds,
                "Redeemed " + units.toPlainString() + " units of " + r.getSchemeCode() + " @ " + nav.toPlainString()
                        + " (request #" + r.getId() + ")");
        return "Redeemed " + units.toPlainString() + " units at NAV " + nav.toPlainString() + " for "
                + proceeds.toPlainString();
    }

    private void log(Portfolio p, Transaction.Type type, AssetType assetType, BigDecimal amount, String description) {
        transactions.save(new Transaction(p, type, assetType, amount, description, LocalDateTime.now(clock)));
    }
}
