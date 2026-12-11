package org.ias.infrastructure.rest.transfer.response;

import java.time.Instant;

public record TransferResponse(
        String id,
        String estado,
        long monto,
        long gmf,
        long totalDebitado,
        Instant fechaHora,
        long saldoDisponible) {
}
