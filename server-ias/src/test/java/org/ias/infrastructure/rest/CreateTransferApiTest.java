package org.ias.infrastructure.rest;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.ias.support.AbstractApiTest;
import org.junit.jupiter.api.Test;

class CreateTransferApiTest extends AbstractApiTest {

    private static final String CHECKING = "0012340190";
    private static final String SAVINGS_EXEMPT = "0012345521";
    private static final String OTHER_SAVINGS = "0098762290";
    private static final String BLOCKED = "0098760017";
    private static final String CANCELLED = "0055501234";

    @Test
    void appliesTransferChargingGmfAndCreditingDestination() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "150000", "Pago cuota"), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", startsWith("T-")))
                .andExpect(jsonPath("$.estado").value("APLICADA"))
                .andExpect(jsonPath("$.monto").value(150000))
                .andExpect(jsonPath("$.gmf").value(600))
                .andExpect(jsonPath("$.totalDebitado").value(150600))
                .andExpect(jsonPath("$.fechaHora").value("2026-12-10T15:00:00Z"))
                .andExpect(jsonPath("$.saldoDisponible").value(349400));

        assertEquals(349_400, balanceOf(CHECKING));
        assertEquals(300_000, balanceOf(OTHER_SAVINGS));
    }

    @Test
    void exemptAccountPaysNoGmf() throws Exception {
        transfer(SAVINGS_EXEMPT, CHECKING, 1_000)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gmf").value(0))
                .andExpect(jsonPath("$.totalDebitado").value(1000));
    }

    @Test
    void acceptsAccentsAndAllowedSymbolsInDescription() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "1000", "Cuota ñandú, año 2026."), null)
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsInvalidBodyWithFieldErrors() throws Exception {
        transferRaw(body("123", CHECKING, "999", "Pago <b>x</b>"), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("cuentaOrigen")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("monto")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("descripcion")));
    }

    @Test
    void rejectsAmountAboveMaximumAndLongDescription() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "3000001", "a".repeat(41)), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo", hasItem("monto")))
                .andExpect(jsonPath("$.campos[*].campo", hasItem("descripcion")));
    }

    @Test
    void rejectsNonIntegerOrTextualAmount() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "1500.5", null), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.campos[0].campo").value("monto"));
        transferRaw(body(CHECKING, OTHER_SAVINGS, "\"1500\"", null), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("monto"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        transferRaw("{", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void rejectsSourceAccountOfAnotherCustomer() throws Exception {
        transfer(OTHER_SAVINGS, CHECKING, 1_000)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_PERMITIDA"));
    }

    @Test
    void rejectsUnknownSourceAccountAsNotAllowed() throws Exception {
        transfer("9999999999", CHECKING, 1_000)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_PERMITIDA"));
    }

    @Test
    void rejectsSameAccount() throws Exception {
        transfer(CHECKING, CHECKING, 1_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("MISMA_CUENTA"));
    }

    @Test
    void rejectsBlockedSourceAccount() throws Exception {
        jdbc.update("UPDATE transfers.account SET status = 'BLOQUEADA' WHERE number = ?", CHECKING);
        transfer(CHECKING, OTHER_SAVINGS, 1_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("CUENTA_ORIGEN_NO_DISPONIBLE"));
    }

    @Test
    void rejectsCancelledAndUnknownDestination() throws Exception {
        transfer(CHECKING, CANCELLED, 1_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("CUENTA_DESTINO_NO_DISPONIBLE"));
        transfer(CHECKING, "9999999999", 1_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("CUENTA_DESTINO_NO_DISPONIBLE"));
    }

    @Test
    void blockedDestinationCanStillReceive() throws Exception {
        transfer(CHECKING, BLOCKED, 1_000).andExpect(status().isCreated());
        assertEquals(81_000, balanceOf(BLOCKED));
    }

    @Test
    void rejectsWhenBalanceDoesNotCoverAmountPlusGmf() throws Exception {
        // 499000 + 1996 GMF = 500996 > 500000
        transfer(CHECKING, OTHER_SAVINGS, 499_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("SALDO_INSUFICIENTE"));
        assertEquals(500_000, balanceOf(CHECKING));
        // 498000 + 1992 GMF = 499992 <= 500000
        transfer(CHECKING, OTHER_SAVINGS, 498_000)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoDisponible").value(8));
    }

    @Test
    void enforcesDailyLimitOnTheSumOfAmounts() throws Exception {
        for (int i = 0; i < 3; i++) {
            transfer(SAVINGS_EXEMPT, CHECKING, 1_000_000).andExpect(status().isCreated());
        }
        transfer(SAVINGS_EXEMPT, CHECKING, 1_000)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("TOPE_DIARIO_EXCEDIDO"));
    }

    @Test
    void dailyLimitResetsAtMidnightColombiaTime() throws Exception {
        // 23:59 in Colombia on Dec 10
        clock.set(Instant.parse("2026-12-11T04:59:00Z"));
        for (int i = 0; i < 3; i++) {
            transfer(SAVINGS_EXEMPT, CHECKING, 1_000_000).andExpect(status().isCreated());
        }
        transfer(SAVINGS_EXEMPT, CHECKING, 1_000).andExpect(status().isUnprocessableEntity());

        // 00:00 in Colombia on Dec 11
        clock.set(Instant.parse("2026-12-11T05:00:00Z"));
        transfer(SAVINGS_EXEMPT, CHECKING, 1_000).andExpect(status().isCreated());
    }

    @Test
    void retryWithSameIdempotencyKeyDoesNotDebitTwice() throws Exception {
        String json = body(CHECKING, OTHER_SAVINGS, "150000", null);
        String first = transferRaw(json, "key-1").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = transferRaw(json, "key-1").andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertEquals(idOf(first), idOf(second));
        assertEquals(349_400, balanceOf(CHECKING));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM transfers.transfer WHERE idempotency_key = 'key-1'", Integer.class));
    }

    @Test
    void reusingIdempotencyKeyWithAnotherRequestIsRejected() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "150000", null), "key-2").andExpect(status().isCreated());
        transferRaw(body(CHECKING, OTHER_SAVINGS, "160000", null), "key-2")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("Idempotency-Key"));
    }

    @Test
    void rejectsMalformedIdempotencyKey() throws Exception {
        transferRaw(body(CHECKING, OTHER_SAVINGS, "1000", null), "bad key!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("Idempotency-Key"));
    }

    private String idOf(String json) {
        return json.replaceAll(".*\"id\":\"(T-\\d+)\".*", "$1");
    }
}