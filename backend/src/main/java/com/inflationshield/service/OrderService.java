package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.config.FdProperties;
import com.inflationshield.config.MarketProperties;
import com.inflationshield.config.RebalanceProperties;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.ecosystem.Network;
import com.inflationshield.ecosystem.Organization;
import com.inflationshield.ecosystem.OrganizationType;
import com.inflationshield.repository.OrganizationRepository;
import com.inflationshield.repository.UserAccountRepository;
import com.inflationshield.repository.WorkRequestRepository;
import com.inflationshield.workrequest.FDOpenRequest;
import com.inflationshield.workrequest.OrderSide;
import com.inflationshield.workrequest.SIPRequest;
import com.inflationshield.workrequest.TradeOrderRequest;
import com.inflationshield.workrequest.WorkRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns FD / MF / stock amounts into FD-open, SIP and trade-order work requests routed to the
 * bank, fund house and brokerage in the investor's network.
 */
@Service
public class OrderService {

    /** Created requests plus notes about anything skipped. */
    public record Orders(List<WorkRequest> requests, List<String> notes) {
    }

    private final WorkRequestRepository requests;
    private final OrganizationRepository organizations;
    private final UserAccountRepository accounts;
    private final FdProperties fd;
    private final MarketProperties market;
    private final RebalanceProperties rebalance;
    private final Clock clock;

    public OrderService(WorkRequestRepository requests, OrganizationRepository organizations,
                        UserAccountRepository accounts, FdProperties fd, MarketProperties market,
                        RebalanceProperties rebalance, Clock clock) {
        this.requests = requests;
        this.organizations = organizations;
        this.accounts = accounts;
        this.fd = fd;
        this.market = market;
        this.rebalance = rebalance;
        this.clock = clock;
    }

    /**
     * Creates and saves the orders for signed amounts. Positive amounts buy, negative sell.
     * FD amounts can only be positive. Amounts below the minimum order size are skipped.
     *
     * @param sender    who the orders come from (investor or advisor)
     * @param parent    the rebalance request they belong to, or null
     */
    public Orders createOrders(UserAccount sender, Portfolio portfolio, AllocationSplit amounts, WorkRequest parent,
                               String note) {
        Network network = networkOf(portfolio);
        LocalDateTime now = LocalDateTime.now(clock);
        List<WorkRequest> created = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        BigDecimal min = rebalance.minOrder();

        BigDecimal fdAmount = amounts.fixedDeposit();
        if (fdAmount.signum() < 0) {
            throw new IllegalArgumentException("Fixed deposits cannot be sold before maturity");
        }
        if (fdAmount.compareTo(min) >= 0) {
            FDOpenRequest r = new FDOpenRequest(sender, portfolio, fdAmount, fd.defaultRate(), fd.defaultTenureMonths(),
                    fd.compoundingPerYear(), note, now);
            r.routeTo(route(OrganizationType.FIXED_DEPOSIT, network));
            created.add(r);
        } else if (fdAmount.signum() > 0) {
            notes.add("FD amount " + fdAmount.toPlainString() + " is below the minimum order and was skipped.");
        }

        Map<String, BigDecimal> fundWeights = new LinkedHashMap<>();
        portfolio.getFunds().forEach(f -> fundWeights.put(f.getSchemeCode(), f.currentValue(now.toLocalDate())));
        for (Map.Entry<String, BigDecimal> part : split(amounts.mutualFund(), fundWeights, market.defaultFund(), notes,
                "MF").entrySet()) {
            SIPRequest r = new SIPRequest(sender, portfolio, part.getKey(), side(part.getValue()), part.getValue().abs(),
                    note, now);
            r.routeTo(route(OrganizationType.MUTUAL_FUND, network));
            created.add(r);
        }

        Map<String, BigDecimal> stockWeights = new LinkedHashMap<>();
        portfolio.getStocks().forEach(s -> stockWeights.put(s.getSymbol(), s.currentValue(now.toLocalDate())));
        for (Map.Entry<String, BigDecimal> part : split(amounts.stock(), stockWeights, market.defaultStock(), notes,
                "Stock").entrySet()) {
            TradeOrderRequest r = new TradeOrderRequest(sender, portfolio, part.getKey(), side(part.getValue()),
                    part.getValue().abs(), note, now);
            r.routeTo(route(OrganizationType.TRADING, network));
            created.add(r);
        }

        // Sells first, so their proceeds are in cash before the buys that need it (ids follow this order).
        created.sort(Comparator.comparingInt(r -> isSell(r) ? 0 : 1));
        for (WorkRequest r : created) {
            if (parent != null) {
                r.attachTo(parent);
            }
        }
        return new Orders(requests.saveAll(created), notes);
    }

    /**
     * Spreads a signed amount over holdings in proportion to their value. Buys with no holdings go
     * to the default instrument. Parts below the minimum order are folded into the largest part.
     */
    private Map<String, BigDecimal> split(BigDecimal amount, Map<String, BigDecimal> weights, String defaultCode,
                                          List<String> notes, String label) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        BigDecimal min = rebalance.minOrder();
        if (amount.abs().compareTo(min) < 0) {
            if (amount.signum() != 0) {
                notes.add(label + " amount " + amount.toPlainString() + " is below the minimum order and was skipped.");
            }
            return result;
        }
        weights.values().removeIf(w -> w.signum() <= 0);
        if (weights.isEmpty()) {
            if (amount.signum() < 0) {
                throw new IllegalArgumentException("There are no " + label + " holdings to sell");
            }
            result.put(defaultCode, Money.money(amount));
            return result;
        }
        Map<String, BigDecimal> parts = RebalanceService.distribute(amount.abs(), weights);
        String largest = parts.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        BigDecimal folded = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : parts.entrySet()) {
            if (!e.getKey().equals(largest) && e.getValue().compareTo(min) < 0) {
                folded = folded.add(e.getValue());
            } else {
                result.put(e.getKey(), e.getValue());
            }
        }
        result.merge(largest, folded, BigDecimal::add);
        if (amount.signum() < 0) {
            result.replaceAll((k, v) -> v.negate());
        }
        return result;
    }

    /**
     * Cash already promised to open buy and FD orders of a portfolio, so it is not spent twice.
     */
    public BigDecimal reservedForOpenOrders(Portfolio portfolio) {
        return requests.findByPortfolioIdOrderByCreatedAtDescIdDesc(portfolio.getId()).stream()
                .filter(r -> r.getStatus().isOpen() && !isSell(r))
                .map(OrderService::orderAmount)
                .reduce(Money.ZERO, BigDecimal::add);
    }

    private static BigDecimal orderAmount(WorkRequest r) {
        if (r instanceof FDOpenRequest f) {
            return f.getAmount();
        }
        if (r instanceof SIPRequest s) {
            return s.getAmount();
        }
        if (r instanceof TradeOrderRequest t) {
            return t.getAmount();
        }
        return Money.ZERO;
    }

    private static boolean isSell(WorkRequest r) {
        return (r instanceof SIPRequest s && s.getSide() == OrderSide.SELL)
                || (r instanceof TradeOrderRequest t && t.getSide() == OrderSide.SELL);
    }

    private static OrderSide side(BigDecimal signedAmount) {
        return signedAmount.signum() >= 0 ? OrderSide.BUY : OrderSide.SELL;
    }

    private Network networkOf(Portfolio portfolio) {
        UserAccount owner = accounts.findByInvestorId(portfolio.getInvestor().getId())
                .orElseThrow(() -> new IllegalStateException("Investor has no account"));
        Network network = owner.getNetwork();
        if (network == null) {
            throw new IllegalStateException("Investor account is not in a network");
        }
        return network;
    }

    private Organization route(OrganizationType type, Network network) {
        return organizations.findFirstByTypeAndEnterpriseNetworkIdOrderByIdAsc(type, network.getId())
                .orElseThrow(() -> new IllegalArgumentException("No " + type + " organization exists in network "
                        + network.getName()));
    }
}
