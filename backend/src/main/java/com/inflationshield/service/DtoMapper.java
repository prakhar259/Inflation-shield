package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Asset;
import com.inflationshield.domain.FixedDeposit;
import com.inflationshield.domain.MutualFund;
import com.inflationshield.domain.Stock;
import com.inflationshield.domain.Transaction;
import com.inflationshield.dto.PortfolioDtos.HoldingDto;
import com.inflationshield.dto.PortfolioDtos.TransactionDto;
import com.inflationshield.dto.WorkRequestDtos.WorkRequestDto;
import com.inflationshield.workrequest.WorkRequest;
import com.inflationshield.workrequest.WorkRequestStatus;
import com.inflationshield.workrequest.WorkRequestType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Entity to DTO conversions. Call inside a transaction (lazy associations). */
final class DtoMapper {

    private DtoMapper() {
    }

    static HoldingDto holding(Asset asset, LocalDate asOf) {
        BigDecimal value = asset.currentValue(asOf);
        if (asset instanceof FixedDeposit fd) {
            return new HoldingDto(fd.getId(), fd.getType(), fd.getName(), null, null, null, fd.getPrincipal(),
                    fd.getAnnualRatePercent(), fd.getMaturityDate(), value);
        }
        if (asset instanceof MutualFund mf) {
            return new HoldingDto(mf.getId(), mf.getType(), mf.getName(), mf.getSchemeCode(), mf.getUnits(),
                    mf.getNav(), null, null, null, value);
        }
        Stock s = (Stock) asset;
        return new HoldingDto(s.getId(), s.getType(), s.getName(), s.getSymbol(), BigDecimal.valueOf(s.getQuantity()),
                s.getPrice(), null, null, null, value);
    }

    static TransactionDto transaction(Transaction t) {
        return new TransactionDto(t.getId(), t.getType(), t.getAssetType(), t.getAmount(), t.getDescription(),
                t.getOccurredAt());
    }

    /** Maps a request and works out which actions the viewer may take on it. */
    static WorkRequestDto workRequest(WorkRequest r, UserAccount viewer) {
        boolean pending = r.getStatus() == WorkRequestStatus.PENDING;
        boolean isReceiverAccount = r.getReceiverAccount() != null
                && Objects.equals(r.getReceiverAccount().getId(), viewer.getId());
        boolean inReceiverOrg = r.getReceiverOrganization() != null && viewer.getOrganization() != null
                && Objects.equals(r.getReceiverOrganization().getId(), viewer.getOrganization().getId());
        boolean isSender = Objects.equals(r.getSender().getId(), viewer.getId());
        boolean rebalance = r.getType() == WorkRequestType.REBALANCE;

        boolean canApprove = rebalance && pending && isReceiverAccount;
        boolean canReject = pending && (rebalance ? isReceiverAccount : inReceiverOrg);
        boolean canComplete = !rebalance && pending && inReceiverOrg;
        boolean canCancel = pending && isSender && !isReceiverAccount;

        String receiver = r.getReceiverAccount() != null ? r.getReceiverAccount().getFullName()
                : r.getReceiverOrganization() != null ? r.getReceiverOrganization().getName() : "-";
        String investorName = r.getPortfolio() == null ? null : r.getPortfolio().getInvestor().getFullName();
        return new WorkRequestDto(r.getId(), r.getType(), r.getStatus(), r.summary(), r.getSender().getFullName(),
                r.getSender().getRole(), receiver, investorName, r.getParent() == null ? null : r.getParent().getId(),
                r.getMessage(), r.getResolutionNote(),
                r.getHandledBy() == null ? null : r.getHandledBy().getFullName(),
                r.getCreatedAt(), r.getResolvedAt(), r.details(), canApprove, canReject, canComplete, canCancel);
    }
}
