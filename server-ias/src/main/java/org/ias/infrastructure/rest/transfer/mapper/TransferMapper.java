package org.ias.infrastructure.rest.transfer.mapper;

import java.time.temporal.ChronoUnit;
import org.ias.application.service.AccountHistoryService.AccountHistory;
import org.ias.application.service.TransferService.AppliedTransfer;
import org.ias.domain.entity.Account;
import org.ias.domain.entity.Transfer;
import org.ias.infrastructure.rest.shared.AccountMasker;
import org.ias.infrastructure.rest.transfer.response.AccountSummaryResponse;
import org.ias.infrastructure.rest.transfer.response.AccountTransfersResponse;
import org.ias.infrastructure.rest.transfer.response.TransferItemResponse;
import org.ias.infrastructure.rest.transfer.response.TransferResponse;
import org.springframework.stereotype.Component;

@Component
public class TransferMapper {

    private static final String ID_PREFIX = "T-";
    private static final String STATUS_APPLIED = "APLICADA";

    public TransferResponse toResponse(AppliedTransfer applied) {
        Transfer transfer = applied.transfer();
        return new TransferResponse(
                ID_PREFIX + transfer.getId(),
                STATUS_APPLIED,
                transfer.getAmount(),
                transfer.getGmf(),
                transfer.getAmount() + transfer.getGmf(),
                transfer.getTransferDate().truncatedTo(ChronoUnit.SECONDS),
                applied.availableBalance());
    }

    public AccountTransfersResponse toResponse(AccountHistory history, int page, int size) {
        Account account = history.account();
        var items = history.transfers().stream()
                .map(transfer -> toItem(transfer, account.getNumber()))
                .toList();
        return new AccountTransfersResponse(
                new AccountSummaryResponse(account.getNumber(), account.getAvailableBalance(),
                        account.isGmfExempt(), history.dailyLimitAvailable()),
                items, page, size, history.hasMore());
    }

    private TransferItemResponse toItem(Transfer transfer, String accountNumber) {
        boolean sent = transfer.getSourceAccount().equals(accountNumber);
        String counterparty = sent ? transfer.getDestinationAccount() : transfer.getSourceAccount();
        return new TransferItemResponse(
                ID_PREFIX + transfer.getId(),
                transfer.getTransferDate().truncatedTo(ChronoUnit.SECONDS),
                sent ? "ENVIADA" : "RECIBIDA",
                AccountMasker.mask(counterparty),
                transfer.getAmount(),
                transfer.getGmf(),
                transfer.getDescription());
    }
}
