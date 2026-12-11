package org.ias.infrastructure.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Optional;
import org.ias.infrastructure.config.SessionProperties;
import org.ias.infrastructure.exception.BusinessException;
import org.ias.infrastructure.handler.error.ErrorCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class SessionInterceptor implements HandlerInterceptor {

    public static final String USER_ATTRIBUTE = "authenticatedUser";

    private final SessionStore sessionStore;
    private final SessionProperties properties;

    public SessionInterceptor(SessionStore sessionStore, SessionProperties properties) {
        this.sessionStore = sessionStore;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Optional<String> sessionId = readSessionCookie(request);
        if (sessionId.isEmpty()) {
            // The real login happens in the bank's component; here the first request starts the simulated session.
            writeCookie(response, sessionStore.create(), false);
        } else if (!sessionStore.touch(sessionId.get())) {
            // HttpOnly cookies cannot be removed by the browser, so the server clears it to let the next request log in again.
            writeCookie(response, "", true);
            throw new BusinessException(ErrorCode.SESION_EXPIRADA);
        }
        request.setAttribute(USER_ATTRIBUTE, properties.userId());
        return true;
    }

    private Optional<String> readSessionCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return Optional.empty();
        }
        return Arrays.stream(request.getCookies())
                .filter(cookie -> properties.cookieName().equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst();
    }

    private void writeCookie(HttpServletResponse response, String value, boolean clear) {
        ResponseCookie cookie = ResponseCookie.from(properties.cookieName(), value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path("/")
                .maxAge(clear ? 0 : -1)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
