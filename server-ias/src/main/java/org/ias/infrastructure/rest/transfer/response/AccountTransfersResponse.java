package org.ias.infrastructure.rest.transfer.response;

import java.util.List;

public record AccountTransfersResponse(
        AccountSummaryResponse cuenta,
        List<TransferItemResponse> items,
        int pagina,
        int tamano,
        boolean hayMas) {
}
