package org.ias.infrastructure.rest;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.ias.support.AbstractApiTest;
import org.junit.jupiter.api.Test;

class AccountHistoryApiTest extends AbstractApiTest {

    @Test
    void returnsAccountSummaryAndMaskedCounterpartiesNewestFirst() throws Exception {
        history("0012340190", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuenta.numero").value("0012340190"))
                .andExpect(jsonPath("$.cuenta.saldoDisponible").value(500000))
                .andExpect(jsonPath("$.cuenta.exentaGmf").value(false))
                .andExpect(jsonPath("$.cuenta.topeDisponibleHoy").value(3000000))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value("T-2"))
                .andExpect(jsonPath("$.items[0].sentido").value("RECIBIDA"))
                .andExpect(jsonPath("$.items[0].contraparte").value("XXXXXX5521"))
                .andExpect(jsonPath("$.items[1].id").value("T-3"))
                .andExpect(jsonPath("$.items[1].fechaHora").value("2026-11-18T22:10:00Z"))
                .andExpect(jsonPath("$.items[1].contraparte").value("XXXXXX2290"))
                .andExpect(jsonPath("$.items[1].gmf").value(180))
                .andExpect(jsonPath("$.items[1].descripcion").value("Pago <b>almuerzo</b>"))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamano").value(20))
                .andExpect(jsonPath("$.hayMas").value(false));
    }

    @Test
    void marksSentTransfersAndReducesTodaysLimit() throws Exception {
        transfer("0012340190", "0098762290", 100_000).andExpect(status().isCreated());

        history("0012340190", "")
                .andExpect(jsonPath("$.cuenta.topeDisponibleHoy").value(2900000))
                .andExpect(jsonPath("$.items[0].sentido").value("ENVIADA"))
                .andExpect(jsonPath("$.items[0].contraparte").value("XXXXXX2290"))
                .andExpect(jsonPath("$.items[0].monto").value(100000));
    }

    @Test
    void paginatesTheAccountWith25000Transfers() throws Exception {
        history("0012345521", "?pagina=1&tamano=50")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(50)))
                .andExpect(jsonPath("$.items[0].id").value("T-2"))
                .andExpect(jsonPath("$.hayMas").value(true));

        // 25002 transfers: page 501 of size 50 holds the last 2
        history("0012345521", "?pagina=501&tamano=50")
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.hayMas").value(false));

        history("0012345521", "?pagina=502&tamano=50")
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.hayMas").value(false));
    }

    @Test
    void rejectsAccountOfAnotherCustomerOrUnknown() throws Exception {
        history("0098762290", "")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_PERMITIDA"));
        history("9999999999", "")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("CUENTA_NO_PERMITIDA"));
    }

    @Test
    void rejectsInvalidPaging() throws Exception {
        history("0012340190", "?tamano=51")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.campos[0].campo").value("tamano"));
        history("0012340190", "?pagina=0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("pagina"));
        history("0012340190", "?pagina=abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("pagina"));
        history("123", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("numero"));
    }
}