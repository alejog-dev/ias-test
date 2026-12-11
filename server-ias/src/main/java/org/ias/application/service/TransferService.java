package org.ias.application.service;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ias.domain.entity.Account;
import org.ias.domain.entity.AccountStatus;
import org.ias.domain.entity.Transfer;
import org.ias.domain.repository.AccountRepository;
import org.ias.domain.repository.TransferRepository;
import org.ias.infrastructure.exception.BusinessException;
import org.ias.infrastructure.handler.error.ErrorCode;
import org.ias.infrastructure.rest.shared.AccountMasker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferService {

    private static final String IDEMPOTENCY_FIELD = "Idempotency-Key";

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final DailyLimitCalculator dailyLimitCalculator;
    private final Clock clock;

    public record AppliedTransfer(Transfer transfer, long availableBalance) {
    }

    // Source and destination rows stay locked until commit, so balance and daily limit checks cannot race.
    @Transactional
    public AppliedTransfer create(String userId, String source, String destination, long amount,
                                  String description, String idempotencyKey) {
        Map<String, Account> accounts = accountRepository.lockAllByNumber(new TreeSet<>(List.of(source, destination)))
                .stream()
                .collect(Collectors.toMap(Account::getNumber, Function.identity()));

        Account sourceAccount = accounts.get(source);
        if (sourceAccount == null || !sourceAccount.getHolder().equals(userId)) {
            throw new BusinessException(ErrorCode.CUENTA_NO_PERMITIDA);
        }
        if (source.equals(destination)) {
            throw new BusinessException(ErrorCode.MISMA_CUENTA);
        }
        if (idempotencyKey != null) {
            var previous = transferRepository.findBySourceAccountAndIdempotencyKey(source, idempotencyKey);
            if (previous.isPresent()) {
                return replay(previous.get(), sourceAccount, destination, amount);
            }
        }
        if (sourceAccount.getStatus() != AccountStatus.ACTIVA) {
            throw new BusinessException(ErrorCode.CUENTA_ORIGEN_NO_DISPONIBLE);
        }
        Account destinationAccount = accounts.get(destination);
        if (destinationAccount == null || destinationAccount.getStatus() == AccountStatus.CANCELADA) {
            throw new BusinessException(ErrorCode.CUENTA_DESTINO_NO_DISPONIBLE);
        }

        long gmf = sourceAccount.isGmfExempt() ? 0 : GmfCalculator.calculate(amount);
        long totalDebited = amount + gmf;
        if (sourceAccount.getAvailableBalance() < totalDebited) {
            throw new BusinessException(ErrorCode.SALDO_INSUFICIENTE);
        }
        if (dailyLimitCalculator.usedToday(source) + amount > dailyLimitCalculator.dailyLimit()) {
            throw new BusinessException(ErrorCode.TOPE_DIARIO_EXCEDIDO);
        }

        sourceAccount.setAvailableBalance(sourceAccount.getAvailableBalance() - totalDebited);
        destinationAccount.setAvailableBalance(destinationAccount.getAvailableBalance() + amount);

        Transfer transfer = new Transfer();
        transfer.setSourceAccount(source);
        transfer.setDestinationAccount(destination);
        transfer.setAmount(amount);
        transfer.setGmf(gmf);
        transfer.setTransferDate(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        transfer.setDescription(description);
        transfer.setIdempotencyKey(idempotencyKey);
        transferRepository.save(transfer);

        log.info("Transfer applied id={} source={} destination={} amount={}", transfer.getId(),
                AccountMasker.mask(source), AccountMasker.mask(destination), amount);
        return new AppliedTransfer(transfer, sourceAccount.getAvailableBalance());
    }

    // A retried request returns the transfer already applied instead of debiting again.
    private AppliedTransfer replay(Transfer previous, Account sourceAccount, String destination, long amount) {
        if (!previous.getDestinationAccount().equals(destination) || previous.getAmount() != amount) {
            throw BusinessException.validation(IDEMPOTENCY_FIELD, "La clave ya se usó con otra solicitud");
        }
        log.info("Idempotent replay of transfer id={} source={}", previous.getId(), AccountMasker.mask(sourceAccount.getNumber()));
        return new AppliedTransfer(previous, sourceAccount.getAvailableBalance());
    }
}
