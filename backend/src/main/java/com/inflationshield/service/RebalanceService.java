package com.inflationshield.service;

import com.inflationshield.config.RebalanceProperties;
import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.Money;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out how far a portfolio has drifted from its target mix and the exact amounts to buy or
 * sell to bring it back.
 *
 * <p>Rules: FDs are locked until maturity, so an FD surplus is never sold; the liquid part (MF +
 * stocks) is then balanced between MF and stocks in the target ratio. Small portfolios that are
 * receiving new money send it to underweight assets and sell nothing.
 */
@Service
public class RebalanceService {

    public enum Mode { FULL_REBALANCE, CONTRIBUTION_ONLY }

    /**
     * @param current      value per asset type now
     * @param targetValues value per asset type after the plan (current + deltas)
     * @param deltas       signed amounts: positive buy, negative sell; they add up to the contribution
     */
    public record RebalancePlan(Allocation target, AllocationSplit current, AllocationSplit targetValues,
                                AllocationSplit deltas, BigDecimal contribution, Mode mode, List<String> notes) {
    }

    private final RebalanceProperties properties;

    public RebalanceService(RebalanceProperties properties) {
        this.properties = properties;
    }

    public RebalanceProperties getProperties() {
        return properties;
    }

    /**
     * Largest gap in percentage points between the actual and target percent of any asset type.
     * Zero for an empty portfolio.
     */
    public BigDecimal drift(Allocation actual, Allocation target) {
        if (actual == null) {
            return Money.percent(BigDecimal.ZERO);
        }
        BigDecimal max = BigDecimal.ZERO;
        for (AssetType type : AssetType.values()) {
            BigDecimal gap = actual.percentFor(type).subtract(target.percentFor(type)).abs();
            max = max.max(gap);
        }
        return Money.percent(max);
    }

    /** True when drift reaches the configured threshold. */
    public boolean needsRebalance(BigDecimal drift) {
        return drift.compareTo(properties.driftThreshold()) >= 0;
    }

    /**
     * Plans a rebalance.
     *
     * @param current      current value of FD, MF and stock holdings
     * @param target       final mix to restore
     * @param contribution new money arriving with the rebalance (zero for none)
     * @throws IllegalArgumentException if there is nothing to rebalance
     */
    public RebalancePlan plan(AllocationSplit current, Allocation target, BigDecimal contribution) {
        BigDecimal newMoney = Money.money(Money.requireNonNegative(contribution == null ? BigDecimal.ZERO : contribution,
                "Contribution"));
        BigDecimal total = current.total();
        if (total.add(newMoney).signum() == 0) {
            throw new IllegalArgumentException("The portfolio is empty and there is no new money to invest");
        }
        boolean small = total.compareTo(properties.smallPortfolioLimit()) < 0;
        if (small && newMoney.signum() > 0) {
            return contributionOnly(current, target, newMoney);
        }
        return fullRebalance(current, target, newMoney);
    }

    private RebalancePlan fullRebalance(AllocationSplit current, Allocation target, BigDecimal newMoney) {
        List<String> notes = new ArrayList<>();
        BigDecimal newTotal = current.total().add(newMoney);
        AllocationSplit ideal = target.split(newTotal);

        BigDecimal fdDelta = ideal.fixedDeposit().subtract(current.fixedDeposit());
        BigDecimal mfTarget = ideal.mutualFund();
        BigDecimal stockTarget = ideal.stock();
        if (fdDelta.signum() < 0) {
            fdDelta = Money.ZERO;
            BigDecimal liquid = newTotal.subtract(current.fixedDeposit());
            BigDecimal liquidPercent = target.getMfPercent().add(target.getStockPercent());
            mfTarget = Money.money(liquid.multiply(target.getMfPercent()).divide(liquidPercent, Money.MATH));
            stockTarget = liquid.subtract(mfTarget);
            notes.add("FDs are locked until maturity, so the FD surplus is kept and MF and stocks are "
                    + "balanced between themselves in the target ratio.");
        }
        AllocationSplit deltas = new AllocationSplit(fdDelta,
                mfTarget.subtract(current.mutualFund()), stockTarget.subtract(current.stock()));
        return new RebalancePlan(target, current, add(current, deltas), deltas, newMoney, Mode.FULL_REBALANCE, notes);
    }

    private RebalancePlan contributionOnly(AllocationSplit current, Allocation target, BigDecimal newMoney) {
        List<String> notes = new ArrayList<>();
        notes.add("Small portfolio receiving new money: the money goes to underweight assets and nothing is sold.");
        AllocationSplit ideal = target.split(current.total().add(newMoney));

        Map<AssetType, BigDecimal> shortfall = new LinkedHashMap<>();
        BigDecimal totalShortfall = BigDecimal.ZERO;
        for (AssetType type : AssetType.values()) {
            BigDecimal gap = ideal.amountFor(type).subtract(current.amountFor(type)).max(BigDecimal.ZERO);
            shortfall.put(type, gap);
            totalShortfall = totalShortfall.add(gap);
        }

        Map<AssetType, BigDecimal> buys;
        if (totalShortfall.signum() == 0) {
            buys = asMap(target.split(newMoney));
        } else if (newMoney.compareTo(totalShortfall) <= 0) {
            buys = distribute(newMoney, shortfall);
        } else {
            buys = new LinkedHashMap<>(shortfall);
            AllocationSplit rest = target.split(newMoney.subtract(totalShortfall));
            for (AssetType type : AssetType.values()) {
                buys.merge(type, rest.amountFor(type), BigDecimal::add);
            }
        }
        AllocationSplit deltas = new AllocationSplit(Money.money(buys.get(AssetType.FIXED_DEPOSIT)),
                Money.money(buys.get(AssetType.MUTUAL_FUND)), Money.money(buys.get(AssetType.STOCK)));
        return new RebalancePlan(target, current, add(current, deltas), deltas, newMoney, Mode.CONTRIBUTION_ONLY, notes);
    }

    /**
     * Splits an amount in proportion to weights. Each part is rounded down to the cent and the
     * largest weight takes the leftover cents, so the parts add up exactly to {@code amount}.
     * Keys with zero weight get zero.
     *
     * @throws IllegalArgumentException if all weights are zero
     */
    public static <K> Map<K, BigDecimal> distribute(BigDecimal amount, Map<K, BigDecimal> weights) {
        BigDecimal totalWeight = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.signum() <= 0) {
            throw new IllegalArgumentException("Cannot distribute an amount over zero weights");
        }
        Map<K, BigDecimal> parts = new LinkedHashMap<>();
        BigDecimal assigned = BigDecimal.ZERO;
        K largest = null;
        for (Map.Entry<K, BigDecimal> e : weights.entrySet()) {
            BigDecimal part = amount.multiply(e.getValue()).divide(totalWeight, Money.MONEY_SCALE, RoundingMode.DOWN);
            parts.put(e.getKey(), part);
            assigned = assigned.add(part);
            if (largest == null || e.getValue().compareTo(weights.get(largest)) > 0) {
                largest = e.getKey();
            }
        }
        parts.merge(largest, Money.money(amount).subtract(assigned), BigDecimal::add);
        return parts;
    }

    private static Map<AssetType, BigDecimal> asMap(AllocationSplit split) {
        Map<AssetType, BigDecimal> map = new LinkedHashMap<>();
        for (AssetType type : AssetType.values()) {
            map.put(type, split.amountFor(type));
        }
        return map;
    }

    private static AllocationSplit add(AllocationSplit a, AllocationSplit b) {
        return new AllocationSplit(a.fixedDeposit().add(b.fixedDeposit()), a.mutualFund().add(b.mutualFund()),
                a.stock().add(b.stock()));
    }
}
