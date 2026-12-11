package org.ias.application.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.ias.domain.entity.Account;
import org.ias.domain.entity.Transfer;
import org.ias.domain.repository.AccountRepository;
import org.ias.domain.repository.TransferRepository;
import org.ias.infrastructure.exception.BusinessException;
import org.ias.infrastructure.handler.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountHistoryService {

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final DailyLimitCalculator dailyLimitCalculator;

    public record AccountHistory(Account account, long dailyLimitAvailable, List<Transfer> transfers, boolean hasMore) {
    }

    @Transactional(readOnly = true)
    public AccountHistory find(String userId, String accountNumber, int page, int size) {
        Account account = accountRepository.findById(accountNumber)
                .filter(found -> found.getHolder().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CUENTA_NO_PERMITIDA));
        int offset = (page - 1) * size;
        // One extra row tells whether another page exists without a count query.
        List<Transfer> rows = transferRepository.findHistory(accountNumber, offset + size + 1, size + 1, offset);
        boolean hasMore = rows.size() > size;
        List<Transfer> transfers = hasMore ? rows.subList(0, size) : rows;
        return new AccountHistory(account, dailyLimitCalculator.availableToday(accountNumber), transfers, hasMore);
    }
}
