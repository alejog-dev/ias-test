package org.ias.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.ias.domain.repository.TransferRepository;
import org.ias.infrastructure.config.TransferProperties;
import org.springframework.stereotype.Component;

@Component
public class DailyLimitCalculator {

    // Colombia is UTC-5 all year (no daylight saving time).
    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    private final TransferRepository transferRepository;
    private final TransferProperties properties;
    private final Clock clock;

    public DailyLimitCalculator(TransferRepository transferRepository, TransferProperties properties, Clock clock) {
        this.transferRepository = transferRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public long usedToday(String account) {
        LocalDate today = LocalDate.now(clock.withZone(COLOMBIA));
        Instant from = today.atStartOfDay(COLOMBIA).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(COLOMBIA).toInstant();
        return transferRepository.sumAmountBetween(account, from, to);
    }

    public long availableToday(String account) {
        return Math.max(0, properties.dailyLimit() - usedToday(account));
    }

    public long dailyLimit() {
        return properties.dailyLimit();
    }
}
