package org.ias.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
public abstract class AbstractApiTest {

    // 2026-12-10 10:00 in Colombia
    public static final Instant INITIAL_INSTANT = Instant.parse("2026-12-10T15:00:00Z");

    // The same schema script used by local-config, so tests run against the real DDL and seed data.
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16").withInitScript("00.1-transfers.schema.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl() + "&currentSchema=transfers");
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    // Id of the last transfer loaded by the init script
    protected static final long LAST_SEED_ID = 25_003;

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MutableClock clock;

    @BeforeEach
    void resetData() {
        jdbc.update("DELETE FROM transfers.transfer WHERE id > ?", LAST_SEED_ID);
        resetAccount("0012345521", 6_500_000, "ACTIVA");
        resetAccount("0012340190", 500_000, "ACTIVA");
        resetAccount("0098762290", 150_000, "ACTIVA");
        resetAccount("0098760017", 80_000, "BLOQUEADA");
        resetAccount("0055501234", 0, "CANCELADA");
        clock.set(INITIAL_INSTANT);
    }

    private void resetAccount(String number, long balance, String status) {
        jdbc.update("UPDATE transfers.account SET available_balance = ?, status = ? WHERE number = ?", balance, status, number);
    }

    protected long balanceOf(String number) {
        return jdbc.queryForObject("SELECT available_balance FROM transfers.account WHERE number = ?", Long.class, number);
    }

    protected ResultActions transfer(String source, String destination, long amount) throws Exception {
        return transferRaw(body(source, destination, String.valueOf(amount), null), null);
    }

    protected ResultActions transferRaw(String json, String idempotencyKey) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/transferencias")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(request);
    }

    protected ResultActions history(String account, String query) throws Exception {
        return mvc.perform(get("/api/v1/cuentas/" + account + "/transferencias" + query));
    }

    protected static String body(String source, String destination, String amountJson, String description) {
        String descriptionJson = description == null ? "" : ",\"descripcion\":\"" + description + "\"";
        return "{\"cuentaOrigen\":\"" + source + "\",\"cuentaDestino\":\"" + destination
                + "\",\"monto\":" + amountJson + descriptionJson + "}";
    }
}