package org.ias.infrastructure.rest;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.ias.support.AbstractApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class SessionApiTest extends AbstractApiTest {

    private static final String URL = "/api/v1/cuentas/0012340190/transferencias";

    @Test
    void firstRequestStartsSessionWithHttpOnlyCookie() throws Exception {
        String setCookie = mvc.perform(get(URL)).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE);

        assertTrue(setCookie.startsWith("SESSION=") && setCookie.contains("HttpOnly"));
    }

    @Test
    void activityRenewsTheSessionAndIdleTimeExpiresIt() throws Exception {
        Cookie session = sessionCookie();

        clock.advance(Duration.ofMinutes(2));
        mvc.perform(get(URL).cookie(session)).andExpect(status().isOk());
        clock.advance(Duration.ofMinutes(2));
        mvc.perform(get(URL).cookie(session)).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(3).plusSeconds(1));
        mvc.perform(get(URL).cookie(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    }

    @Test
    void expiredSessionAppliesToAnyOperationAndCookieIsCleared() throws Exception {
        Cookie session = sessionCookie();
        clock.advance(Duration.ofMinutes(4));

        String cleared = mvc.perform(get(URL).cookie(session)).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertTrue(cleared.contains("Max-Age=0"));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/transferencias")
                        .cookie(session)
                        .contentType("application/json")
                        .content(body("0012340190", "0098762290", "1000", null)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("SESION_EXPIRADA"));
    }

    private Cookie sessionCookie() throws Exception {
        return mvc.perform(get(URL)).andReturn().getResponse().getCookie("SESSION");
    }
}