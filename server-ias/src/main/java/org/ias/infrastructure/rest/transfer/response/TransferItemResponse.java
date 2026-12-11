package org.ias.infrastructure.rest.transfer.response;

import java.time.Instant;

public record TransferItemResponse(
        String id,
        Instant fechaHora,
        String sentido,
        String contraparte,
        long monto,
        long gmf,
        String descripcion) {
}
