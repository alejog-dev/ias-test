package org.ias.infrastructure.rest.transfer.response;

public record AccountSummaryResponse(String numero, long saldoDisponible, boolean exentaGmf, long topeDisponibleHoy) {
}
